// Issue #16 — weekly anonymized summary publication.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment } = require('@firebase/rules-unit-testing');
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore, Timestamp } = require('firebase-admin/firestore');
const { buildSummaries, publishSummaries } = require('../publish-summaries.cjs');

const PROJECT_ID = 'demo-ecocommute-auth';
const now = new Date('2026-03-10T08:00:00Z');
const weekDate = new Date('2026-03-04T00:00:00Z');

function trip(overrides = {}) {
  return {
    tripDate: weekDate,
    mode: 'bus',
    distanceKm: 7.5,
    estimateStatus: 'estimated',
    co2eKg: 0.668,
    ...overrides,
  };
}

test('groups at the five-trip threshold are published; four trips are suppressed', () => {
  const summaries = buildSummaries([
    ...Array.from({ length: 4 }, () => trip()),
    ...Array.from({ length: 4 }, () => trip({ mode: 'train', distanceKm: 10, co2eKg: 0.5 })),
  ], now);
  const bus = summaries.find((summary) => summary.mode === 'bus');
  const train = summaries.find((summary) => summary.mode === 'train');

  assert.equal(bus.suppressed, true);
  assert.equal(bus.tripCount, 0);
  assert.equal(bus.totalDistanceKm, 0);
  assert.equal(bus.totalCo2eKg, 0);
  assert.equal(train.suppressed, true);

  const published = buildSummaries([
    ...Array.from({ length: 5 }, () => trip()),
    ...Array.from({ length: 1 }, () => trip({ mode: 'bus', tripDate: new Date('2026-03-04T12:00:00Z') })),
  ], now);
  assert.equal(published.length, 1);
  assert.equal(published[0].suppressed, false);
  assert.equal(published[0].tripCount, 6);
  assert.equal(published[0].totalDistanceKm, 45);
  assert.equal(published[0].totalCo2eKg, 4.008);
});

test('a suppressed group carries no group total and no identifying fields', () => {
  const summary = buildSummaries([
    trip({ note: 'secret note', ownerId: 'student-a' }),
    trip({ note: 'secret note', ownerId: 'student-b' }),
    trip({ note: 'secret note', ownerId: 'student-c' }),
    trip({ note: 'secret note', ownerId: 'student-d' }),
  ], now)[0];
  assert.equal(summary.id, '2026-W10-bus');
  assert.equal(summary.suppressed, true);
  assert.equal(summary.tripCount, 0);
  assert.equal(summary.totalDistanceKm, 0);
  assert.equal(summary.totalCo2eKg, 0);
  assert.deepEqual(Object.keys(summary).sort(), [
    'generatedAt', 'id', 'mode', 'periodEnd', 'periodStart', 'suppressed',
    'totalCo2eKg', 'totalDistanceKm', 'tripCount',
  ]);
  assert.ok(!JSON.stringify(summary).includes('secret note'));
  assert.ok(!JSON.stringify(summary).includes('student-'));
});

test('unavailable emissions remain counted trips without inventing zero emissions', () => {
  const summaries = buildSummaries([
    ...Array.from({ length: 4 }, () => trip()),
    trip({ estimateStatus: 'unavailable', co2eKg: undefined }),
  ], now);
  assert.equal(summaries[0].suppressed, false);
  assert.equal(summaries[0].tripCount, 5);
  assert.equal(summaries[0].totalDistanceKm, 37.5);
  assert.equal(summaries[0].totalCo2eKg, 4 * 0.668);
});

test('weeks are ISO weeks in UTC with Monday starts and inclusive ends', () => {
  const summaries = buildSummaries([
    trip({ tripDate: new Date('2025-12-29T23:59:59Z') }),
    trip({ tripDate: new Date('2026-01-04T23:59:59Z') }),
    trip({ tripDate: new Date('2026-01-05T00:00:00Z') }),
  ], now);
  assert.deepEqual(summaries.map((summary) => summary.id), ['2026-W01-bus', '2026-W02-bus']);
  assert.equal(summaries[0].periodStart.toISOString(), '2025-12-29T00:00:00.000Z');
  assert.equal(summaries[0].periodEnd.toISOString(), '2026-01-04T23:59:59.999Z');
  assert.equal(summaries[1].periodStart.toISOString(), '2026-01-05T00:00:00.000Z');
});

test('invalid trip data fails publication instead of being silently dropped', () => {
  assert.throws(() => buildSummaries([trip({ mode: 'plane' })], now), /Unsupported trip mode/);
  assert.throws(() => buildSummaries([trip({ distanceKm: 0 })], now), /Invalid distanceKm/);
  assert.throws(() => buildSummaries([trip({ estimateStatus: 'unavailable' })], now),
    /Unavailable trip must not carry co2eKg/);
});

let env;
let adminApp;
let db;

test.before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error('Set FIRESTORE_EMULATOR_HOST before running the integration tests');
  }
  env = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: fs.readFileSync(path.resolve(__dirname, '../../firestore.rules'), 'utf8') },
  });
  await env.clearFirestore();
  adminApp = initializeApp({ projectId: PROJECT_ID }, 'publish-summaries-test');
  db = getFirestore(adminApp);
});

test.after(async () => {
  if (env) await env.clearFirestore();
  if (adminApp) await deleteApp(adminApp);
  if (env) await env.cleanup();
});

test('publishes idempotently and updates or removes stale summaries after edits', async () => {
  const busWeek10 = [];
  for (let i = 0; i < 6; i += 1) {
    const ref = db.collection('users').doc(`publisher-test-user-${i}`).collection('trips').doc(`bus-w10-${i}`);
    await ref.set({
      ...trip({ note: `private note ${i}` }),
      tripDate: Timestamp.fromDate(weekDate),
      updatedAt: Timestamp.fromDate(weekDate),
      factorVersion: 'bus-v1',
    });
    busWeek10.push(ref);
  }
  for (let i = 0; i < 4; i += 1) {
    await db.collection('users').doc(`publisher-test-user-train-${i}`).collection('trips').doc(`train-w10-${i}`).set({
      ...trip({ mode: 'train', distanceKm: 10, co2eKg: 0.5 }),
      tripDate: Timestamp.fromDate(weekDate),
      updatedAt: Timestamp.fromDate(weekDate),
      factorVersion: 'train-v1',
    });
  }
  const week11 = new Date('2026-03-11T00:00:00Z');
  await db.collection('users').doc('publisher-test-user-w11').collection('trips').doc('bus-w11').set({
    ...trip(),
    tripDate: Timestamp.fromDate(week11),
    updatedAt: Timestamp.fromDate(week11),
    factorVersion: 'bus-v1',
  });

  const first = await publishSummaries(db, { now });
  assert.deepEqual(first, { trips: 11, published: 3, suppressed: 2, removed: 0 });

  const firstDocs = await db.collection('mobilitySummaries').get();
  const byId = Object.fromEntries(firstDocs.docs.map((document) => [document.id, document.data()]));
  assert.deepEqual(Object.keys(byId).sort(), ['2026-W10-bus', '2026-W10-train', '2026-W11-bus']);
  assert.equal(byId['2026-W10-bus'].suppressed, false);
  assert.equal(byId['2026-W10-bus'].tripCount, 6);
  assert.equal(byId['2026-W10-bus'].totalDistanceKm, 45);
  assert.equal(byId['2026-W10-bus'].totalCo2eKg, 4.008);
  assert.equal(byId['2026-W10-bus'].periodStart.toDate().toISOString(), '2026-03-02T00:00:00.000Z');
  assert.equal(byId['2026-W10-bus'].periodEnd.toDate().toISOString(), '2026-03-08T23:59:59.999Z');
  assert.equal(byId['2026-W10-bus'].generatedAt.toDate().toISOString(), now.toISOString());
  assert.equal(byId['2026-W10-train'].suppressed, true);
  assert.equal(byId['2026-W10-train'].tripCount, 0);
  assert.equal(byId['2026-W11-bus'].suppressed, true);
  assert.deepEqual(Object.keys(byId['2026-W10-bus']).sort(), [
    'generatedAt', 'mode', 'periodEnd', 'periodStart', 'suppressed',
    'totalCo2eKg', 'totalDistanceKm', 'tripCount',
  ]);
  const summaryJson = JSON.stringify(byId);
  assert.ok(!summaryJson.includes('private note'));
  assert.ok(!summaryJson.includes('publisher-test-user'));

  const later = new Date('2026-03-11T09:00:00Z');
  const second = await publishSummaries(db, { now: later });
  assert.deepEqual(second, { trips: 11, published: 3, suppressed: 2, removed: 0 });
  const regenerated = await db.collection('mobilitySummaries').doc('2026-W10-bus').get();
  assert.equal(regenerated.get('generatedAt').toDate().toISOString(), later.toISOString());

  await Promise.all(busWeek10.slice(0, 2).map((ref) => ref.delete()));
  const third = await publishSummaries(db, { now: later });
  assert.equal(third.suppressed, 3);
  const busAfterEdit = await db.collection('mobilitySummaries').doc('2026-W10-bus').get();
  assert.equal(busAfterEdit.get('suppressed'), true);
  assert.equal(busAfterEdit.get('tripCount'), 0);
  assert.equal(busAfterEdit.get('totalDistanceKm'), 0);

  // Deleting all trips in a group must remove the stale aggregate rather than
  // leave a stale published figure.
  for (let i = 0; i < 4; i += 1) {
    await db.collection('users').doc(`publisher-test-user-train-${i}`)
      .collection('trips').doc(`train-w10-${i}`).delete();
  }
  const fourth = await publishSummaries(db, { now: later });
  assert.equal(fourth.removed, 1);
  const finalIds = (await db.collection('mobilitySummaries').get()).docs.map((document) => document.id).sort();
  assert.deepEqual(finalIds, ['2026-W10-bus', '2026-W11-bus']);
});
