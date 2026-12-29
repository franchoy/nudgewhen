# Release Charter — NudgeWhen v0.1.6

**Document status:** Phase 3 documentary closure candidate — Phases 0 through 3 complete; 4 Complete / 4 Planned. Phases 0 through 2 are formally Complete; the Phase 3 compatibility and recovery proof is landed and JVM-qualified. Formal Phase 3 completion requires qualified documentary landing and separate maintainer acceptance. The formal model remains 3 Complete / 5 Planned. Phase 4 is not authorized.

## Release identity

- Version: `v0.1.6` — Reliable Local Persistence.
- Single release branch: `release/v0.1.6`.
- Accepted starting main commit: `18e04dcac9be705ca99757242baafd8be9472876`.
- Latest published release: [v0.1.5 — Set Reminder Time](https://github.com/franchoy/nudgewhen/releases/tag/v0.1.5), published 2026-12-07, all eight phases accepted.
- Current Android identity: `versionCode 6 / versionName 0.1.5`.
- Future target Android identity: `versionCode 7 / versionName 0.1.6`, alignment only in separately authorized Phase 5.
- v0.1.6 is not merged, tagged, published or release-ready. The application remains experimental.

## Single product promise

Preserve the last committed local reminder list against failed or interrupted pre-commit saves, while retaining existing reminder operations, complete record content and persistence compatibility. Phase 2 implements and qualifies the mechanism, and Phase 3 supplies compatibility/recovery proof, within adopted JVM fixture boundaries; the release promise remains bounded and depends on later integration and actual device/provider proof.

## Goals

- Establish a reliable-save mechanism with an explicit commit point and defined pre-commit, commit and uncertain post-commit outcomes.
- Retain the NWR3 on-disk representation and byte-compatible serialization for accepted data; retain NWR1/NWR2 backward loading and lazy migration. Do not rewrite on load or on existing controller no-op paths.
- On a known pre-commit failure, preserve the previous committed bytes, or preserve absence when the target did not exist. Do not silently publish an incomplete list after interrupted staging.
- Define safe handling of stale staging material, failed synchronization, unsupported atomic replacement and ambiguous outcomes. Never silently fall back to a non-atomic overwrite. The Phase 1 mechanism decision is owner-adopted and the Phase 2 implementation is landed with bounded JVM proof.
- Preserve reminder identity, ordering, text, done state, optional time, all existing behavior and the controller's publish-after-save semantics. If publication acknowledgement is uncertain, the adopted architecture requires a recovery-required write fence rather than falsely promising rollback.
- Preserve existing deterministic tests, including the 100 persistence tests in the released source. Add focused fault-injection and compatibility tests; qualify the actual Android path on a bounded device. No blanket power-loss, crash-safety or multi-device claim without evidence.

## Explicit non-goals

- No notification, alarm, scheduling, recurrence, voice, speech, location, geofencing, contextual/device-state trigger, background service, application networking, sync, analytics or telemetry functionality.
- No new storage format (NWR4), database migration, new permission, Android component, dependency, toolchain upgrade, OpenCode harness change or unrelated UI redesign.
- No new platform qualification, D0 or D1 execution, native ABI work, privileged operation, VM activity or reopening of previously consumed authorization.
- No guarantee of recovery after every possible crash or power loss, hostile modification, concurrent multi-writer access or storage failure. No automatic backup/export feature or downgrade support beyond the already established format boundary.

## Product-scope authorization

The closed allowed capability set remains `["reminders", "persistence"]`. The machine-readable release contract records this scope. The scope defines release goals only; it does not authorize implementation without exact phase and path approval.

## Architecture boundary

The maintainer adopted the [reliable persistence architecture](reliable-persistence-architecture.md) and its 63-obligation proof matrix after the Phase 1 comparison of same-directory staged replacement and platform-supported alternatives. The landed Phase 2 implementation uses exclusive private same-directory staging, complete channel writing, explicit file synchronization and established channel closure, followed by exactly one atomic namespace replacement. Actual replacement is the commit point; unconfirmed close or an unacknowledged move requires a sticky recovery-required write fence and fresh-process strict canonical loading. Existing-target replacement must be qualified on the actual provider; no non-atomic fallback or universal power-loss guarantee. The adopted contract freezes the failure, ownership, concurrency and resource boundaries. The architecture itself grants no implementation or dependency authority. Phases 2 and 3 are JVM-qualified within the adopted save and recovery fixtures; Phase 4 integration and Phase 5 device qualification remain held. The release preserves NWR3; the architecture decision concerns save publication, not a new wire format.

## Phase model

The [phase list](phase-list.md) and `scripts/release_contract.json` define Phases 0 through 7. Phases 0–2 are formally `Complete`; the Phase 3 compatibility and recovery proof is landed and qualified within its JVM fixture boundary. This documentary candidate designates Phases 0–3 `Complete` and Phases 4–7 `Planned` (`4 Complete / 4 Planned`) conditional on qualified documentary landing and separate formal Phase 3 acceptance. The formal model remains `3 Complete / 5 Planned`; Phase 4 is not authorized. The accepted bootstrap landing is recorded in [EXP-0099](../../agentic-development/experiments/EXP-0099.md); Phase 0 formal acceptance and the Phase 1 study and decision are reconciled in [EXP-0100](../../agentic-development/experiments/EXP-0100.md). Phase 1 was formally accepted on 2026-12-22. [EXP-0101](../../agentic-development/experiments/EXP-0101.md) records the historical Phase 2 implementation and documentary candidate; Phase 2 was formally accepted on 2026-12-24. [EXP-0102](../../agentic-development/experiments/EXP-0102.md) records the landed Phase 3 recovery proof and separate documentary closure boundary.

## Bootstrap and repository boundaries

The previously adopted `V0_1_6_PHASE_0_BOOTSTRAP_EXCEPTION_001` was permanently terminated by explicit maintainer acceptance of Phase 0 on 2026-12-21, at the exact qualified closure commit `88f15ae43eb4f854d1124de3a4d0a20e8208d929`. Historically it substituted solely the inherited stale active-branch predicate for separately scoped Phase 0 tasks; it never waived clean/exact baselines, privacy, hard stops, exact paths, validation or Category C and never granted independent file mutation or repository action. Do not reuse or reactivate it. Both Phase 0 native transactions are terminal and must not be reused. Historical bootstrap and successor exceptions remain terminated or frozen as recorded; no retrospective waiver.

## Maintenance separation and historical preservation

The maintainer approved product development independently of unfinished post-v0.1.5 platform maintenance; that window is not declared complete. D0 remains PARKED after terminal NONPASS; D1 remains HELD. All existing STOPs, consumed/retired authorizations, historical evidence limitations, worker-method holds, publisher freshness requirements and other operational holds remain unchanged. D0 terminal disposition SHA-256 `b7149e622d90b5ea0cc193beace35dc71f457596e42356864c3c7e0dd9d612a9`; closure archive SHA-256 `bdacedb3f6daacfe4d21171c9189d26ffbe60d783de66c7e729d66523962956d`. These identify external retained evidence, not new repository artifacts. The wider 107 inputs were not individually reauthenticated; the reconciled missing draft remains unavailable.

The published v0.1.5 release record supersedes pending-state wording in its immutable source snapshot. Earlier release directories, experiment records, tags, commits and historical ledgers are preserved. No accepted record is rewritten. Dependency upgrades are deferred; the released toolchain and validator remain unchanged.

## Acceptance and release gate

Require the separately accepted Phase 1 architecture, deterministic existing/new JVM tests, storage compatibility and interruption/failure evidence, bounded Android device evidence, final Android identity, integrated audit, exact-commit clean offline validation and successful required exact-head CI under the existing policy. Keep historical limitations explicit. A candidate validator pass alone cannot accept a phase, authorize subsequent work, or establish release readiness. Repository actions (including stage, commit, push, final PR, annotated tag and release) require separate explicit maintainer authorization.
