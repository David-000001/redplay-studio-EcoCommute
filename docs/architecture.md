# UM EcoCommute architecture

Native Java/XML Android fragments run in `MainActivity`. Firebase Authentication identifies users. Cloud Firestore supports the profile infrastructure and, from issue #7, the personal mobility and learning collections. Use `localDebug` with emulators for feature work. The live Firebase project and Android application ID remain stable.

## Data contracts

The authoritative collection, field and permission contract is [data model and access contract](data-model.md). It is enforced by [`firestore.rules`](../firestore.rules) and the emulator suites in `security/tests/`. In summary:

- Personal journeys live in `users/{uid}/trips/{tripId}` with a client-supplied, retry-stable id. Only the owner reads and changes them; administrators have no path into personal trips.
- Versioned mode factors live in `emissionFactors/{factorId}` and carry value, units, transport boundary, source, geography and effective date. A missing factor produces an `unavailable` estimate with no number, never a zero.
- Quiz attempts and challenge progress are owner-scoped and append-only or monotonic, so recorded learning cannot be rewritten.
- Trusted aggregation publishes only eligible period/mode documents into `mobilitySummaries/{summaryId}`, readable by administrators only. Reports must never expose private trip documents through a broad collection rule.

## Deployment gates

- New mobility collections require tested rules before cloud deployment: run `cd security && npm run verify`.
- Composite indexes are declared in `firestore.indexes.json`; the emulator does not require them, the live project does.
- Existing profile fields from the earlier implementation may remain for compatibility; `profiles/{uid}` is unchanged by issue #7.
