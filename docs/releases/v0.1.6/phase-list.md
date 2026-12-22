# Phase List — NudgeWhen v0.1.6

**Document status:** Phase 1 architecture documentary closure candidate — Phases 0 through 1 complete; 2 Complete / 6 Planned. Phase 0 is formally Complete; the Phase 1 architecture is owner-adopted. Formal Phase 1 completion requires qualified landing and separate maintainer acceptance. Phase 2 is not authorized.

The active charter is [release-charter.md](release-charter.md). Phase 0 was formally accepted on 2026-12-21 and its bootstrap exception is permanently terminated. The [owner-adopted Phase 1 architecture and proof matrix](reliable-persistence-architecture.md) are recorded in this successor candidate. Status values are lifecycle values, not permission grants. Each phase requires its own explicit authorization and evidence. The D0 route is PARKED and all operational holds remain.

## Phase 0 — Release Definition & Bootstrap

Synchronize the current-facing governance, release charter, phase list, release contract, validation documentation and evidence headers. Reconcile v0.1.5 publication without rewriting historical records. Keep Android identity at 6 / 0.1.5. No product implementation or architecture selection.

### Acceptance boundary

Verify exact baseline, authorized path set, document consistency, unchanged historical/product/toolchain paths and candidate validation. Independent review, exact-head qualification and explicit acceptance terminate the bootstrap exception; Phase 1 requires separate authority.

### Status

Complete

## Phase 1 — Reliable Persistence Architecture Contract

Freeze the save mechanism, supported filesystem assumptions, staged-file ownership, commit point, synchronization, failure/uncertain-outcome and recovery semantics; compare platform-supported alternatives. Preserve NWR3 and existing controller contracts. No implementation.

### Acceptance boundary

Approve exact architecture and test matrix, including pre-commit failure, target absence, stale staging, unsupported atomic move, post-commit ambiguity and bounded Android qualification. Explicitly document non-guarantees.

### Status

Complete

## Phase 2 — Reliable Save Implementation & JVM Proof

Implement only the accepted architecture using separately authorized exact paths. Preserve existing wire format and all prior tests. Add focused deterministic failure injection.

### Acceptance boundary

All affected and existing JVM tests pass; prove commit-point semantics, no non-atomic fallback and appropriate controller behavior. No release identity or unrelated dependency change.

### Status

Planned

## Phase 3 — Persistence Compatibility & Recovery Proof

Prove NWR1/NWR2 backward loading, NWR3 exact byte compatibility, lazy migration and no-op behavior. Verify previous-data or absence preservation on pre-commit failure and fresh-store behavior after interrupted staging.

### Acceptance boundary

Retained compatibility suite plus focused recovery tests pass. Explicitly qualify post-commit uncertainty and remaining storage limits; do not claim unconditional crash durability.

### Status

Planned

## Phase 4 — Application Integration & Regression

Verify the existing application/controller integration and unchanged Compose interactions, restart restoration, and identity/order/text/done/time preservation. Only architecture-required integration may be separately authorized.

### Acceptance boundary

Existing behavior and regression evidence pass. No unrelated UI features, permissions or components; integration review accepted.

### Status

Planned

## Phase 5 — Integration & Device Validation

Separately align Android identity to 7 / 0.1.6 and qualify the exact build on a bounded physical device. Use disposable fixtures, verify pre-existing data/format behavior, and avoid destructive tests on real reminders.

### Acceptance boundary

Exact Android identity, bounded device installation/restart and accepted safe failure/recovery observations; explicitly report limits and backup/restore scope.

### Status

Planned

## Phase 6 — Integrated Audit & Reconciliation

Independently review source, phase contracts, test/evidence provenance, exact path/action compliance, historical STOPs and operational holds. Resolve material in-scope findings before release.

### Acceptance boundary

No material unresolved release-gating finding; record any limitation or STOP without erasing history. Separate formal acceptance.

### Status

Planned

## Phase 7 — Full Pre-Release Gate

Run the unchanged canonical regression and definitive clean offline validator on the exact candidate, obtain successful required exact-head CI, and reconcile documentary closure.

### Acceptance boundary

All required release gates and phase evidence accepted. A single final PR into main, annotated tag and GitHub release are separate owner-authorized repository actions, not implied by Phase 7.

### Status

Planned
