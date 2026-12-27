# UM EcoCommute data model and access contract

Status: agreed for milestone **architecture** (issue #7, owner ZHOU RUILIN).
This document is the shared contract for journey logging (#10), history and
filters (#11), comparisons (#12), trends (#13), learning (#14, #15) and
aggregate reporting (#16). The executable half of the contract is
[`firestore.rules`](../firestore.rules) plus the emulator suites in
`security/tests/`.

Change this document and the rules together. A field or path that is not
listed here is not writable by handset clients; the catch-all rule denies it.

## Conventions

| Topic | Decision |
|---|---|
| Path naming | `users/{uid}/...` for personal data, top-level collections for shared and derived data |
| Document ids | Supplied by the client, stable across retries (a UUID or a trimmed `clientRequestId`) |
| Timestamps | `timestamp`; domain dates (`tripDate`, `periodStart`) are start-of-day instants |
| Units | Distance in kilometres, estimates in kilograms of CO₂ equivalent per passenger-km |
| Missing vs zero | An unavailable estimate has **no** `co2eKg` field. `0` is only ever a real estimate (for example walking) |
| Identity | `request.auth.uid` is the only accepted owner. No client-supplied owner field exists |
| Accounts | Only `profiles/{uid}` exists today; `users/{uid}` is not a profile document, only a parent for personal subcollections |

## Collections

### `users/{uid}/trips/{tripId}` — personal journeys (M2/M3)

| Field | Type | Required | Invariant |
|---|---|---|---|
| `tripDate` | timestamp | yes | `2024-01-01 ≤ tripDate ≤ request.time`; the date the commute happened |
| `mode` | string | yes | one of `walk`, `bicycle`, `bus`, `train`, `car`, `motorcycle`, `rideshare` |
| `distanceKm` | number | yes | finite, `> 0`, `≤ 1000`; NaN is rejected |
| `factorVersion` | string | yes | 1–40 chars; the emitted-factor revision used for the estimate |
| `factorSource` | string | no | ≤ 80 chars; citation key of the factor row |
| `estimateStatus` | string | yes | `estimated` or `unavailable` |
| `co2eKg` | number | conditional | required when `estimated` (finite, `0 ≤ co2eKg ≤ 100000`); forbidden when `unavailable` |
| `note` | string | no | ≤ 280 chars; free text, never shown to administrators |
| `clientRequestId` | string | no | 1–64 chars; the handset request id used for idempotent retries |
| `updatedAt` | timestamp | yes | must equal `request.time` on every write |

There is deliberately **no** `createdAt` and no `ownerId`: the payload is
replayable, so a retried save with the same document id overwrites the same
document instead of duplicating it (FR-06), and ownership is structural.

```json
{
  "tripDate": "2026-03-05T00:00:00Z",
  "mode": "bus",
  "distanceKm": 7.5,
  "factorVersion": "bus-v1",
  "factorSource": "fixture-pending-review",
  "estimateStatus": "estimated",
  "co2eKg": 0.668,
  "note": "KTM to faculty",
  "clientRequestId": "0e1c9b3a-6a54-4d3f-9d0e-1a2b3c4d5e6f",
  "updatedAt": "2026-03-05T12:00:00Z"
}
```

History filters (#11) query this subcollection with `mode ==` and a
`tripDate` range, ordered by `tripDate` (see [Indexes](#composite-indexes)).

### `users/{uid}/quizAttempts/{attemptId}` — learning evidence (M4)

| Field | Type | Required | Invariant |
|---|---|---|---|
| `lessonId` | string | yes | 1–64 chars |
| `score` | int | yes | `0 ≤ score ≤ totalQuestions` |
| `totalQuestions` | int | yes | `1–50` |
| `answers` | list | yes | ≤ 50 entries; the recorded choices |
| `attemptedAt` | timestamp | yes | `== request.time` |
| `createdAt` | timestamp | yes | `== request.time` |

Attempts are append-only: `update` and `delete` are denied, so a score cannot
be revised after the fact. Repeated attempts are new documents.

### `users/{uid}/challengeProgress/{challengeId}` — challenge enrolment (M4)

| Field | Type | Required | Invariant |
|---|---|---|---|
| `challengeId` | string | yes | equals the document id |
| `status` | string | yes | `joined` or `completed` |
| `progress` | int | yes | `0 ≤ progress ≤ targetCount`, monotonic non-decreasing |
| `targetCount` | int | yes | `1–10000`, immutable after creation |
| `joinedAt` | timestamp | yes | `== request.time` at creation, immutable afterwards |
| `updatedAt` | timestamp | yes | `== request.time` on every write |

Enrolment starts at `progress == 0` and `status == 'joined'`. Leaving a
challenge is not supported through the client; a stale enrolment is retained
as programme evidence.

### `emissionFactors/{factorId}` — versioned reference data (M3)

| Field | Type | Required | Invariant |
|---|---|---|---|
| `mode` | string | yes | same vocabulary as `trips.mode` |
| `version` | string | yes | revision label, e.g. `v1` |
| `valueKgCo2ePerKm` | number | yes | `> 0` |
| `unit` | string | yes | `kg_co2e_per_km` |
| `boundary` | string | yes | `direct` or `lifecycle` |
| `source` | string | yes | citation of the published factor |
| `geography` | string | yes | ISO region or `MY` |
| `effectiveFrom` | timestamp | yes | first day the value applies |

Readable by any signed-in client; writable only by a trusted process. The
factor id doubles as the `trips.factorVersion` reference, so editing a value
requires a new id — history is never silently rewritten (see
[climate methodology](climate-methodology.md)).

### `mobilitySummaries/{summaryId}` — anonymized reporting (M5)

| Field | Type | Required | Invariant |
|---|---|---|---|
| `periodStart` | timestamp | yes | inclusive start of the reporting period |
| `periodEnd` | timestamp | yes | inclusive end of the reporting period |
| `mode` | string | yes | mode bucket, or the documented `all` bucket |
| `tripCount` | int | yes | `≥ 0` |
| `totalDistanceKm` | number | yes | `≥ 0` |
| `totalCo2eKg` | number | yes | `≥ 0` |
| `suppressed` | bool | yes | true when the group is below the reporting threshold |
| `generatedAt` | timestamp | yes | publication instant |

Readable by provisioned administrators only; never client-written. Documents
carry no uid, display name, route or free-text note, so an aggregate leak does
not identify a student. A suppressed period publishes counts as zero and
`suppressed: true` rather than a small-cell figure (FR-14).

The trusted publisher is [`security/publish-summaries.cjs`](../security/publish-summaries.cjs).
It emits one document per observed week and mode, keyed as
`{ISO-year}-W{ISO-week}-{mode}` (for example `2026-W11-bus`). Weeks are ISO
weeks in UTC: `periodStart` is Monday 00:00:00.000 and `periodEnd` is the
following Monday minus one millisecond, both inclusive. The reporting threshold
is **5 trips per week and mode**. Groups with 1–4 trips are published with
`suppressed: true` and zero count/distance/emissions; groups with 5 or more
trips carry totals; week/mode combinations with no trips are not published, and
summaries that no longer correspond to any trips are removed. `tripCount` and
`totalDistanceKm` include trips whose estimate is unavailable, while
`totalCo2eKg` sums only trips with `estimateStatus: estimated`. No `all` row is
emitted, so administrators can sum the visible mode rows without double
counting. The publisher reads only `tripDate`, `mode`, `distanceKm`,
`estimateStatus` and `co2eKg`, and writes no identifiers or free text.

Run it against the local emulator with
`FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 npm --prefix security run publish-summaries`.
Production publication requires `GOOGLE_CLOUD_PROJECT` and Admin credentials;
it does not run from a handset. The command is safe to rerun and replaces stale
generated summaries.

### `profiles/{uid}`, `listings/{listingId}` — unchanged

The account and marketplace rules from issue #9/#23 are kept as they are.
Journeys do not read `profiles` except to confirm that a signed-in caller is a
registered user.

## Access matrix

`get`/`list` applies to reads, `write` covers create, update and delete.

| Path | Anonymous | Student (owner) | Student (other) | Administrator |
|---|---|---|---|---|
| `profiles/{uid}` | deny | get own, update own display name / vendor request | deny | get any, list, approve vendor |
| `users/{uid}/trips/{tripId}` | deny | read, create, update, delete own | deny | **deny** |
| `users/{uid}/quizAttempts/{attemptId}` | deny | read, create own | deny | deny |
| `users/{uid}/challengeProgress/{challengeId}` | deny | read, create, advance own | deny | deny |
| `emissionFactors/{factorId}` | deny | read | read | read |
| `mobilitySummaries/{summaryId}` | deny | deny | deny | read |
| `listings/{listingId}` | deny | read; create when approved vendor | read | read |
| anything else | deny | deny | deny | deny |

Client privilege elevation is impossible by construction: `role` and
`vendorStatus` are only changed by the admin-approval branch in
`profiles/{uid}`, and `admin` is never a client-writable value. There is no
rule that grants an administrator a path into another student's journeys,
quizzes or challenge progress — reporting must go through
`mobilitySummaries`.

## Composite indexes

`firestore.indexes.json` declares the queries the UI needs. The emulator does
not require them, the live project does.

| Collection group | Fields | Used by |
|---|---|---|
| `trips` | `mode` ASC, `tripDate` ASC | history filtered by mode and period (#11) |
| `quizAttempts` | `lessonId` ASC, `attemptedAt` DESC | per-lesson attempt history (#14) |

## Verification

```bash
cd security
npm install
npm run verify      # firebase emulators:exec ... "npm test"
```

The suites run against the emulators only and never touch the live project:

- `security/tests/roles.test.cjs` — accounts, roles, marketplace (existing)
- `security/tests/auth-emulator.test.cjs` — Auth emulator smoke test (existing)
- `security/tests/journeys.test.cjs` — journey schema, cross-user denial,
  factor and summary boundaries, quiz and challenge ownership
- `security/tests/publish-summaries.test.cjs` — weekly aggregation, the
  five-trip suppression boundary, unavailable estimates, idempotent publication
  and stale-summary removal

Record the observed pass/fail output on pull request for #7. Emulator evidence
is separate from live-deployment evidence; do not present one as the other.

## Open points for the team

1. `users/{uid}` has no parent document; if a future feature needs a user
   root document, add it here first and extend the rules deliberately.
2. `walk`/`bicycle` factors may legitimately be `0`. Keep `estimateStatus:
   estimated` with `co2eKg: 0` for those, and reserve `unavailable` for a
   missing factor.
