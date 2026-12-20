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

## 9 December 2026 — issue 7 journey schema and access rules

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent (deepseek-flash) with the Firebase Local Emulator Suite.
- Exact user request: "journey schema and Firestore rules 拉到我的仓库里" — fork the group repository to the member's account, then deliver the journey schema and access rules.
- AI-assisted output: `docs/data-model.md` contract, extended `firestore.rules` (personal trips, quiz attempts, challenge progress, versioned emission factors, anonymized summaries), `firestore.indexes.json`, and `security/tests/journeys.test.cjs` with 14 emulator tests.
- Automated verification: `cd security && npm run verify` reported 21 tests, 21 pass, 0 fail on the local emulators. Emulator evidence only; nothing was deployed and no cloud credentials were used.
- Human follow-up: review the contract against WIA2007 requirements, re-run the suite, and record corrections and actual individual time. Neither teammate review nor lecturer sign-off is claimed.

## 18 December 2026 — issue 4 stakeholder interview notes

- Member: ZHOU RUILIN. Tool: DeepSeek Harness agent.
- Exact user request: a teammate asked Zhou to cover #4 with three short UM commute interviews, written up as `docs/stakeholder-interviews.md` in a pull request. Zhou then supplied three rough Chinese notes and asked, in the previous turn, what the assignment meant.
- AI-assisted output: English notes in `docs/stakeholder-interviews.md`, a pointer in `docs/stakeholder-validation.md`, and this log entry. Wording was limited to answers Zhou stated: car, 20–30 minutes, traffic and parking, will not log trips, CO₂ would not reduce driving; campus shuttle, 20–30 minutes, CO₂ would lead them to the shuttle; walking, 40–50 minutes, annoyed by the long distance, and an unfinished remark that if they could see it they would not.
- Not invented: names, consent, channel, interview date, shuttle annoyance, shuttle or walking logging answers, distance estimation, comparison-screen reactions, or any design decision.
- Correction from ZHOU RUILIN on 18 December 2026, after the first draft: all three students are Year 2, and Student A takes Grab rather than driving a private car. The notes were updated to that wording. “Would not drive less” was restated as “would not take Grab less” only because the mode correction replaced driving. Years were not chosen by the tool.
- Further corrections stated by ZHOU RUILIN on 20 December 2026: the three conversations were in person that day; Student A’s mode is Grab, and parking remains the annoyance they named; Student B is annoyed by long waits and full shuttles they cannot board; Student C would not change how they commute. Consent was not stated. Whether Student B or Student C would log trips was not stated. Those gaps were left blank.
- Human follow-up: get an actual anonymous-use yes or no, and Student B and Student C’s logging answers, before this is treated as evidence for #4. No teammate review or lecturer sign-off is claimed. Pull request #31 was withdrawn at Zhou's request.
