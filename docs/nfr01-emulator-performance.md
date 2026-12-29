# NFR-01: 100-user journey save and history performance

**Date:** 29 December 2026  
**Requirement:** [NFR-01](requirements.md) — "95% of trip-save and history operations within three seconds in a documented 100-concurrent-user workload"  
**Verification issue:** [#19](https://github.com/David-000001/redplay-studio-EcoCommute/issues/19) (performance part)  
**Result:** Passed on local Firebase emulators; combined p95 **434.476 ms** (0.43 s) against the 3 s target.

This run measures the NFR-01 workload: 100 authenticated users each save one journey and then load their full journey history. It uses synthetic local accounts and the Firebase clients, against local Auth and Firestore emulators. No live Firebase project, real account or personal data was used.

![NFR-01 p95 results and per-operation latency distribution](evidence/nfr01-performance-2026-12-29.png)

## Environment

| Item | Value |
|---|---|
| Host | Apple M5, 10 logical CPUs, 24 GiB RAM |
| OS | macOS 27.2.1 (Darwin 27.2.0, arm64) |
| Node.js | v24.21.0 |
| Firebase CLI | 14.27.0 |
| Firestore Emulator | v1.19.8 |
| Java | OpenJDK 21.0.13 (Microsoft build) |
| Project | `demo-ecocommute-auth` (local Auth + Firestore emulators) |
| Network | Loopback only (`127.0.0.1`) |
| Branch and commit | `test/issue-19-nfr01-performance`, script commit `c220d4c` |
| Evidence time | 29 December 2026, 20:27 MYT |

## Workload

- **100** synthetic authenticated accounts (`nfr01-user-001` to `nfr01-user-100`, `@ecocommute.test`).
- **20** pre-existing trips per account (2,000 seeded trips), cycling through the supported transport modes.
- **100 concurrent saves**, each a Firestore client `runTransaction` that reads the existing document and sets one new Public bus trip of 7.5 km.
- **100 concurrent history loads**, each a client `getDocsFromServer` query over the user's own trips ordered by `tripDate` descending, with no limit. Each load returns **21** documents (20 seeded + 1 benchmark save).
- **One measured round** (100 saves + 100 history loads = 200 timed operations). Total trips in the dataset after the round: 2,100.
- All 100 users started their save together from a shared gate. Each history load started immediately after that user's save completed, so the two operation types overlap under load.

Auth sign-in and fixture seeding run in the same script but are setup only; they are excluded from the timings. The save and history query shapes mirror the app's local journey save (`JourneyFormFragment.save()`) and history load (`HistoryFragment.loadJourneys()`).

## Results

Times are milliseconds. Percentiles use nearest rank: sorted index `ceil(p × n) − 1`.

| Operation | n | Failed | p50 | p95 | p99 | Max |
|---|---:|---:|---:|---:|---:|---:|
| Trip save | 100 | 0 | 428.746 | **435.351** | 435.915 | 436.144 |
| History load | 100 | 0 | 104.938 | **162.890** | 171.963 | 178.308 |
| Combined | 200 | 0 | 178.308 | **434.476** | 435.645 | 436.144 |

**NFR-01 result:** the combined p95 is **434.476 ms**, well within the **3,000 ms** target (about 6.9× headroom). All 200 timed operations succeeded.

The combined p95 is slightly lower than the save p95 because it is a percentile of the pooled 200-operation sample: half of that sample is the faster history load, so the combined 95th-percentile rank falls among the middle of the save distribution. Both the separate and combined figures pass the target. The NFR target is assessed on the combined save + history population.

Evidence:

- [`nfr01-performance-2026-12-29.json`](evidence/nfr01-performance-2026-12-29.json) — environment, workload, summaries, raw latency arrays and failure list.
- [`nfr01-performance-2026-12-29.log`](evidence/nfr01-performance-2026-12-29.log) — script output.
- [`nfr01-performance-2026-12-29.png`](evidence/nfr01-performance-2026-12-29.png) — video/report-ready summary board.

## Reproduce

Start the local emulators from `security/` in one terminal:

```bash
npm run emulators
```

Then run the benchmark from `security/` in another terminal:

```bash
FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 \
FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 \
npm run benchmark -- --output ../docs/evidence/nfr01-performance-2026-12-29.json
```

The script defaults to 100 users, 20 prior trips per user and one round; `NFR01_USERS`, `NFR01_HISTORY_TRIPS`, `NFR01_ROUNDS` and `--output` can override them for smoke runs. It refuses non-loopback Auth or Firestore hosts and only touches synthetic `nfr01-user-*` accounts. The measured JSON records the current Git branch and commit.

## What this does and does not prove

This is local emulator evidence for the client-SDK save and history operations. It covers 100 concurrent authenticated users, full-history reads, and one read+set transaction per user.

It is **not** evidence of Android UI rendering, mobile CPU/network performance, cold-start time, production Firestore quotas, or production network latency. Auth sign-in and seeding are excluded from the timings. Each user writes a separate document, so concurrent edits to the same journey are not exercised. The dataset is synthetic and the run used a warm, already-running local emulator. The report should present the result as a local emulator benchmark, with those limits.

## Automated checks

- `npm --prefix security run benchmark` completed with 0 failed operations and `target.met = true`.
- The JSON contains 100 save samples and 100 history samples, all with numeric latency values.
- `git diff --check` passed before the evidence was committed.
