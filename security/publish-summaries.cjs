// Trusted weekly aggregation for administrators. Never expose raw trips.
// Run with the emulator: FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node security/publish-summaries.cjs
// Run against Firebase: GOOGLE_CLOUD_PROJECT=your-project node security/publish-summaries.cjs
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore, Timestamp } = require('firebase-admin/firestore');

const REPORTING_THRESHOLD = 5;
const MAX_BATCH = 400;
const MODES = new Set([
  'walk', 'bicycle', 'bus', 'train', 'car', 'motorcycle', 'rideshare',
]);
const TRIP_FIELDS = ['tripDate', 'mode', 'distanceKm', 'estimateStatus', 'co2eKg'];

function toDate(value, field) {
  const date = value && typeof value.toDate === 'function' ? value.toDate() : value;
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) {
    throw new Error(`Invalid ${field}`);
  }
  return date;
}

function round6(value) {
  return Math.round(value * 1e6) / 1e6;
}

// ISO weeks in UTC: Monday 00:00 inclusive to the next Monday exclusive. The
// stored periodEnd stays inclusive, so it is one millisecond before that next
// Monday. This matches the domain's UTC start-of-day timestamps.
function isoWeek(date) {
  const thursday = new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()));
  const day = thursday.getUTCDay() || 7;
  thursday.setUTCDate(thursday.getUTCDate() + 4 - day);
  const isoYear = thursday.getUTCFullYear();
  const firstThursday = new Date(Date.UTC(isoYear, 0, 4));
  const firstDay = firstThursday.getUTCDay() || 7;
  firstThursday.setUTCDate(firstThursday.getUTCDate() + 4 - firstDay);
  const week = 1 + Math.round((thursday - firstThursday) / (7 * 24 * 60 * 60 * 1000));
  const start = new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()));
  start.setUTCDate(start.getUTCDate() - (date.getUTCDay() || 7) + 1);
  const end = new Date(start.getTime() + 7 * 24 * 60 * 60 * 1000 - 1);
  return { isoYear, week, start, end, label: `${isoYear}-W${String(week).padStart(2, '0')}` };
}

function buildSummaries(trips, generatedAt = new Date(), threshold = REPORTING_THRESHOLD) {
  if (!(generatedAt instanceof Date) || Number.isNaN(generatedAt.getTime())) {
    throw new Error('Invalid generatedAt');
  }
  const groups = new Map();

  for (const trip of trips) {
    const date = toDate(trip.tripDate, 'tripDate');
    if (typeof trip.mode !== 'string' || !MODES.has(trip.mode)) {
      throw new Error(`Unsupported trip mode: ${String(trip.mode)}`);
    }
    const distanceKm = trip.distanceKm;
    if (typeof distanceKm !== 'number' || !Number.isFinite(distanceKm) || distanceKm <= 0 || distanceKm > 1000) {
      throw new Error('Invalid distanceKm');
    }
    if (trip.estimateStatus !== 'estimated' && trip.estimateStatus !== 'unavailable') {
      throw new Error(`Invalid estimateStatus: ${String(trip.estimateStatus)}`);
    }
    let co2eKg = 0;
    if (trip.estimateStatus === 'estimated') {
      if (typeof trip.co2eKg !== 'number' || !Number.isFinite(trip.co2eKg) || trip.co2eKg < 0 || trip.co2eKg > 100000) {
        throw new Error('Invalid co2eKg for an estimated trip');
      }
      co2eKg = trip.co2eKg;
    } else if (trip.co2eKg !== undefined) {
      throw new Error('Unavailable trip must not carry co2eKg');
    }

    const period = isoWeek(date);
    const id = `${period.label}-${trip.mode}`;
    const group = groups.get(id) || {
      id,
      periodStart: period.start,
      periodEnd: period.end,
      mode: trip.mode,
      tripCount: 0,
      totalDistanceKm: 0,
      totalCo2eKg: 0,
      suppressed: false,
      generatedAt,
    };
    group.tripCount += 1;
    group.totalDistanceKm += distanceKm;
    group.totalCo2eKg += co2eKg;
    groups.set(id, group);
  }

  return Array.from(groups.values())
    .sort((a, b) => a.periodStart - b.periodStart || a.mode.localeCompare(b.mode))
    .map((group) => {
      const suppressed = group.tripCount < threshold;
      return {
        id: group.id,
        periodStart: group.periodStart,
        periodEnd: group.periodEnd,
        mode: group.mode,
        tripCount: suppressed ? 0 : group.tripCount,
        totalDistanceKm: suppressed ? 0 : round6(group.totalDistanceKm),
        totalCo2eKg: suppressed ? 0 : round6(group.totalCo2eKg),
        suppressed,
        generatedAt: group.generatedAt,
      };
    });
}

async function publishSummaries(db, { now = new Date(), threshold = REPORTING_THRESHOLD } = {}) {
  // Select only the fields needed for aggregation. Notes, routes and user IDs
  // are never read into the publisher.
  const trips = await db.collectionGroup('trips').select(...TRIP_FIELDS).get();
  const summaries = buildSummaries(trips.docs.map((document) => document.data()), now, threshold);
  const wanted = new Set(summaries.map((summary) => summary.id));
  const existing = await db.collection('mobilitySummaries').listDocuments();
  const stale = existing.filter((reference) => !wanted.has(reference.id));

  let batch = db.batch();
  let queued = 0;
  async function flush() {
    if (!queued) return;
    await batch.commit();
    batch = db.batch();
    queued = 0;
  }
  async function queue(operation) {
    operation(batch);
    queued += 1;
    if (queued >= MAX_BATCH) await flush();
  }

  for (const summary of summaries) {
    const { id, ...fields } = summary;
    await queue((current) => current.set(db.collection('mobilitySummaries').doc(id), {
      ...fields,
      periodStart: Timestamp.fromDate(fields.periodStart),
      periodEnd: Timestamp.fromDate(fields.periodEnd),
      generatedAt: Timestamp.fromDate(fields.generatedAt),
    }));
  }
  for (const reference of stale) {
    await queue((current) => current.delete(reference));
  }
  await flush();

  return {
    trips: trips.size,
    published: summaries.length,
    suppressed: summaries.filter((summary) => summary.suppressed).length,
    removed: stale.length,
  };
}

async function main() {
  const projectId = process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT ||
    (process.env.FIRESTORE_EMULATOR_HOST ? 'demo-ecocommute-auth' : null);
  if (!projectId) {
    throw new Error('Set GOOGLE_CLOUD_PROJECT (and credentials) or FIRESTORE_EMULATOR_HOST');
  }
  const app = initializeApp({ projectId }, 'publish-summaries');
  try {
    const result = await publishSummaries(getFirestore(app));
    console.log(
      `Published ${result.published} summaries (${result.suppressed} suppressed) ` +
      `from ${result.trips} trips; removed ${result.removed} stale summaries.`,
    );
  } finally {
    await deleteApp(app);
  }
}

if (require.main === module) {
  main().catch((error) => {
    console.error('Mobility summary publication failed:', error.message);
    process.exitCode = 1;
  });
}

module.exports = { REPORTING_THRESHOLD, buildSummaries, publishSummaries };
