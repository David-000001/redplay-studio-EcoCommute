// NFR-01 local-emulator benchmark: 100 authenticated users each save one
// journey through a read+set transaction and then load their full journey
// history with Source.SERVER. The save and query shapes mirror
// android/app/src/main/.../JourneyFormFragment.java and HistoryFragment.java.
//
// Local emulators only. Run from security/:
//   node nfr01-performance.cjs
//   node nfr01-performance.cjs --output ../docs/evidence/nfr01-performance.json
//
// Optional environment variables: NFR01_USERS (default 100),
// NFR01_HISTORY_TRIPS (default 20), NFR01_ROUNDS (default 1),
// NFR01_OUTPUT (same as --output). Seeds synthetic @ecocommute.test accounts
// and never contacts a real Firebase project.
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { execFileSync } = require('node:child_process');
const { performance } = require('node:perf_hooks');

const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const {
  getFirestore,
  FieldValue,
  Timestamp: AdminTimestamp,
} = require('firebase-admin/firestore');
const {
  initializeApp: initializeClientApp,
  deleteApp: deleteClientApp,
} = require('firebase/app');
const {
  getAuth: getClientAuth,
  connectAuthEmulator,
  signInWithEmailAndPassword,
  signOut,
} = require('firebase/auth');
const {
  getFirestore: getClientFirestore,
  connectFirestoreEmulator,
  doc,
  collection,
  query,
  orderBy,
  getDocsFromServer,
  runTransaction,
  serverTimestamp,
  terminate,
  Timestamp,
} = require('firebase/firestore');

const PROJECT_ID = 'demo-ecocommute-auth';
const PASSWORD = 'NFR01-local-2026!';
const TARGET_MS = 3000;
const USER_PREFIX = 'nfr01-user-';
const EMAIL_DOMAIN = '@ecocommute.test';
const DAY_MS = 24 * 60 * 60 * 1000;

const MODES = [
  { mode: 'walk', version: 'walk-v1', rate: 0.0, source: 'IPCC 2006 Vol 2 Ch 3 (Active Transport)' },
  { mode: 'bicycle', version: 'bicycle-v1', rate: 0.0, source: 'IPCC 2006 Vol 2 Ch 3 (Active Transport)' },
  { mode: 'bus', version: 'bus-v1', rate: 0.089, source: 'UK DEFRA 2024, Table: Bus (Local bus avg)' },
  { mode: 'train', version: 'train-v1', rate: 0.041, source: 'UK DEFRA 2024, Table: Rail (National/LRT)' },
  { mode: 'car', version: 'car-v1', rate: 0.171, source: 'UK DEFRA 2024, Table: Passenger vehicles (Medium car)' },
  { mode: 'motorcycle', version: 'motorcycle-v1', rate: 0.103, source: 'UK DEFRA 2024, Table: Motorbikes (Medium motorbike)' },
  { mode: 'rideshare', version: 'rideshare-v1', rate: 0.171, source: 'UK DEFRA 2024, Table: Passenger vehicles (1 passenger Grab)' },
];

function intEnv(name, fallback, min, max) {
  const raw = process.env[name];
  if (raw === undefined || raw === '') return fallback;
  const value = Number(raw);
  if (!Number.isInteger(value) || value < min || value > max) {
    throw new Error(`${name} must be an integer from ${min} to ${max}`);
  }
  return value;
}

function parseEmulator(value, fallbackPort, name) {
  const raw = value || `127.0.0.1:${fallbackPort}`;
  let url;
  try {
    url = new URL(`http://${raw}`);
  } catch {
    throw new Error(`${name} must be host:port`);
  }
  const host = url.hostname;
  const port = Number(url.port || fallbackPort);
  if (!['127.0.0.1', 'localhost', '[::1]'].includes(host)) {
    throw new Error(`Refusing non-local ${name}: ${raw}`);
  }
  if (!Number.isInteger(port) || port <= 0) {
    throw new Error(`Invalid ${name} port in ${raw}`);
  }
  return { host, port };
}

function outputPathFromArgs() {
  const equals = process.argv.find((arg) => arg.startsWith('--output='));
  if (equals) return equals.slice('--output='.length);
  const index = process.argv.indexOf('--output');
  return index >= 0 ? process.argv[index + 1] : process.env.NFR01_OUTPUT || null;
}

const USERS = intEnv('NFR01_USERS', 100, 1, 200);
const HISTORY_TRIPS = intEnv('NFR01_HISTORY_TRIPS', 20, 0, 100);
const ROUNDS = intEnv('NFR01_ROUNDS', 1, 1, 10);
const outputPath = outputPathFromArgs();

const firestoreEmulator = parseEmulator(
  process.env.FIRESTORE_EMULATOR_HOST, 8080, 'FIRESTORE_EMULATOR_HOST',
);
const authEmulator = parseEmulator(
  process.env.FIREBASE_AUTH_EMULATOR_HOST, 9099, 'FIREBASE_AUTH_EMULATOR_HOST',
);
// Keep both the Admin SDK and client SDK pinned to loopback emulators.
process.env.FIRESTORE_EMULATOR_HOST = `${firestoreEmulator.host}:${firestoreEmulator.port}`;
process.env.FIREBASE_AUTH_EMULATOR_HOST = `${authEmulator.host}:${authEmulator.port}`;

function userId(index) {
  return `${USER_PREFIX}${String(index).padStart(3, '0')}`;
}

function emailFor(index) {
  return `${userId(index)}${EMAIL_DOMAIN}`;
}

function distanceFor(index) {
  return 4.5 + (index % 7);
}

function todayUtcStart() {
  const now = new Date();
  return new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));
}

function tripPayload(mode, distanceKm, tripDate, note, clientRequestId, TimestampClass) {
  return {
    tripDate: TimestampClass.fromDate(tripDate),
    mode: mode.mode,
    distanceKm,
    factorVersion: mode.version,
    factorSource: mode.source,
    estimateStatus: 'estimated',
    co2eKg: Math.round(distanceKm * mode.rate * 1000) / 1000,
    note,
    clientRequestId,
  };
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function signInWithRetry(auth, index) {
  let lastError;
  for (let attempt = 1; attempt <= 4; attempt += 1) {
    try {
      const credential = await signInWithEmailAndPassword(auth, emailFor(index), PASSWORD);
      if (credential.user.uid !== userId(index)) {
        throw new Error(`Unexpected uid for ${emailFor(index)}`);
      }
      return;
    } catch (error) {
      lastError = error;
      if (attempt < 4) await sleep(250 * attempt);
    }
  }
  throw lastError;
}

async function ensureSeedUser(adminAuth, adminDb, index) {
  const uid = userId(index);
  const values = {
    email: emailFor(index),
    password: PASSWORD,
    displayName: `NFR-01 user ${String(index).padStart(3, '0')}`,
    emailVerified: true,
  };
  try {
    await adminAuth.getUser(uid);
  } catch (error) {
    if (error.code !== 'auth/user-not-found') throw error;
    await adminAuth.createUser({ uid, ...values });
  }
  await adminAuth.updateUser(uid, values);
  await adminDb.collection('profiles').doc(uid).set({
    displayName: values.displayName,
    role: 'student',
    vendorStatus: 'none',
    createdAt: FieldValue.serverTimestamp(),
  });
  // Start each run from a known empty personal history, then add the fixture.
  await adminDb.recursiveDelete(adminDb.collection('users').doc(uid).collection('trips'));
}

async function seedHistory(adminDb) {
  const today = todayUtcStart().getTime();
  let batch = adminDb.batch();
  let queued = 0;
  async function flush() {
    if (!queued) return;
    await batch.commit();
    batch = adminDb.batch();
    queued = 0;
  }
  for (let user = 0; user < USERS; user += 1) {
    for (let trip = 0; trip < HISTORY_TRIPS; trip += 1) {
      const tripDate = new Date(today - (HISTORY_TRIPS - trip) * DAY_MS);
      const id = `history-${String(trip + 1).padStart(2, '0')}`;
      // Cycle modes per user while keeping a valid factor per document.
      const mode = MODES[(user + trip) % MODES.length];
      const payload = tripPayload(
        mode,
        distanceFor(user),
        tripDate,
        `NFR-01 seeded history ${trip + 1}`,
        `nfr01-history-${user}-${trip}`,
        AdminTimestamp,
      );
      batch.set(adminDb.collection('users').doc(userId(user)).collection('trips').doc(id), {
        ...payload,
        // Admin writes bypass serverTimestamp rules; the client save below
        // still exercises the real serverTimestamp path.
        updatedAt: AdminTimestamp.fromMillis(tripDate.getTime()),
      });
      queued += 1;
      if (queued >= 400) await flush();
    }
  }
  await flush();
}

async function runPool(items, concurrency, worker) {
  let next = 0;
  async function lane() {
    while (next < items.length) {
      const item = items[next];
      next += 1;
      await worker(item);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, lane));
}

async function createClients() {
  const clients = new Array(USERS);
  await runPool(Array.from({ length: USERS }, (_, index) => index), 10, async (index) => {
    const app = initializeClientApp({
      apiKey: 'demo-only-not-a-real-firebase-key',
      projectId: PROJECT_ID,
      appId: `1:1234567890:web:${index}`,
    }, `nfr01-client-${index}`);
    const auth = getClientAuth(app);
    connectAuthEmulator(auth, `http://${authEmulator.host}:${authEmulator.port}`, {
      disableWarnings: true,
    });
    const db = getClientFirestore(app);
    connectFirestoreEmulator(db, firestoreEmulator.host, firestoreEmulator.port);
    await signInWithRetry(auth, index);
    clients[index] = { index, uid: userId(index), app, auth, db };
  });
  return clients;
}

function makeGate(expected) {
  let arrived = 0;
  let release;
  const released = new Promise((resolve) => { release = resolve; });
  return {
    async wait() {
      arrived += 1;
      if (arrived === expected) release();
      await released;
    },
  };
}

function nearestRank(sorted, percentile) {
  return sorted[Math.min(
    sorted.length - 1,
    Math.max(0, Math.ceil(percentile * sorted.length) - 1),
  )];
}

function summarize(samples) {
  if (samples.length === 0) {
    return { count: 0, failed: 0, minMs: null, p50Ms: null, p95Ms: null, p99Ms: null, maxMs: null, meanMs: null };
  }
  const sorted = [...samples].sort((a, b) => a - b);
  const rounded = (value) => Math.round(value * 1000) / 1000;
  return {
    count: samples.length,
    failed: 0,
    minMs: rounded(sorted[0]),
    p50Ms: rounded(nearestRank(sorted, 0.50)),
    p95Ms: rounded(nearestRank(sorted, 0.95)),
    p99Ms: rounded(nearestRank(sorted, 0.99)),
    maxMs: rounded(sorted[sorted.length - 1]),
    meanMs: rounded(samples.reduce((sum, value) => sum + value, 0) / samples.length),
  };
}

async function main() {
  const startedAt = new Date();
  const adminApp = initializeApp({ projectId: PROJECT_ID }, 'nfr01-admin');
  let clients = [];
  let adminAuth;
  let adminDb;
  try {
    adminAuth = getAuth(adminApp);
    adminDb = getFirestore(adminApp);

    console.log(`NFR-01 benchmark: ${USERS} users, ${HISTORY_TRIPS} seeded trips/user, ${ROUNDS} round(s) on ${PROJECT_ID}`);
    for (let index = 0; index < USERS; index += 1) {
      await ensureSeedUser(adminAuth, adminDb, index);
    }
    await seedHistory(adminDb);
    console.log(`Seeded ${USERS * HISTORY_TRIPS} historical trips and ${USERS} profiles.`);

    clients = await createClients();
    console.log(`Signed in ${clients.length} client users.`);

    const saveSamples = [];
    const historySamples = [];
    const failures = [];
    const perRound = [];
    for (let round = 1; round <= ROUNDS; round += 1) {
      const gate = makeGate(USERS);
      const roundResults = await Promise.all(clients.map(async (client) => {
        const id = `benchmark-r${round}-u${client.index}`;
        const ref = doc(client.db, 'users', client.uid, 'trips', id);
        const tripDate = todayUtcStart();
        const data = tripPayload(MODES[2], 7.5, tripDate, 'NFR-01 benchmark save', id, Timestamp);
        // Use the same server timestamp write contract as a real client save.
        data.updatedAt = serverTimestamp();

        await gate.wait();
        const saveStart = performance.now();
        let saveError = null;
        try {
          await runTransaction(client.db, async (transaction) => {
            await transaction.get(ref);
            transaction.set(ref, data);
          });
        } catch (error) {
          saveError = error;
        }
        const saveMs = performance.now() - saveStart;
        saveSamples.push(saveMs);
        if (saveError) {
          failures.push({ round, user: client.index, operation: 'save', error: String(saveError) });
        }

        const historyStart = performance.now();
        let historyError = null;
        try {
          const history = await getDocsFromServer(
            query(
              collection(client.db, 'users', client.uid, 'trips'),
              orderBy('tripDate', 'desc'),
            ),
          );
          const expected = HISTORY_TRIPS + round;
          if (history.size !== expected) {
            historyError = new Error(`Expected ${expected} history documents, got ${history.size}`);
          }
        } catch (error) {
          historyError = error;
        }
        const historyMs = performance.now() - historyStart;
        historySamples.push(historyMs);
        if (historyError) {
          failures.push({ round, user: client.index, operation: 'history', error: String(historyError) });
        }
        return {
          round,
          user: client.index,
          saveMs: Math.round(saveMs * 1000) / 1000,
          historyMs: Math.round(historyMs * 1000) / 1000,
          saveError: saveError ? String(saveError) : null,
          historyError: historyError ? String(historyError) : null,
        };
      }));
      perRound.push({
        round,
        save: summarize(roundResults.map((result) => result.saveMs)),
        history: summarize(roundResults.map((result) => result.historyMs)),
      });
    }

    const save = summarize(saveSamples);
    save.failed = failures.filter((failure) => failure.operation === 'save').length;
    const history = summarize(historySamples);
    history.failed = failures.filter((failure) => failure.operation === 'history').length;
    const combined = summarize([...saveSamples, ...historySamples]);
    combined.failed = failures.length;
    const report = {
      generatedAt: startedAt.toISOString(),
      source: 'security/nfr01-performance.cjs',
      target: {
        thresholdMs: TARGET_MS,
        criterion: '95% of trip-save and history operations within 3000 ms',
        met: failures.length === 0 && combined.p95Ms !== null && combined.p95Ms <= TARGET_MS,
      },
      environment: {
        platform: process.platform,
        osRelease: os.release(),
        arch: process.arch,
        cpuModel: (os.cpus()[0] && os.cpus()[0].model || '').trim(),
        cpuCount: os.cpus().length,
        totalMemoryGiB: Math.round((os.totalmem() / 1024 ** 3) * 10) / 10,
        node: process.version,
        projectId: PROJECT_ID,
        network: 'loopback only (127.0.0.1)',
        firestoreEmulator: `${firestoreEmulator.host}:${firestoreEmulator.port}`,
        authEmulator: `${authEmulator.host}:${authEmulator.port}`,
        gitBranch: getGit(['rev-parse', '--abbrev-ref', 'HEAD']),
        gitCommit: getGit(['rev-parse', 'HEAD']),
      },
      workload: {
        users: USERS,
        rounds: ROUNDS,
        concurrency: USERS,
        existingTripsPerUser: HISTORY_TRIPS,
        tripsSeeded: USERS * HISTORY_TRIPS,
        benchmarkSaves: USERS * ROUNDS,
        saveOperation: 'Firestore client runTransaction(read existing doc, set new trip)',
        historyOperation: 'Firestore client getDocsFromServer on own trips ordered by tripDate desc; no limit',
        savePayload: { mode: 'bus', distanceKm: 7.5, estimateStatus: 'estimated' },
        historyDocsReturnedPerUser: HISTORY_TRIPS + ROUNDS,
        signInAndSeedIncluded: false,
      },
      results: { save, history, combined },
      perRound,
      rawLatencyMs: {
        save: saveSamples.map((value) => Math.round(value * 1000) / 1000),
        history: historySamples.map((value) => Math.round(value * 1000) / 1000),
      },
      failures,
      notes: [
        'All operations used the Firebase client SDK against local Auth and Firestore emulators.',
        'The save is a transaction with a pre-read, matching JourneyFormFragment.save().',
        'The history query loads the full personal trip collection with Source.SERVER, matching HistoryFragment.loadJourneys().',
        'Auth registration/sign-in and fixture seeding are setup only and are not included in the timings.',
        'This is local host/emulator evidence, not a measurement of Android UI rendering, mobile hardware or production network latency.',
      ],
    };

    console.log('\nNFR-01 results (nearest-rank percentiles)');
    console.log(`  Save:    n=${save.count} failed=${save.failed} p50=${save.p50Ms}ms p95=${save.p95Ms}ms p99=${save.p99Ms}ms`);
    console.log(`  History: n=${history.count} failed=${history.failed} p50=${history.p50Ms}ms p95=${history.p95Ms}ms p99=${history.p99Ms}ms`);
    console.log(`  Combined:n=${combined.count} failed=${combined.failed} p50=${combined.p50Ms}ms p95=${combined.p95Ms}ms p99=${combined.p99Ms}ms`);
    console.log(`  Target:  p95 <= ${TARGET_MS}ms -> ${report.target.met ? 'PASS' : 'FAIL'}`);
    if (outputPath) {
      const resolved = path.resolve(outputPath);
      fs.mkdirSync(path.dirname(resolved), { recursive: true });
      fs.writeFileSync(resolved, `${JSON.stringify(report, null, 2)}\n`);
      console.log(`Wrote ${resolved}`);
    }
    if (!report.target.met) process.exitCode = 1;
  } finally {
    await Promise.all(clients.filter(Boolean).map(async (client) => {
      try {
        await terminate(client.db);
        await signOut(client.auth);
        await deleteClientApp(client.app);
      } catch (error) {
        console.error(`Client cleanup ${client.index} failed:`, error.message);
      }
    }));
    await deleteApp(adminApp);
  }
}

function getGit(args) {
  try {
    return execFileSync('git', args, { cwd: __dirname, encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
  } catch {
    return null;
  }
}

main().catch((error) => {
  console.error('NFR-01 benchmark failed:', error);
  process.exitCode = 1;
});
