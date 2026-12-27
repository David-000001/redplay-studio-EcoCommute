# NFR-02: two-student journey privacy and retry idempotency

> Note (28 December 2026): the local emulator project and fixture logins were later renamed to `demo-ecocommute-auth` and `@ecocommute.test`. This record keeps the names that were actually used during the 23 December run, to match the evidence images.

**Date:** 23 December 2026  
**Issue:** [#18](https://github.com/David-000001/redplay-studio-EcoCommute/issues/18) · **Video:** [#20](https://github.com/David-000001/redplay-studio-EcoCommute/issues/20)  
**Result:** Passed for the journey checks below, on local Firebase emulators.

This run records the privacy evidence requested for the demo video: two student accounts use the same emulator and app build, one student cannot see the other's journeys, and saving the same journey again does not create a second one. It uses synthetic local fixture accounts only.

## Environment

- Android emulator `Medium_Phone_API_37.0`, Android 17 (API 37), arm64.
- Native Android `localDebug` build `0.2.0` (versionCode 2), package `com.example.um_foodloop.local`.
- Firebase Local Emulator Suite Auth and Firestore, project `demo-foodloop-auth`.
- Branch `test/issue-18-privacy-retry`, based on `580821b`, plus the journey form fixes and regression test in this PR.
- No production Firebase project, real student account or personal data was used.

## Accounts

| Role | Email | Local UID |
|---|---|---|
| Student A | `student@foodloop.test` | `local-student` |
| Student B | `student2@foodloop.test` | `local-student2` |
| Administrator | `admin@foodloop.test` | `local-admin` |

`student2@foodloop.test` was added to `security/seed-emulators.cjs` and `docs/team-handoff.md` with the same local fixture password as the existing student fixture.

## Device flow and result

1. Student A signs in and saves Public bus, 7.5 km, note "Student A bus to campus".
2. Student A opens Journey History: **1 journey**.
3. Student A signs out. Student B signs in on the same emulator and build.
4. Student B opens Journey History: **"No journeys saved yet. Add a journey first."**
5. Student B signs out and Student A signs in again: **1 journey**.
6. Student A reopens that journey, checks that Public bus and the note are restored, and taps Save again 47 seconds after the first save.
7. Journey History still shows **1 journey**.

![Student A has one journey; Student B has none](evidence/nfr02-isolation-2026-12-23.png)

![Student A reopens the journey and retries Save; history stays at one](evidence/nfr02-retry-2026-12-23.png)

## Direct Firestore checks

Twelve authenticated REST checks were run against the Firestore emulator after the device run:

| Check | Result |
|---|---|
| Student A lists and reads their own journey | HTTP 200 |
| Student B lists, reads, edits or deletes Student A's journey | HTTP 403 for all four requests |
| Administrator lists or reads Student A's journey | HTTP 403 for both requests |
| Student A lists or reads Student B's journeys | HTTP 403 for both requests |
| Student B reads their own (empty) journey collection | HTTP 200 |

After the denied edit and delete attempts, Student A's original journey still read back successfully. The retry left one document with the same ID (`7bc2e67e-c855-431b-bd3c-e3509bf2dd25`), the same `createTime`, and only `updatedAt` changed.

The full check summary is in [`nfr02-journey-privacy-2026-12-23.json`](evidence/nfr02-journey-privacy-2026-12-23.json). Raw REST responses and the 70.3-second trimmed video are kept in the local evidence hand-in bundle because they contain local fixture emails.

## Automated checks

| Check | Result |
|---|---|
| `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 npm --prefix security test` | 21 passed |
| `android/gradlew -p android testLocalDebugUnitTest` | passed |
| `Nfr02JourneyTest` instrumentation test on the API 37 emulator | `OK (1 test)` |

The new `Nfr02JourneyTest` covers the same journey flow programmatically: one journey after opening and retrying, with mode and note restored. The API 37 emulator requires `android.permission.ACCESS_LOCAL_NETWORK` for connections to the host emulators; the local device run was repeated after granting it. CI uses API 35, where this permission does not apply.

## What this does and does not prove

This is local emulator evidence, not production firewall evidence. It covers personal journey isolation, administrator denial for journeys, and a retried save. The Firestore rules suite also exercises quiz ownership, challenge progress and admin-only reporting, but those areas are not shown in this device flow. Concurrent edits and aggregate consistency after edits/deletes are also outside this run; issue #18 should remain open for those acceptance criteria.

The retry is idempotent in document identity and count. It updates `updatedAt`, so the record is not byte-for-byte unchanged.
