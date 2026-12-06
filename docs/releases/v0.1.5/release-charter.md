# Release Charter — NudgeWhen v0.1.5

**Document status:** Active v0.1.5 release policy; Phases 0 through 7 complete in the documentary candidate; Phases 0 through 6 formally accepted; Phase 7 terminal acceptance pending. Phases 0–3 are `Complete` and formally accepted; Phase 4 is `Complete` / formally accepted by the maintainer on 2026-11-09 after implementation `7879830a6310a3f9ea7a80e4cd6f86aff6414372`, bounded physical-device proof, documentary closure `0861dfcdf031c39167afccc5130365b2472ff237`, native `LANDED / S10_LANDED`, and exact-head CI `42571032275` attempt 3 / `success`. Work Package A `a07797a7f00007bc9c3a0e355276f00d0942cbd9` remains `LANDED / S10_LANDED` with exact-head CI `42903894967` / success. At the Phase 5 closure checkpoint the committed model was `6 Complete / 2 Planned`; Work Package B `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f` was published and its exact-head manual `CI` run `43300566115` (`workflow_dispatch`) succeeded. Original push run `43095532761` last reported `startup_failure` with zero jobs. The original native transaction remains operationally frozen at `ACTIVE / S8_PUSHED`, administratively superseded for Phase 5 lifecycle acceptance only, not `S10_LANDED`. Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). The maintainer terminated `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001` on 2026-12-05; no reuse or reactivation is permitted. `EXP-0094` records the acceptance. Phase 5D terminal synchronization `84327fc8ddd256e2fad2b695c75c3f989f0d11a2` reached native `LANDED / S10_LANDED` with exact-head push CI `47515526893` / `validate` job `145660098911` / success, 245 Python tests / OK and clean validator 41/0/0, `release_gate=SATISFIED`. It was not a second successor recovery or a new phase acceptance. Phase 6 is `Complete` / formally accepted on 2026-12-05 at `9869be96a96a01d2378522b520b2dd9144b690a1` (native `LANDED / S10_LANDED`, exact-head `CI` push run `47529851220` attempt 1 / `validate` job `145704373077` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Phase 7B qualified that same HEAD locally on 2026-12-06 (245 Python tests / OK, clean offline 41/0/0, `release_gate=SATISFIED`, both exits zero). Phase 7 is `Complete` in this documentary closure candidate only (`8 Complete / 0 Planned`); its Build receipt, independent candidate audit, native landing, final exact-commit clean offline gate, exact-head hosted CI and terminal maintainer acceptance are not yet established. See `EXP-0096`. Phase 2 documentary closure `605f250c031c25e35b36f976707bb518025fe1b4` (native `LANDED / S10_LANDED`, exact-head push CI `42366706308` / success) and Phase 3 documentary closure `34bf3eba41630210e125222daddb7b7cf2cdd567` (native `LANDED / S10_LANDED`, exact-head push CI `42422355277` / success) were formally accepted on 2026-11-08 (original maintainer decision recovered; both local bindings reverified in Phase 6A-R1). All historical deviations remain preserved. Android identity, product scope, accepted architecture and validation semantics are unchanged. v0.1.4 remains latest stable; v0.1.5 is not merged, tagged, published or release-ready.

## Release identity

Version:

v0.1.5

Title:

NudgeWhen v0.1.5 — Set Reminder Time

Active branch:

release/v0.1.5

Previous release:

v0.1.4

Android current identity:

versionCode 6

versionName 0.1.5

Android target identity:

versionCode 6

versionName 0.1.5

Phase 0 did not modify `app/build.gradle.kts` and originally recorded `versionCode 5 / versionName 0.1.4` as its inherited Android identity. Under later separate Phase 5B authorization, the committed identity advanced to `versionCode 6 / versionName 0.1.5` and now matches the v0.1.5 target. The historical Phase 0 non-mutation boundary is unchanged.

## Single product promise

A user can set, change, or clear an optional local date-and-time on an existing reminder, see that value in the reminder UI, and retain it across application restart while preserving the reminder's identity, text, done state, and list position.

Reaching the selected time performs no automatic action.

## Goals

The positive goals of v0.1.5 are limited to:

- setting an optional local date-and-time on an existing reminder;
- changing an existing optional reminder-time on an existing reminder;
- clearing an existing optional reminder-time on an existing reminder;
- presenting the reminder-time value in the reminder UI when present;
- not displaying a reminder-time value when absent, while retaining an affordance to set one on the existing reminder;
- preserving stable reminder identity;
- preserving stable list position;
- preserving the existing reminder text;
- preserving the existing done state;
- retaining existing local persistence for reminder text and done state;
- retaining the new optional reminder-time across application restart;
- backward loading of existing v0.1.4 NWR2 reminder data;
- minimal Compose integration layered onto the existing `ReminderScreen`;
- bounded deterministic domain / JVM / persistence proof;
- bounded Android / device integration proof.

The reminder-time state belongs to the existing `reminders` capability. Persistent reminder-time state belongs to the existing `persistence` capability.

## Explicit non-goals

The release does NOT add:

- a new machine capability or `product_scope.allowed_capabilities` widening;
- a new Reminder model field beyond an optional reminder-time that belongs to the existing `persistence` capability;
- notifications;
- alarms;
- background wake-up;
- automatic scheduling or firing of reminders when their time is reached;
- recurrence;
- location, geofencing, or contextual / device-state triggers;
- voice or speech;
- networking or sync;
- analytics or telemetry;
- product background execution;
- a new Android Activity, Service, Receiver, or Provider;
- a new Android permission;
- Room or DataStore replacement;
- ViewModel, Flow, coroutines, DI, or navigation architecture solely for reminder time;
- a general Android compatibility claim;
- a production-readiness claim;
- unrelated dependency modernization;
- changes to nudge-land as product functionality;
- Hermes or MCP integration;
- encoding reminder time inside reminder text;
- encoding reminder time inside reminder id;
- encoding reminder time inside reminder done state;
- timezone conversion or automatic DST handling;
- calendar or event-sync functionality.

Reaching the selected reminder time performs no automatic action. The application does not wake the device, post a notification, ring, vibrate, schedule an alarm, or perform any background work because a reminder's time has arrived.

## Product-scope authorization

The machine-recognized product scope remains exactly:

["reminders", "persistence"]

No other machine capability is authorized. The reminder-time behavior is part of the existing `reminders` capability. Persistent reminder-time state is part of the existing `persistence` capability.

## Persistence decision boundary

The historical predecessor release `v0.1.4` persistence format is NWR2. Its reminder record stores:

`id + encoded text + done state`

NWR2 has no reminder-time field. The v0.1.5 persistence-format decision is NOT selected by Phase 0.

Phase 0 records the persistence-format decision as:

**`PHASE_1_REQUIRED`**

Phase 1 owns the evaluation and freezing of the v0.1.5 persistence representation. Phase 1 must evaluate and freeze the representation without Phase 0 having pre-selected it.

The historical v0.1.4 persistence decision boundary (NWR2 writes, NWR1 backward loading, lazy same-file migration) was selected by v0.1.4 Phase 1 and implemented by v0.1.4 Phase 3. v0.1.5 may extend, retain, or replace that representation only through the v0.1.5 Phase 1 architecture contract.

### Accepted Phase 1 persistence decision

The `PHASE_1_REQUIRED` value above is the historical Phase 0 decision value and is preserved as historical evidence: it recorded that Phase 0 did not pre-select a representation. Phase 1 has since evaluated and frozen the v0.1.5 representation, and the maintainer formally accepted that Phase 1 decision on 2026-11-04.

The accepted v0.1.5 persistence-format decision is:

**`NWR3`**

`NWR3` is the accepted v0.1.5 format. It carries NWR1/NWR2 backward loading and lazy same-file migration. It is the maintainer-accepted outcome of the Phase 1 evaluation, it is normative for Phase 2, Phase 3, and Phase 4 implementation, and it supersedes the historical Phase 0 placeholder value for the active lifecycle. The accepted architecture contract is `docs/releases/v0.1.5/reminder-time-architecture.md`.

The machine-readable release contract `scripts/release_contract.json` contains **no** persistence-format decision field. It records the phase statuses and carries no persistence-format key at all.

The persistence decision must:

- preserve the existing v0.1.4 NWR2 reminder data on load;
- preserve reminder id, text, done state, and list position across reminder-time changes;
- preserve deterministic whole-list semantics;
- not encode reminder time inside reminder text;
- not encode reminder time inside reminder id;
- not encode reminder time inside reminder done state.

## Phase model

The accepted eight-phase model for v0.1.5 is:

- Phase 0 — Release Definition & Bootstrap
- Phase 1 — Reminder Time Architecture Contract
- Phase 2 — Reminder Time Domain Implementation & JVM Proof
- Phase 3 — Persistence Compatibility / Migration Proof
- Phase 4 — Minimal Compose Integration
- Phase 5 — Integration & Device Validation
- Phase 6 — Integrated Audit & Reconciliation
- Phase 7 — Full Pre-Release Gate

Phase 0 — Release Definition & Bootstrap — is `Complete` / formally accepted on 2026-10-18. Phase 1 — Reminder Time Architecture Contract — is `Complete` / formally accepted on 2026-11-04. Phase 2 — Reminder Time Domain Implementation & JVM Proof — is `Complete` / formally accepted on 2026-11-08. Phase 3 — Persistence Compatibility / Migration Proof — is `Complete` / formally accepted on 2026-11-08. Phase 4 — Minimal Compose Integration — is `Complete` / formally accepted on 2026-11-09 following implementation and bounded one-device proof, separate landed documentary closure `0861dfcdf031c39167afccc5130365b2472ff237`, native `S10_LANDED`, and exact-head CI `42571032275` attempt 3 / success. Phase 5 — Integration & Device Validation — has committed `Complete` status; its separately authorized identity and bounded device technical work was completed. Work Package B was pushed and manually CI-validated; formal Phase 5 acceptance followed the successfully landed Work Package C successor on 2026-12-05. Phase 6 — Integrated Audit & Reconciliation — is `Complete` / formally accepted 2026-12-05. Phase 7 — Full Pre-Release Gate — is `Complete` in this documentary closure candidate only; final qualification, landing and terminal acceptance pending. Candidate phase model: `8 Complete / 0 Planned`; Phase 0 formal acceptance is supported by exact-head CI run `39114566018` for `2775cf64069a84adebde36366cddbee5459e67c5`; Phase 1 formal acceptance is supported by exact-head CI run `41907797725` for `8f811b61328ff24fb6b8db1589316a81b30450bb`.

Phase 0 is bounded to release-definition, governance, document-bootstrap synchronization, and the initial dirty-candidate repository-consistency validation. Phase 0 does not implement any reminder-time functionality, does not change `app/build.gradle.kts`, does not select a concrete persistence representation, does not modify any product Kotlin, does not modify persistence production code, does not modify Compose, and does not perform Android identity alignment.

Phase 1 — Reminder Time Architecture Contract — owns the architecture contract and freezes the v0.1.5 persistence representation. Phase 1 is architecture-only and produces no product code, no production tests, and no Compose changes. Phase 1 forbids encoding reminder time inside reminder text, inside reminder id, or inside reminder done state. Phase 1 must not implement reminder time; Phase 2 owns the implementation and JVM proof.

Phase 2 owns the domain implementation and JVM proof after Phase 1 freezes the architecture. Phase 3 owns persistence compatibility / migration implementation and proof after Phase 1 freezes the representation. Phase 4 owns minimal Compose integration. Phase 5 owns integrated and bounded physical-device proof, including the later Android artifact identity alignment under separate explicit maintainer authorization. Phase 6 owns integrated audit plus reconciliation. Phase 7 owns the full final pre-release gate.

## Phase 0 formal acceptance evidence

The maintainer formally accepted Phase 0 on 2026-10-18 after the exact ten-path closure commit `2775cf64069a84adebde36366cddbee5459e67c5` was published and GitHub Actions `CI` push run `39114566018` / required `validate` job `117637601837` completed successfully. Local and hosted regression: 245 Python tests / OK; clean validator 41/0/0; `release_gate=SATISFIED`. Historical OpenCode deviations remain documented without retrospective compliance waivers. The acceptance does not authorize Phase 1, any new capability, an Android identity change, or a v0.1.5 release.

This section records the lifecycle state as of the 2026-10-18 Phase 0 acceptance and is preserved as historical evidence. Phase 1 — Reminder Time Architecture Contract — was subsequently completed and formally accepted on 2026-11-04, as recorded in the Phase 1 formal acceptance evidence section below. The Phase 0 acceptance authorized neither Phase 1 nor any later phase.

## Phase 1 formal acceptance evidence

The maintainer formally accepted Phase 1 — Reminder Time Architecture Contract — on 2026-11-04 after the accepted architecture commit `8f811b61328ff24fb6b8db1589316a81b30450bb` (parent `3605975ee5bd00c7c7837556dee8d2c0d2ca4fe2`; subject `docs: define v0.1.5 reminder-time architecture`) was published through the native nudge-land transaction `nudgewhen-v0.1.5-phase1-architecture-first-native-land-001`, whose terminal authorization state was `LANDED` and terminal verified state was `S10_LANDED`, and GitHub Actions `CI` push run `41907797725` / job `126847010004` concluded `success` for that exact head. Published validation at that head: Python regression 245 tests / OK; clean validation 41 passed, 0 failed, 0 skipped; `release_gate=SATISFIED`.

The accepted architecture contract is `docs/releases/v0.1.5/reminder-time-architecture.md`. The accepted v0.1.5 persistence representation is `NWR3` with NWR1/NWR2 backward loading and lazy same-file migration. The accepted architecture and its frozen decisions are normative for Phase 2, Phase 3, and Phase 4 implementation.

Phase 1 was architecture-only. It produced no product code, no production tests, and no Compose change. Phase 1 acceptance authorizes no product implementation: Phase 2 — Reminder Time Domain Implementation & JVM Proof — remains `Planned` / `NOT_STARTED` and requires a separate explicit maintainer authorization. That Phase-2 `Planned` / `NOT_STARTED` statement describes the 2026-11-04 Phase 1 acceptance and is retained as historical evidence; Phase 2 implementation subsequently landed at `9c10098b3cba5dc8109cc3e4b25a7b434424167b`, and its separate documentary closure subsequently landed and was formally accepted on 2026-11-08. The separate Phase 1 governance closure `d4c42f79b5a997df628b1da2b8879eccfff064c9` was published with exact-head push CI `42288813870` / `validate` job `128136566257` / success (245/OK, clean 41/0/0, gate satisfied); it reconciled acceptance wording without changing the technical architecture decisions.

The native nudge-land receipts and the hosted CI run, job, conclusion, test counts, and release-gate value are maintainer-supplied external evidence that was reviewed outside this repository. They are not new network observations by any OpenCode agent.

## Phase 2 implementation landing and formally accepted documentary closure

The Phase 2 domain implementation at commit `9c10098b3cba5dc8109cc3e4b25a7b434424167b` (parent `d4c42f79b5a997df628b1da2b8879eccfff064c9`; subject `feat: implement v0.1.5 reminder-time domain`) was independently accepted. Native authorization `nudgewhen-v0.1.5-phase2-domain-native-land-001` completed `LANDED / S10_LANDED`. GitHub Actions `CI` push run [`42355553118`](https://github.com/franchoy/nudgewhen/actions/runs/42355553118) / required `validate` job `128352751312` concluded `success` at the exact implementation head on `release/v0.1.5`. Repository boundary for the **implementation**: `LANDED_AND_EXACT_HEAD_CI_ACCEPTED`.

Implementation proof retained: 141 JVM tests passed; Python five-module regression 245 tests / `OK`; local partial validation 22/0/0 with Android skipped, explicitly `release_gate=NOT_SATISFIED`. The hosted validation job concluded successfully. The frozen optional reminder-time domain API and tests were implemented without production persistence changes, Compose changes, Android identity alignment, new Gradle/test dependencies, validator changes, CI changes, or scope widening.

The implementation chronology and original OpenCode deviations remain recorded in the unmodified `EXP-0080` and `EXP-0081`. The separate `EXP-0082` records lifecycle closure preparation and the independent review of a noncompliant read-only planning attempt. At the original Phase 2 closure-candidate preparation point, the phase model was projected as `3 Complete / 5 Planned` **as an uncommitted closure-synchronization candidate**. That synchronization subsequently landed at `605f250c031c25e35b36f976707bb518025fe1b4` with exact-head CI `42366706308` / success; native `LANDED / S10_LANDED` and formal maintainer acceptance on 2026-11-08 were independently reconciled in Phase 6A-R1. No historical transaction is reopened.

The current Phase 1 architecture remains frozen; the accepted persistence representation remains `NWR3` with NWR1/NWR2 backward loading and lazy same-file migration. Product scope remains `["reminders", "persistence"]`.

At the original Phase 2 closure-candidate preparation point, Phase 3 — Persistence Compatibility / Migration Proof remained `Planned` / `NOT_STARTED` / `NOT_AUTHORIZED`; that earlier closure candidate did not authorize Phase 3 or release v0.1.5. Phase 3 implementation subsequently landed at `9a732495eb099b37bd835ab65c2c507bf2778694` and was followed by its separate documentary closure and formal acceptance. Native landing and hosted CI evidence cited here were independently reviewed outside OpenCode and are not represented as network calls performed by an OpenCode Build.

## Bootstrap exception

`V0_1_5_PHASE_0_BOOTSTRAP_EXCEPTION` is `TERMINATED` by formal maintainer acceptance on 2026-10-18 following successful publication and exact-head CI of Phase 0 closure commit `2775cf64069a84adebde36366cddbee5459e67c5` (run `39114566018`). The exception historically bridged only the inherited v0.1.4 release-context predicate during v0.1.5 bootstrap; it did not grant independent authority for product implementation, staging, commit, push, network, pull request, tag, release, dependencies, toolchain, configuration changes, or Android identity alignment. The v0.1.5 governance/contract synchronization is accepted and mutually consistent. The exception cannot be reused or reactivated. As of that 2026-10-18 termination, Phase 1 remained `NOT_STARTED` until separately authorized; that statement describes the state on 2026-10-18 and is preserved as historical evidence, not as a current lifecycle assertion. Phase 1 was subsequently completed and formally accepted on 2026-11-04, as recorded in the Phase 1 formal acceptance evidence section above.

The historical `POST_V0_1_4_MAIN_MAINTENANCE_BOOTSTRAP_EXCEPTION` remains `TERMINATED`; it is not reactivated, renamed, or reused by this v0.1.5 exception.

## Maintenance window

The historical v0.1.4 release-bearing merge into `main`, the annotated `v0.1.4` tag, and the GitHub Release for v0.1.4 are complete. v0.1.4 is `RELEASED_AND_CLOSED`. v0.1.4 is the latest stable published release. The post-v0.1.4 / pre-v0.1.5 maintenance window is formally closed. The v0.1.5 release train is now active on the single branch `release/v0.1.5`.

## Phase 3 implementation landing and formally accepted documentary closure

The v0.1.5 Phase 3 persistence implementation and test evidence landed at `9a732495eb099b37bd835ab65c2c507bf2778694` (parent `605f250c031c25e35b36f976707bb518025fe1b4`; subject `feat: implement v0.1.5 reminder-time persistence`). The native transaction `nudgewhen-v0.1.5-phase3-persistence-native-land-001` ended `LANDED / S10_LANDED`; exact-head `CI` run [42409878438](https://github.com/franchoy/nudgewhen/actions/runs/42409878438) / required `validate` job `128515492116` completed successfully for a `push` to `release/v0.1.5`. Hosted regression: 245 Python tests / `OK`; hosted full clean validator 41 passed, zero failed, zero skipped; `release_gate=SATISFIED`. Maintainer JUnit XML: focused persistence 100/100 and full JVM 180/180, zero failures/errors/skips. `EXP-0083` preserves original unsuccessful OpenCode attempts and independent corrections without erasure; `EXP-0084` is the new lifecycle-closure preparation evidence.

The Phase 3 `Complete` designation was initially a documentary candidate before separate publication, exact-head CI and formal acceptance. Phase 3 documentary closure `34bf3eba41630210e125222daddb7b7cf2cdd567` (native `LANDED / S10_LANDED`, exact-head push CI `42422355277` / success) was subsequently published and formally accepted on 2026-11-08. No Phase 4 implementation, Android identity alignment, permission, scheduling, notification, networking, release, merge, tag or general compatibility guarantee is claimed.

## Phase 4 implementation landing and formally accepted lifecycle closure

The six-file minimal Compose reminder-time implementation landed at `7879830a6310a3f9ea7a80e4cd6f86aff6414372` (parent `b250b519f4fb88190e518834aacce5652101ba03`; subject `feat: integrate v0.1.5 reminder-time Compose UI`). The single-use native transaction `nudgewhen-v0.1.5-phase4-compose-implementation-native-land-002` finished `LANDED / S10_LANDED`. Exact-head GitHub Actions push [`CI` run `42503663732`](https://github.com/franchoy/nudgewhen/actions/runs/42503663732) / `validate` job `128801561569` concluded `success`. Original OpenCode source/evidence failures, subsequent corrections and native landing infrastructure recovery remain separate historical records in `EXP-0085`–`EXP-0087` and `EXP-0088` (the new Phase 4 closure candidate).

The maintainer completed a fresh offline debug-APK rebuild and JVM test task, a private backup of existing NWR2 reminders, signing comparison and data-preserving APK installation on one connected Android phone. Byte-level evidence confirms no load-time migration; one disposable reminder triggered NWR3 migration while preserving all originals; Set/Change/Clear changed only the new reminder time; Cancel/Edit and recreation periods caused no persisted changes; confirmed time survived process restart. Nine UI observations, including draft discard after Activity recreation, were separately and explicitly confirmed by the maintainer. Installation preceded a requested explicit review checkpoint; that deviation remains recorded. Neither physical-device scope nor this evidence implies general compatibility or Phase 5 completion.

**Closure boundary:** Phase 4 is `Complete` / formally accepted on 2026-11-09. The documentary closure landed at `0861dfcdf031c39167afccc5130365b2472ff237` via native `LANDED / S10_LANDED`; exact-head CI run `42571032275` attempt 3 succeeded. Earlier candidate-stage reports and procedural deviations remain historical evidence. At the Phase 4 closure point, Phase 5 integration and identity alignment (`6 / 0.1.5`) were `Planned` / `NOT_AUTHORIZED`; the current identity then was `5 / 0.1.4`. Subsequent separately authorized Phase 5B implementation and device proof did not alter that historical Phase 4 boundary. Frozen NWR3, product scope `["reminders", "persistence"]`, no-notification/no-alarm/no-background limitations, and v0.1.4 latest-stable status remain unchanged.

## Phase 5 technical integration evidence — formally accepted lifecycle closure

Phase 5B Android identity alignment landed at `964399500ead73357ad5be56fe48beea60ed8d24` (parent `e4bfdcd272d1801ed374c572ddf2ebbef23f792f`) via native `LANDED / S10_LANDED`. The independently inspected GitHub Actions CI run `42655303813`, required `validate` job `129292108839`, concluded `success` for that exact HEAD; 245 Python regression tests and clean validator 41 passed / 0 failed / 0 skipped reported `release_gate=SATISFIED`. A later maintainer local strict clean offline validator independently reported 41/0/0 and satisfied gate, but its pasted output did not separately identify HEAD.

Bounded v0.1.5 runtime acceptance is limited to one Android 13 phone: installed `6 / 0.1.5`, matching signing certificates, private integrity-verified existing NWR3 backup, data-preserving APK replacement, original reminder data byte-identical through installation/startup, and maintainer-observed Set/Change/Clear, cancel, picker Back, text-edit cancellation, and rotation draft discard with exact NWR3 checks. Final NWR3 contains all original records unchanged plus one retained disposable reminder whose optional time is absent. Restart was maintainer-confirmed and later persistence checks corroborated the saved time; the composite process-ID terminal output was not supplied. The backup was not restore-tested; final-version NWR2 lazy migration was not separately re-exercised on device, and general Android compatibility or production readiness is not claimed.

The original APK-retrieval, USB and signing failures, repeated single-use USB inventory, and installation before explicit authorization are preserved as deviations or unsuccessful attempts in `EXP-0091`; a later successful recovery does not erase them. Work Package A evidence reconciliation `a07797a7f00007bc9c3a0e355276f00d0942cbd9` is already landed with exact-head hosted CI `42903894967` / success. Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Work Package B was pushed and manually CI-validated, but its original push CI failed to start; the original transaction remains frozen and administratively superseded only for lifecycle acceptance. At the Phase 5 acceptance checkpoint Phases 6 and 7 were `Planned`; the product scope remains `["reminders", "persistence"]` and no notification, scheduling or background action is introduced.

## Historical Phase 5 Work Package B — pushed; original native terminal completion blocked

The technical acceptance and authorization deviations are preserved in `EXP-0091`. Its nine-file Work Package A landed at `a07797a7f00007bc9c3a0e355276f00d0942cbd9` via native `nudgewhen-v0.1.5-phase5a-evidence-native-land-001` (`LANDED / S10_LANDED`). Exact-head GitHub Actions run `42903894967` / required `validate` job `130136742981` succeeded with 245 Python regressions, 41/0/0 clean validation, and `release_gate=SATISFIED`. The separate historical `EXP-0092` candidate records the proposed exact `Planned` to `Complete` Phase 5 transition, while Phases 6 and 7 remain `Planned`. At the Phase 5 closure checkpoint the committed model was `6 Complete / 2 Planned`; Work Package B `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f` was published and its exact-head manual `CI` run `43300566115` (`workflow_dispatch`) succeeded. Original push run `43095532761` last reported `startup_failure` with zero jobs. The original native transaction remains operationally frozen at `ACTIVE / S8_PUSHED`, administratively superseded for Phase 5 lifecycle acceptance only, not `S10_LANDED`. Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). The maintainer terminated `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001` on 2026-12-05; no reuse or reactivation is permitted. `EXP-0094` records the acceptance. Phase 5D terminal synchronization `84327fc8ddd256e2fad2b695c75c3f989f0d11a2` reached native `LANDED / S10_LANDED` with exact-head push CI `47515526893` / `validate` job `145660098911` / success, 245 Python tests / OK and clean validator 41/0/0, `release_gate=SATISFIED`. It was not a second successor recovery or a new phase acceptance. Phase 6 is `Complete` / formally accepted on 2026-12-05 at `9869be96a96a01d2378522b520b2dd9144b690a1` (native `LANDED / S10_LANDED`, exact-head `CI` push run `47529851220` attempt 1 / `validate` job `145704373077` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Phase 7B qualified that same HEAD locally on 2026-12-06 (245 Python tests / OK, clean offline 41/0/0, `release_gate=SATISFIED`, both exits zero). Phase 7 is `Complete` in this documentary closure candidate only (`8 Complete / 0 Planned`); its Build receipt, independent candidate audit, native landing, final exact-commit clean offline gate, exact-head hosted CI and terminal maintainer acceptance are not yet established. See `EXP-0096`. Phase 2 documentary closure `605f250c031c25e35b36f976707bb518025fe1b4` (native `LANDED / S10_LANDED`, exact-head push CI `42366706308` / success) and Phase 3 documentary closure `34bf3eba41630210e125222daddb7b7cf2cdd567` (native `LANDED / S10_LANDED`, exact-head push CI `42422355277` / success) were formally accepted on 2026-11-08 (original maintainer decision recovered; both local bindings reverified in Phase 6A-R1). Original device authorization deviations and scope limitations remain preserved. No release PR, merge, tag, or publication follows automatically.

## Phase 5 successor-closure exception — infrastructure recovery (TERMINATED)

**Current status: TERMINATED.** Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). The maintainer terminated `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001` on 2026-12-05; no reuse or reactivation is permitted. `EXP-0094` records the acceptance. Phase 5D terminal synchronization `84327fc8ddd256e2fad2b695c75c3f989f0d11a2` reached native `LANDED / S10_LANDED` with exact-head push CI `47515526893` / `validate` job `145660098911` / success, 245 Python tests / OK and clean validator 41/0/0, `release_gate=SATISFIED`. It was not a second successor recovery or a new phase acceptance. The original ledger remains frozen at `ACTIVE / S8_PUSHED` and administratively superseded only for lifecycle acceptance; the successor ledger remains `LANDED / S10_LANDED`. Both must remain unchanged and neither authorization may be invoked again. The following original adoption and operational clauses are retained verbatim as historical scope, not active permission. The terminal acceptance synchronization landed before separately authorized Phase 6 work.

**Identifier:** `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001`. **Adoption:** explicitly approved by the maintainer on 2026-12-05 for this bounded recovery Build; the tracked clause is a candidate until its own publication and validation. It does not grant independent execution authority.

This single-use lifecycle exception permits one independently validated successor documentary recovery commit, a direct child of `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f` on `release/v0.1.5`, to serve as the terminal Phase 5 closure checkpoint. The original Work Package B commit is published and passed exact-head manual CI `43300566115` (`workflow_dispatch`, required `validate` job `131470359326`, Python 245/OK, clean 41/0/0, `release_gate=SATISFIED`). Original push run `43095532761` last reported `completed / startup_failure` with zero jobs; GitHub Support case `5070203` was opened by the maintainer. The infrastructure cause is not independently established beyond the observed startup failure. The manual run is technical validation evidence, not push-event success.

The original native authorization `nudgewhen-v0.1.5-phase5b-lifecycle-closure-native-land-001` (digest `b827d9d326babae0cd7b2c37551c2d44ae16156a3c8468cee3127410bcd7c60c`) retains its last verified `ACTIVE / S8_PUSHED` and landing SHA `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f`. Its ledger, authorization binding, event contract and receipts must remain unchanged. It is operationally frozen and must not be invoked, consumed, rebound, replaced, deleted, or represented as `LANDED / S10_LANDED`. Before the successor Build and after each consequential operation, verify the original ledger's exact binding, state, absence of mutation intent and byte fingerprint using the authorized read-only check. The freeze is documentary; it does not mechanically revoke the old CLI authorization. Do not rely on it as a software-level lock.

The successor is limited to the exact nine-path Work Package C scope recorded in `EXP-0093`. It requires local candidate validation, independent exact-byte audit, a separate new single-use native Stage/Commit/Push/VerifyCI authorization, successful `CI` on the exact new SHA and branch with `event=push`, required `validate` job success, 245 Python regressions / OK, full hosted clean validator 41/0/0 and `release_gate=SATISFIED`, and the successor's actual `LANDED / S10_LANDED` receipt. Before VerifyCI, require the unfiltered GitHub runs response for the successor SHA to contain exactly one run (`total_count=1` and one returned record), matching workflow, SHA, branch, push event and completed success. Do not manually dispatch CI for the successor. This temporary external safeguard addresses the known native run-selection limitation, not an already implemented native filter; a race remains possible. Stop on any unexpected result or ambiguity without retry, fallback or another automatic successor.

Only after all successor gates are established may the maintainer explicitly accept Phase 5 under this exception. At that point the original transaction is administratively superseded for Phase 5 lifecycle acceptance only; this does not change its ledger or complete the original transaction. The exception terminates upon that explicit acceptance; record termination, successor SHA, hosted CI and native receipt in a separately authorized documentary synchronization before subsequent lifecycle work. If the recovery fails, suspend the exception and stop; no further recovery operation is implicit. This is not a reusable rule or a new native state. Do not reactivate an earlier exception or authorize a second successor through this clause.

The phase model stays `6 Complete / 2 Planned`; Phase 6 and Phase 7 remain `Planned` / not authorized. The exception changes only the identity of the eventual terminal closure checkpoint. It grants no independent authority for editing files, staging, commit, push, network access, GitHub Actions mutation, device operations, dependencies, configuration, branch actions, merge, tag, release publication or Phase 6 implementation. It does not waive validation, the push-event requirement, evidence/privacy rules, exact-path scope, hard stops, or any Category D prohibition. Historical failures, procedural deviations and Phase 2/3 qualifications remain unchanged.

## Phase 6 integrated audit and formal closure

The maintainer accepted Phase 6A on 2026-12-05 after independent source/evidence review and successful local R1 verification. The original helper hard stop was an order-only false rejection of two historical ledgers; exact scope, file hashes, original-order authorization digests and preserved bytes passed in R1. See `EXP-0095`. No material new product-code defect was identified in the audited scope; no new runtime qualification or release-readiness claim is made. The native CI multi-run selection limitation remains mitigated, not fixed; separate maintenance was approved, and any verification failure remains a hard stop. Phase 6 is `Complete` / formally accepted on 2026-12-05 at `9869be96a96a01d2378522b520b2dd9144b690a1` (native `LANDED / S10_LANDED`, exact-head `CI` push run `47529851220` attempt 1 / `validate` job `145704373077` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Phase 7B qualified that same HEAD locally on 2026-12-06 (245 Python tests / OK, clean offline 41/0/0, `release_gate=SATISFIED`, both exits zero). Phase 7 is `Complete` in this documentary closure candidate only (`8 Complete / 0 Planned`); its Build receipt, independent candidate audit, native landing, final exact-commit clean offline gate, exact-head hosted CI and terminal maintainer acceptance are not yet established. See `EXP-0096`. The Phase 6 documentary Build changed only its ten specified paths. The actual Phase 7B clean offline baseline gate passed. The Phase 7 candidate changes only its separately approved ten paths; frozen technical decisions, earlier evidence, product scope, Android identity and validation semantics remain unchanged. Final exact-commit validation, native publication, formal Phase 7 acceptance and release actions remain separate gates.

## v0.1.5 release state

v0.1.5 is **not** merged, **not** tagged, **not** published, and is not release-ready. Phase 0 — Release Definition & Bootstrap — is `Complete` / formally accepted on 2026-10-18. Phase 1 — Reminder Time Architecture Contract — is `Complete` / formally accepted on 2026-11-04, with the accepted architecture contract frozen at `docs/releases/v0.1.5/reminder-time-architecture.md` and the accepted persistence representation `NWR3` with NWR1/NWR2 backward loading and lazy same-file migration. Phase 2 — Reminder Time Domain Implementation & JVM Proof — is `Complete` / formally accepted on 2026-11-08 after its separate documentary landing, supported by accepted native implementation landing `9c10098b3cba5dc8109cc3e4b25a7b434424167b` and exact-head CI run `42355553118`. Phase 3 — Persistence Compatibility / Migration Proof — is `Complete` / formally accepted on 2026-11-08 after its separate documentary landing; its implementation landed at `9a732495eb099b37bd835ab65c2c507bf2778694` with native `LANDED / S10_LANDED` and exact-head CI `42409878438` / `success`; the separate lifecycle closure is now independently reconciled. Phase 4 is `Complete` / formally accepted on 2026-11-09: implementation and bounded one-device proof accepted, documentary closure `0861dfcdf031c39167afccc5130365b2472ff237` native `LANDED / S10_LANDED`, and exact-head CI `42571032275` attempt 3 / success established. Phase 5 is `Complete` / formally accepted on 2026-12-05: the identity and one-device technical validation were separately authorized and completed, and Work Package A reconciliation `a07797a7f00007bc9c3a0e355276f00d0942cbd9` landed with CI `42903894967` success. At the Phase 5 closure checkpoint the committed model was `6 Complete / 2 Planned`; Work Package B `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f` was published and its exact-head manual `CI` run `43300566115` (`workflow_dispatch`) succeeded. Original push run `43095532761` last reported `startup_failure` with zero jobs. The original native transaction remains operationally frozen at `ACTIVE / S8_PUSHED`, administratively superseded for Phase 5 lifecycle acceptance only, not `S10_LANDED`. Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). The maintainer terminated `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001` on 2026-12-05; no reuse or reactivation is permitted. `EXP-0094` records the acceptance. Phase 5D terminal synchronization `84327fc8ddd256e2fad2b695c75c3f989f0d11a2` reached native `LANDED / S10_LANDED` with exact-head push CI `47515526893` / `validate` job `145660098911` / success, 245 Python tests / OK and clean validator 41/0/0, `release_gate=SATISFIED`. It was not a second successor recovery or a new phase acceptance. Phase 6 is `Complete` / formally accepted on 2026-12-05 at `9869be96a96a01d2378522b520b2dd9144b690a1` (native `LANDED / S10_LANDED`, exact-head `CI` push run `47529851220` attempt 1 / `validate` job `145704373077` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Phase 7B qualified that same HEAD locally on 2026-12-06 (245 Python tests / OK, clean offline 41/0/0, `release_gate=SATISFIED`, both exits zero). Phase 7 is `Complete` in this documentary closure candidate only (`8 Complete / 0 Planned`); its Build receipt, independent candidate audit, native landing, final exact-commit clean offline gate, exact-head hosted CI and terminal maintainer acceptance are not yet established. See `EXP-0096`. No v0.1.5 release action is authorized by this charter.

Product scope remains exactly `["reminders", "persistence"]`. The active persistence-format decision is `NWR3` with NWR1/NWR2 backward loading and lazy same-file migration; the historical Phase 0 placeholder value `PHASE_1_REQUIRED` is preserved above as historical Phase 0 evidence and is not the active decision. The Phase 0 Android identity non-mutation rule remains preserved as historical Phase 0 evidence. Phase 5B subsequently aligned `app/build.gradle.kts` and the release contract to current and target `versionCode 6 / versionName 0.1.5`; no later Android identity mutation is proposed by this documentary reconciliation.
