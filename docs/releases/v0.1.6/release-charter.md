# Release Charter — NudgeWhen v0.1.6

**Document status:** Phase 0 documentary closure candidate — Phases 0 through 0 complete; 1 Complete / 7 Planned. Formal acceptance requires separate maintainer adoption after exact-head closure qualification. Phase 1 remains unauthorized.

## Release identity

- Version: `v0.1.6` — Reliable Local Persistence.
- Single release branch: `release/v0.1.6`.
- Accepted starting main commit: `18e04dcac9be705ca99757242baafd8be9472876`.
- Latest published release: [v0.1.5 — Set Reminder Time](https://github.com/franchoy/nudgewhen/releases/tag/v0.1.5), published 2026-12-07, all eight phases accepted.
- Current Android identity: `versionCode 6 / versionName 0.1.5`.
- Future target Android identity: `versionCode 7 / versionName 0.1.6`, alignment only in separately authorized Phase 5.
- v0.1.6 is not merged, tagged, published or release-ready. The application remains experimental.

## Single product promise

Preserve the last committed local reminder list against failed or interrupted pre-commit saves, while retaining existing reminder operations, complete record content and persistence compatibility. This promise is a bounded target, not an implemented guarantee at Phase 0.

## Goals

- Establish a reliable-save mechanism with an explicit commit point and defined pre-commit, commit and uncertain post-commit outcomes.
- Retain the NWR3 on-disk representation and byte-compatible serialization for accepted data; retain NWR1/NWR2 backward loading and lazy migration. Do not rewrite on load or on existing controller no-op paths.
- On a known pre-commit failure, preserve the previous committed bytes, or preserve absence when the target did not exist. Do not silently publish an incomplete list after interrupted staging.
- Define safe handling of stale staging material, failed synchronization, unsupported atomic replacement and ambiguous outcomes. Never silently fall back to a non-atomic overwrite. Phase 1 selects the mechanism; Phase 0 does not.
- Preserve reminder identity, ordering, text, done state, optional time, all existing behavior and the controller's publish-after-save semantics. If post-commit failure introduces a disk/memory mismatch, Phase 1 must define the response rather than falsely promising rollback.
- Preserve existing deterministic tests, including the 100 persistence tests in the released source. Add focused fault-injection and compatibility tests; qualify the actual Android path on a bounded device. No blanket power-loss, crash-safety or multi-device claim without evidence.

## Explicit non-goals

- No notification, alarm, scheduling, recurrence, voice, speech, location, geofencing, contextual/device-state trigger, background service, application networking, sync, analytics or telemetry functionality.
- No new storage format (NWR4), database migration, new permission, Android component, dependency, toolchain upgrade, OpenCode harness change or unrelated UI redesign.
- No new platform qualification, D0 or D1 execution, native ABI work, privileged operation, VM activity or reopening of previously consumed authorization.
- No guarantee of recovery after every possible crash or power loss, hostile modification, concurrent multi-writer access or storage failure. No automatic backup/export feature or downgrade support beyond the already established format boundary.

## Product-scope authorization

The closed allowed capability set remains `["reminders", "persistence"]`. The machine-readable release contract records this scope. The scope defines release goals only; it does not authorize implementation without exact phase and path approval.

## Architecture boundary

Phase 1 compares same-directory staged replacement (including synchronization and supported atomic move semantics) with platform-supported alternatives such as Android AtomicFile, considering minimum SDK 26, JVM testability, stale-file recovery, absence semantics and actual commit/return behavior. The mechanism is not selected here. The phase must freeze the failure contract, concurrency assumptions, operation and resource bounds, and the test strategy. It must not add implementation or dependencies. The release preserves NWR3; the architecture decision concerns save publication, not a new wire format.

## Phase model

The [phase list](phase-list.md) and `scripts/release_contract.json` define Phases 0 through 7. The documentary closure candidate designates Phase 0 `Complete` and Phases 1–7 `Planned` (`1 Complete / 7 Planned`). These are proposed synchronized statuses, not formal acceptance. Phase 0 defines the release and synchronizes current-facing documents; the accepted bootstrap landing is recorded in [EXP-0099](../../agentic-development/experiments/EXP-0099.md). Separate exact-head closure qualification and explicit maintainer acceptance remain required. Phase 1 is not started or authorized.

## Bootstrap and repository boundaries

The separately adopted `V0_1_6_PHASE_0_BOOTSTRAP_EXCEPTION_001` remains in force until separate formal closure acceptance. On the exact authorized release branch and accepted baseline, it substitutes solely the inherited stale active-branch predicate for separately scoped Phase 0 tasks. It does not waive clean/exact baselines, privacy, hard stops, exact paths, validation or Category C. It grants no independent file mutation or repository action. Branch creation is separately authorized and not a termination event. Termination requires mutual document consistency, correct branch, independent review, required exact-head qualification and explicit maintainer acceptance. No reuse after termination. Historical bootstrap and successor exceptions remain terminated or frozen as recorded; no retrospective waiver.

## Maintenance separation and historical preservation

The maintainer approved product development independently of unfinished post-v0.1.5 platform maintenance; that window is not declared complete. D0 remains PARKED after terminal NONPASS; D1 remains HELD. All existing STOPs, consumed/retired authorizations, historical evidence limitations, worker-method holds, publisher freshness requirements and other operational holds remain unchanged. D0 terminal disposition SHA-256 `b7149e622d90b5ea0cc193beace35dc71f457596e42356864c3c7e0dd9d612a9`; closure archive SHA-256 `bdacedb3f6daacfe4d21171c9189d26ffbe60d783de66c7e729d66523962956d`. These identify external retained evidence, not new repository artifacts. The wider 107 inputs were not individually reauthenticated; the reconciled missing draft remains unavailable.

The published v0.1.5 release record supersedes pending-state wording in its immutable source snapshot. Earlier release directories, experiment records, tags, commits and historical ledgers are preserved. No accepted record is rewritten. Dependency upgrades are deferred; the released toolchain and validator remain unchanged.

## Acceptance and release gate

Require the separately accepted Phase 1 architecture, deterministic existing/new JVM tests, storage compatibility and interruption/failure evidence, bounded Android device evidence, final Android identity, integrated audit, exact-commit clean offline validation and successful required exact-head CI under the existing policy. Keep historical limitations explicit. A candidate validator pass alone cannot accept a phase, authorize subsequent work, or establish release readiness. Repository actions (including stage, commit, push, final PR, annotated tag and release) require separate explicit maintainer authorization.
