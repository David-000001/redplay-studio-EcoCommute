# AI usage log (complete this throughout the project)

| Date | Tool/model | Prompt/query summary | Output used | Human changes/verification | Member |
|---|---|---|---|---|---|
| 2026-11-02 | ChatGPT | Brainstorm project setup, initial requirements and SDG 13.3 documentation | Initial documentation drafts | Pending group review, source verification and refinement | Project lead |
| 2026-11-02 | ChatGPT | Implement my group-leader Issue #9: Flutter Firebase email/password authentication, student/vendor/admin permission flow, security rules and test automation | Auth repository, UI, Firestore rules, Node emulator tests, Firebase setup guide and CI drafts | Automated Flutter and Firestore emulator tests on GitHub; review Firebase project integration and independently inspect each generated component before submission | Avijit (leader-owned workstream) |

Keep the accurate original prompts/queries where required by the WIA2007 instructions, and document testing and independent human modifications. Never submit generated work unreviewed.

## 4 November 2026 handoff work
- Tool: Codex. Exact user request: "so your job is  to complete all the task needed as a group leader Avijit chandra dey , so i can send the repo to others and let them finish their job ."
- User clarification: no Firebase project ID or teammate GitHub usernames available.
- AI-assisted output: debug emulator bootstrap, synthetic account seeder, Android auth integration coverage, CI improvements, architecture/handoff/delivery documentation.
- Verification: see the handoff PR and CI runs for actual automated results. Human review by Avijit and the relevant owners is still pending; no human testing or understanding is claimed on their behalf.
- Human follow-up: read/explain the generated changes, run the documented flow, record corrections and actual individual time.

## 6 November 2026 issue 24
- Tool: Codex with Firebase CLI, Admin SDK and client SDK. User request: "do this yourself: #24 ? Finish Live Firebase Setup"; user then authorized continuation, completed Google sign-in, and selected "Singapore (asia-southeast1), near UM".
- Work: inspected existing project/app configuration, created the default database, deployed existing repository rules, provisioned the owner administrator and ran live authentication/authorization tests with temporary users.
- Automated verification: nine check groups passed; temporary test data cleaned up. Android UI against live cloud and external reset-mail delivery were not tested.
- Human action observed: account sign-in approval and region selection. Independent human code review and other team contributions are not claimed.


## 7 November 2026 — Java/XML migration
Tool: Codex. User request: migrate the app to Java/XML in Android Studio to match the supplied practical review. AI ported leader-owned Firebase account and role flows, XML screens/navigation, Gradle setup, tests/CI and handoff documentation. Existing deployed rules and cloud accounts were preserved. Official Android/Firebase setup and Maven versions were consulted. Test results belong to the migration PR/CI; no human code review, lecturer language mandate, stakeholder study or cloud Android UI run is fabricated. Each member must understand, verify and explain any reused code.


## 10 November 2026

ChatGPT assisted the leader with the topic change to UM EcoCommute, including Android presentation, scope, requirements and backlog. Team review and feature implementation remain pending.


10 November 2026: ChatGPT cross-checked repository files, the issue tracker and the revised charter. Changes corrected contributor instructions, clarified the scope of historical Firebase evidence, aligned Android journey/history resource names and removed unused Flutter launcher images. Team review remains pending.

## 10 December 2026 — issue 13 personal commute trends

- Member: Riptanto Athaillah Zacky Putra. Tool: Android Studio AI Assistant.
- Exact user request: "Chart personal distance and estimated emissions by week or mode. Verify that edits and deletes update totals exactly once."
- AI-assisted output: `TrendItem.java`, `TrendsSummary.java`, `TripRecord.java`, `TrendCalculator.java`, `TrendsFragment.java`, layout templates (`fragment_trends.xml`, `item_trend_row.xml`), history & main activity integration (`MainActivity.java`, `HistoryFragment.java`, `fragment_journey_history.xml`), and unit tests (`TrendCalculatorTest.java`).
- Automated verification: `analyze_file` returned 0 errors across all classes; Gradle unit tests in `TrendCalculatorTest.java` passed 100%, verifying distance & emissions aggregation, weekly grouping, transport mode grouping, exact single updates on trip edits/deletes, and unavailable factor handling. Live interactive UI test on emulator verified real-time trends rendering.
- Privacy & research protection: Participant identities and raw research responses remain strictly private; statistics summarize personal user trips locally and securely via Firestore.


## 9 December 2026 — issue 7 journey schema and access rules

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite.
- Exact user request: "journey schema and Firestore rules 拉到我的仓库里" — fork the group repository to the member's account, then deliver the journey schema and access rules.
- AI-assisted output: `docs/data-model.md` contract, extended `firestore.rules` (personal trips, quiz attempts, challenge progress, versioned emission factors, anonymized summaries), `firestore.indexes.json`, and `security/tests/journeys.test.cjs` with 14 emulator tests.
- Automated verification: `cd security && npm run verify` reported 21 tests, 21 pass, 0 fail on the local emulators. Emulator evidence only; nothing was deployed and no cloud credentials were used.
- Human follow-up: review the contract against WIA2007 requirements, re-run the suite, and record corrections and actual individual time. Neither teammate review nor lecturer sign-off is claimed.

## 19 December 2026 — issue 14 climate lesson and quiz

- Member: Rasha Kultsum Mahdiyah. Tool: Claude (Anthropic).
- Request summary: how to structure one cited commuting lesson, ideas for five quiz questions with explanations, and formatting `docs/climate-lesson.md` to match the project's methodology notes (no emission factors yet, comparisons described as illustrative). Claude also helped with Git, Android Studio and local setup steps.
- AI-assisted output: lesson structure, question ideas, wording suggestions, final file layout, `ClimateFragment` skeleton and route in `MainActivity.java`.

## 23 December 2026 — issue 18 NFR-02 journey privacy

- Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite and an Android API 37 emulator.
- Exact user request: "18: test with two student accounts on the emulator to check that one can't see the other's journeys, and that a retried save doesn't duplicate. That's the privacy evidence (NFR-02) for the video. Target: 24 Dec做出来https://github.com/David-000001/redplay-studio-EcoCommute"
- AI-assisted output: fixed reopening a saved journey (journey card argument and form render state), added the `student2@foodloop.test` local fixture, added `Nfr02JourneyTest`, captured the two-student and retry flow, and documented the results in `docs/nfr02-emulator-verification.md`.
- Verification: device flow showed Student A 1 journey, Student B 0 journeys, then Student A still 1 after retry; 12/12 REST isolation checks passed; the rules suite passed 21 tests; Android unit tests passed; `Nfr02JourneyTest` passed on the local API 37 emulator after granting `ACCESS_LOCAL_NETWORK`. No production Firebase project or real accounts were used.
- Limitations: local emulator evidence only; concurrent edits and aggregate consistency remain open under issue #18; the video and raw REST bundle are kept locally because they contain local fixture emails.
- Human follow-up: review the journey form changes, replay the video flow on a clean emulator, confirm the NFR-02 wording and scope, record actual individual time, and obtain teammate review. No human review or sign-off is claimed here.

## 25 December 2026 — issue 16 mobility summary publication

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite.
- Exact user request: "For #16, could you write a small Admin SDK script (security/publish-summaries.cjs) that reads all trips and writes mobilitySummaries per mode and period, with groups under 5 trips marked suppressed? Han is building the admin screen that reads it. Target 26 Dec."
- AI-assisted output: `security/publish-summaries.cjs` (weekly ISO aggregation, five-trip suppression, zeroed suppressed totals, idempotent batch writes, stale-summary removal, selected-field reads), `security/tests/publish-summaries.test.cjs`, the `publish-summaries` npm script, and the publication contract in `docs/data-model.md`.
- Automated verification: `npm --prefix security run verify` reported 27 tests, 27 pass, 0 fail, including 6 publisher tests. A separate emulator CLI run published 2 summaries (1 suppressed) from 10 trips; a second run reported the same result with no duplicates. No live Firebase project was touched.
- Limitations: local emulator only. The script emits no administrator UI or CSV; those remain with Han's screen. Weekly groups with no trips are not published, unavailable trips do not add to `totalCo2eKg`, and no `all` row is emitted.
- Human follow-up: review the suppression threshold and week/id contract with Han, run the documented command against the intended environment, and record actual individual time. No teammate review or lecturer sign-off is claimed.

## 29 December 2026 — issue 19 NFR-01 performance

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite.
- Exact user request: "35 is merged and your test fix turned main green 🙏 Last thing: NFR-01 performance has never been measured. Could you write a small script that simulates 100 users each saving a trip and loading history against the emulator, and report the 95th-percentile time? Please send it by 30 Dec. It goes in the video (your NFR section) and the report这个做出来"
- AI-assisted output: new `security/nfr01-performance.cjs` local-only benchmark (synthetic accounts, 100 concurrent client saves through read+set transactions, 100 full-history reads, nearest-rank percentiles and JSON evidence), the `benchmark` npm script, `docs/nfr01-emulator-performance.md`, `docs/evidence/nfr01-performance-2026-12-29.{json,log,png}`, and the testing-plan entry.
- Automated verification: final run with defaults seeded 2,000 historical trips and 100 profiles, signed in 100 users, and completed 200 timed operations with 0 failures. Combined p95 was 434.476 ms (save 435.351 ms, history 162.890 ms) against the 3,000 ms target. The existing security test suite was 27/27 passing after the change; evidence JSON was generated from script commit `c220d4c`.
- Limitations: local loopback emulators with the Firebase client SDK, not Android UI rendering, mobile hardware, cold start, or production latency. Auth sign-in and seeding are excluded from timing; each user writes a separate journey. Synthetic local data only.
- Human follow-up: review the workload assumptions and script, rerun on a clean local emulator, confirm the NFR-01 wording and video/report numbers, record actual individual time, and obtain teammate review. No human review or lecturer sign-off is claimed.
