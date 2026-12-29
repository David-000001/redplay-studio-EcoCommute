# UM EcoCommute verification

| Scenario | Expected evidence |
|---|---|
| Account access | Registration, sign-in, recovery and sign-out, with student/admin boundaries |
| Trip lifecycle | Valid trip persists; invalid distance rejected; retries create one trip; edits and deletion update history |
| Two students | Each can access only their own journeys and learning progress |
| Calculation | Known fixture distance × factor matches expected result; missing factor remains unknown |
| Comparisons | Alternatives use equal distances and compatible units; weekly totals match displayed trips |
| Learning | Quiz scoring and repeat attempts are consistent; challenges show recorded progress |
| Reporting | Students denied; small groups suppressed; export contains no identifiers or routes |
| Performance | Measure the workload in NFR-01 and report observed percentiles |

Trace FR-01–15 to actual results. Keep emulator evidence distinct from live deployment evidence.

## Recorded evidence

- 23 December 2026: [NFR-02 two-student journey privacy and retry](nfr02-emulator-verification.md) — local Firebase emulators; journey isolation and retry only.
- 25 December 2026: [Weekly mobility summary publication](data-model.md) — local Firestore emulator; 27/27 security tests passed, including 6 publisher tests for suppression, aggregates, idempotence and stale-summary removal. Admin-only reads and client-write denial are covered by the rules suite. Not deployed to the live project.
- 29 December 2026: [NFR-01 100-user save and history performance](nfr01-emulator-performance.md) — local Firebase emulators; 100 users, 2,000 seeded trips, 100 concurrent saves and 100 full-history loads, 0 failures; combined p95 434.476 ms (save 435.351 ms, history 162.890 ms) against the 3,000 ms target. Client-SDK emulator workload only; not Android UI or production latency.
