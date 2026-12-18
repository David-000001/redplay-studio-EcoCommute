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
- Automated verification: nine check groups passed; temporary test data cleaned up. See `live-firebase-verification.md`. Android UI against live cloud and external reset-mail delivery were not tested.
- Human action observed: account sign-in approval and region selection. Independent human code review and other team contributions are not claimed.


## 7 November 2026 — Java/XML migration
Tool: Codex. User request: modify FoodLoop to Java/XML in Android Studio to match the supplied practical review. AI ported leader-owned Firebase account and role flows, XML screens/navigation, Gradle setup, tests/CI and handoff documentation. Existing deployed rules and cloud accounts were preserved. Official Android/Firebase setup and Maven versions were consulted. Test results belong to the migration PR/CI; no human code review, lecturer language mandate, stakeholder study or cloud Android UI run is fabricated. Each member must understand, verify and explain any reused code.


## 10 November 2026

ChatGPT assisted the leader with the topic change to UM EcoCommute, including Android presentation, scope, requirements and backlog. Team review and feature implementation remain pending.


10 November 2026: ChatGPT cross-checked repository files, the issue tracker and the revised charter. Changes corrected contributor instructions, clarified the scope of historical Firebase evidence, aligned Android journey/history resource names and removed unused Flutter launcher images. Team review remains pending.

## 10 December 2026 — issue 12 emissions calculation and mode comparison

- Member: Riptanto Athaillah Zacky Putra. Tool: Android Studio AI Assistant.
- Exact user request: "Estimate kg CO₂e from distance and a documented mode factor. Compare modes at the same distance. Label factor scope, version and unavailable estimates."
- AI-assisted output: `EmissionFactor.java`, `EmissionResult.java`, `EmissionFactors.java`, `EmissionsCalculator.java`, `ModeComparisonItem.java`, `EmissionsComparisonFragment.java`, layout templates (`fragment_emissions_comparison.xml`, `item_mode_comparison.xml`), journey form live calculation integration (`JourneyFormFragment.java`), route navigation (`MainActivity.java`), and comprehensive unit test suite (`EmissionsCalculatorTest.java`).
- Automated verification: `analyze_file` returned 0 static analysis errors across all newly added and modified classes; unit tests in `EmissionsCalculatorTest.java` verify exact distance x factor math, zero direct emissions for walk/bicycle, unavailable status for unregistered modes, same-distance mode comparisons (saves & % reduction vs car baseline), factor scope/version/source metadata labeling, and distance validation bounds.
- Privacy & research protection: Participant identities and research responses remain strictly private; factors cite published MY GHG / DEFRA / IPCC 2024 standards without referencing individual user data.

## 9 December 2026 — issue 7 journey schema and access rules

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite.
- Exact user request: "journey schema and Firestore rules 拉到我的仓库里" — fork the group repository to the member's account, then deliver the journey schema and access rules.
- AI-assisted output: `docs/data-model.md` contract, extended `firestore.rules` (personal trips, quiz attempts, challenge progress, versioned emission factors, anonymized summaries), `firestore.indexes.json`, and `security/tests/journeys.test.cjs` with 14 emulator tests.
- Automated verification: `cd security && npm run verify` reported 21 tests, 21 pass, 0 fail on the local emulators. Emulator evidence only; nothing was deployed and no cloud credentials were used.
- Human follow-up: review the contract against WIA2007 requirements, re-run the suite, and record corrections and actual individual time. Neither teammate review nor lecturer sign-off is claimed.

