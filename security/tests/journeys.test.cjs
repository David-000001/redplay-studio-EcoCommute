// Issue #7 — journey schema and access rules.
// Requires the Firestore emulator only: `npm run verify` in security/.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertSucceeds, assertFails } =
  require('@firebase/rules-unit-testing');
const {
  doc, setDoc, getDoc, getDocs, updateDoc, deleteDoc, collection,
  query, where, orderBy, serverTimestamp, Timestamp,
} = require('firebase/firestore');

let env;
test.before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-ecocommute-auth',
    firestore: { rules: fs.readFileSync(path.resolve(__dirname, '../../firestore.rules'), 'utf8') },
  });
});
test.after(async () => { await env.cleanup(); });
test.beforeEach(async () => { await env.clearFirestore(); });

function context(uid) {
  return env.authenticatedContext(uid).firestore();
}
async function seedStudent(uid = 'studentA') {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'profiles', uid), {
      displayName: `Student ${uid}`,
      role: 'student',
      vendorStatus: 'none',
      createdAt: serverTimestamp(),
    });
  });
}
async function seedAdmin(uid = 'admin1') {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'profiles', uid), {
      displayName: 'Approved administrator',
      role: 'admin',
      vendorStatus: 'none',
      createdAt: serverTimestamp(),
    });
  });
}
async function seedFactor(factorId = 'bus-v1') {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'emissionFactors', factorId), {
      mode: 'bus',
      version: 'v1',
      valueKgCo2ePerKm: 0.089,
      unit: 'kg_co2e_per_km',
      boundary: 'direct',
      source: 'university fixture, pending review',
      geography: 'MY',
      effectiveFrom: Timestamp.fromDate(new Date('2026-01-01T00:00:00Z')),
    });
  });
}

const yesterday = () => Timestamp.fromDate(new Date(Date.now() - 24 * 60 * 60 * 1000));

// Fields explicitly set to undefined are dropped, so a test can assert that an
// absent estimate value is rejected rather than silently written as null.
function journey(overrides = {}) {
  const payload = {
    tripDate: yesterday(),
    mode: 'bus',
    distanceKm: 7.5,
    factorVersion: 'bus-v1',
    estimateStatus: 'estimated',
    co2eKg: 0.668,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
  for (const key of Object.keys(payload)) {
    if (payload[key] === undefined) delete payload[key];
  }
  return payload;
}

test('an owner can create, read and list a valid journey', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  const ref = doc(collection(db, 'users', 'studentA', 'trips'), 'trip-1');
  await assertSucceeds(setDoc(ref, journey()));
  const stored = await assertSucceeds(getDoc(ref));
  assert.equal(stored.data().distanceKm, 7.5);
  assert.equal(stored.data().mode, 'bus');
  await assertSucceeds(getDocs(collection(db, 'users', 'studentA', 'trips')));
});

test('an unavailable estimate never stores a CO2e number', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  const ok = doc(db, 'users', 'studentA', 'trips', 'no-factor');
  await assertSucceeds(setDoc(ok, journey({ estimateStatus: 'unavailable', co2eKg: undefined })));
  const bad = doc(db, 'users', 'studentA', 'trips', 'fake-zero');
  await assertFails(setDoc(bad, journey({ estimateStatus: 'unavailable', co2eKg: 0 })));
  const missing = doc(db, 'users', 'studentA', 'trips', 'missing-number');
  await assertFails(setDoc(missing, journey({ estimateStatus: 'estimated', co2eKg: undefined })));
});

test('invalid distances and modes are rejected at write time', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  for (const [id, overrides] of [
    ['zero', { distanceKm: 0 }],
    ['negative', { distanceKm: -3 }],
    ['string', { distanceKm: '7.5' }],
    ['nan', { distanceKm: Number.NaN }],
    ['too-far', { distanceKm: 1001 }],
    ['bad-mode', { mode: 'teleport' }],
    ['future-trip', { tripDate: Timestamp.fromDate(new Date(Date.now() + 7 * 24 * 3600 * 1000)) }],
    ['no-factor-version', { factorVersion: '' }],
  ]) {
    await assertFails(setDoc(doc(db, 'users', 'studentA', 'trips', id), journey(overrides)));
  }
});

test('a second student can never read, list, update or delete another journey', async () => {
  await seedStudent('studentA');
  await seedStudent('studentB');
  const aRef = doc(context('studentA'), 'users', 'studentA', 'trips', 'trip-1');
  await assertSucceeds(setDoc(aRef, journey()));

  const bDb = context('studentB');
  await assertFails(getDoc(doc(bDb, 'users', 'studentA', 'trips', 'trip-1')));
  await assertFails(getDocs(collection(bDb, 'users', 'studentA', 'trips')));
  await assertFails(getDocs(query(collection(bDb, 'users', 'studentA', 'trips'),
    where('mode', '==', 'bus'))));
  await assertFails(updateDoc(doc(bDb, 'users', 'studentA', 'trips', 'trip-1'), { distanceKm: 1 }));
  await assertFails(deleteDoc(doc(bDb, 'users', 'studentA', 'trips', 'trip-1')));
  // ...and cannot plant a journey inside someone else's subtree.
  await assertFails(setDoc(doc(bDb, 'users', 'studentA', 'trips', 'injected'), journey()));
});

test('journey edits stay inside the schema and cannot add privileged fields', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  const ref = doc(db, 'users', 'studentA', 'trips', 'trip-1');
  await assertSucceeds(setDoc(ref, journey()));

  await assertSucceeds(updateDoc(ref, { distanceKm: 9, co2eKg: 0.801, updatedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(ref, { tripDate: yesterday(), updatedAt: serverTimestamp() }));

  await assertFails(updateDoc(ref, { distanceKm: 10, adminNote: 'hello' }));
  await assertFails(updateDoc(ref, { distanceKm: 10, verifiedBy: 'admin1' }));
  await assertFails(updateDoc(ref, { distanceKm: 10, co2eKg: null }));
  await assertFails(updateDoc(ref, { distanceKm: 10 }));
  await assertFails(setDoc(ref, journey({ distanceKm: 10, adminNote: 'x' })));
});

test('a retried save with the same stable id produces one journey', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  const ref = doc(db, 'users', 'studentA', 'trips', 'stable-request-id');
  // The Android repository supplies the document id and replays the identical
  // payload on retry: no duplicate record, no permission error.
  await assertSucceeds(setDoc(ref, journey({ clientRequestId: 'stable-request-id' })));
  await assertSucceeds(setDoc(ref, journey({ clientRequestId: 'stable-request-id' })));
  await assertSucceeds(setDoc(ref, journey({ clientRequestId: 'stable-request-id' })));
  const snapshot = await assertSucceeds(getDocs(collection(db, 'users', 'studentA', 'trips')));
  assert.equal(snapshot.size, 1);
});

test('personal history can be filtered by period and mode', async () => {
  await seedStudent('studentA');
  const db = context('studentA');
  const trips = collection(db, 'users', 'studentA', 'trips');
  await assertSucceeds(setDoc(doc(trips, 'old-bus'),
    journey({ tripDate: Timestamp.fromDate(new Date('2026-01-05T08:00:00Z')) })));
  await assertSucceeds(setDoc(doc(trips, 'new-bus'),
    journey({ tripDate: Timestamp.fromDate(new Date('2026-03-05T08:00:00Z')) })));
  await assertSucceeds(setDoc(doc(trips, 'new-walk'), journey({
    tripDate: Timestamp.fromDate(new Date('2026-03-05T08:00:00Z')),
    mode: 'walk', factorVersion: 'walk-v1', co2eKg: 0,
  })));
  const filtered = await assertSucceeds(getDocs(query(trips,
    where('mode', '==', 'bus'),
    where('tripDate', '>=', Timestamp.fromDate(new Date('2026-03-01T00:00:00Z'))),
    orderBy('tripDate', 'desc'))));
  assert.equal(filtered.size, 1);
  assert.equal(filtered.docs[0].id, 'new-bus');
});

test('administrators gain no read path into personal journeys', async () => {
  await seedStudent('studentA');
  await seedAdmin('admin1');
  await assertSucceeds(setDoc(doc(context('studentA'), 'users', 'studentA', 'trips', 'trip-1'), journey()));
  const adminDb = context('admin1');
  await assertFails(getDoc(doc(adminDb, 'users', 'studentA', 'trips', 'trip-1')));
  await assertFails(getDocs(collection(adminDb, 'users', 'studentA', 'trips')));
});

test('emission factors are readable reference data and client-write denied', async () => {
  await seedFactor('bus-v1');
  await seedStudent('studentA');
  await assertSucceeds(getDoc(doc(context('studentA'), 'emissionFactors', 'bus-v1')));
  await assertFails(setDoc(doc(context('studentA'), 'emissionFactors', 'bus-v1'), {
    mode: 'bus', version: 'v2', valueKgCo2ePerKm: 0.001,
  }));
  const anonymous = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(anonymous, 'emissionFactors', 'bus-v1')));
});

test('anonymized summaries stay admin-only and are never client-written', async () => {
  await seedStudent('studentA');
  await seedAdmin('admin1');
  const summaryId = '2026-W11-bus';
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'mobilitySummaries', summaryId), {
      periodStart: Timestamp.fromDate(new Date('2026-03-09T00:00:00Z')),
      periodEnd: Timestamp.fromDate(new Date('2026-03-15T23:59:59Z')),
      mode: 'bus',
      tripCount: 12,
      totalDistanceKm: 84.0,
      totalCo2eKg: 7.476,
      suppressed: false,
      generatedAt: serverTimestamp(),
    });
  });
  await assertSucceeds(getDoc(doc(context('admin1'), 'mobilitySummaries', summaryId)));
  await assertSucceeds(getDocs(collection(context('admin1'), 'mobilitySummaries')));
  await assertFails(getDoc(doc(context('studentA'), 'mobilitySummaries', summaryId)));
  await assertFails(getDocs(collection(context('studentA'), 'mobilitySummaries')));
  await assertFails(setDoc(doc(context('admin1'), 'mobilitySummaries', 'forged'), {
    periodStart: serverTimestamp(), periodEnd: serverTimestamp(), mode: 'bus',
    tripCount: 1, totalDistanceKm: 1, totalCo2eKg: 1, suppressed: false,
    generatedAt: serverTimestamp(),
  }));
});

test('quiz attempts are owner-scoped, append-only and score-consistent', async () => {
  await seedStudent('studentA');
  await seedStudent('studentB');
  const db = context('studentA');
  const attempts = collection(db, 'users', 'studentA', 'quizAttempts');
  await assertSucceeds(setDoc(doc(attempts, 'attempt-1'), {
    lessonId: 'lesson-01',
    score: 4,
    totalQuestions: 5,
    answers: ['a', 'b', 'c', 'd', 'a'],
    attemptedAt: serverTimestamp(),
    createdAt: serverTimestamp(),
  }));
  await assertFails(setDoc(doc(attempts, 'cheat'), {
    lessonId: 'lesson-01', score: 6, totalQuestions: 5, answers: [],
    attemptedAt: serverTimestamp(), createdAt: serverTimestamp(),
  }));
  await assertFails(updateDoc(doc(db, 'users', 'studentA', 'quizAttempts', 'attempt-1'), { score: 5 }));
  await assertFails(deleteDoc(doc(db, 'users', 'studentA', 'quizAttempts', 'attempt-1')));
  await assertFails(getDoc(doc(context('studentB'), 'users', 'studentA', 'quizAttempts', 'attempt-1')));
});

test('challenge progress is owner-scoped and only moves forward', async () => {
  await seedStudent('studentA');
  await seedStudent('studentB');
  const db = context('studentA');
  const ref = doc(db, 'users', 'studentA', 'challengeProgress', 'car-free-week');
  await assertSucceeds(setDoc(ref, {
    challengeId: 'car-free-week',
    status: 'joined',
    progress: 0,
    targetCount: 5,
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(updateDoc(ref, { progress: 2, updatedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(ref, { progress: 5, status: 'completed', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { progress: 1, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { progress: 9, updatedAt: serverTimestamp() }));
  await assertFails(deleteDoc(ref));
  await assertFails(setDoc(doc(context('studentB'), 'users', 'studentB', 'challengeProgress', 'car-free-week'), {
    challengeId: 'car-free-week', status: 'completed', progress: 5, targetCount: 5,
    joinedAt: serverTimestamp(), updatedAt: serverTimestamp(),
  }));
  await assertFails(getDoc(doc(context('studentB'), 'users', 'studentA', 'challengeProgress', 'car-free-week')));
});

test('anonymous and unregistered sessions are denied all mobility writes', async () => {
  const anonymous = env.unauthenticatedContext().firestore();
  await assertFails(getDocs(collection(anonymous, 'users', 'studentA', 'trips')));
  await assertFails(setDoc(doc(anonymous, 'users', 'anonymous', 'trips', 'trip-1'), journey()));

  // A valid auth token without a registered profile is not enough.
  const ghost = context('ghost');
  await assertFails(setDoc(doc(ghost, 'users', 'ghost', 'trips', 'trip-1'), journey()));
});

test('unlisted collections remain fail-closed', async () => {
  await seedStudent('studentA');
  await seedAdmin('admin1');
  const db = context('studentA');
  await assertFails(getDoc(doc(db, 'claims', 'studentA')));
  await assertFails(setDoc(doc(db, 'auditLogs', 'entry'), { action: 'grant-admin' }));
  await assertFails(setDoc(doc(context('admin1'), 'auditLogs', 'entry'), { action: 'grant-admin' }));
  await assertFails(setDoc(doc(db, 'users', 'studentA', 'adminNotes', 'n1'), { note: 'x' }));
});
