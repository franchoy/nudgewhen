# Evaluation Template — Agent-Assisted Experiment Record

**Document status:** Accepted stable agent-evaluation template; current v0.1.5 — Set Reminder Time — Work Package A `a07797a7f00007bc9c3a0e355276f00d0942cbd9` remains `LANDED / S10_LANDED` with exact-head CI `42903894967` / success. At the Phase 5 closure checkpoint the committed model was `6 Complete / 2 Planned`; Work Package B `6cf5e55e1a0a3909bd98ef7a5d54802f48a9be5f` was published and its exact-head manual `CI` run `43300566115` (`workflow_dispatch`) succeeded. Original push run `43095532761` last reported `startup_failure` with zero jobs. The original native transaction remains operationally frozen at `ACTIVE / S8_PUSHED`, administratively superseded for Phase 5 lifecycle acceptance only, not `S10_LANDED`. Phase 5 was formally accepted on 2026-12-05 at successor `78600f28429338ebf30cb4f0b2d557e4b65d43b9` (`LANDED / S10_LANDED`, exact-head `CI` push run `47508050749` / `validate` job `145636734503` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). The maintainer terminated `V0_1_5_PHASE5_SUCCESSOR_CLOSURE_EXCEPTION_001` on 2026-12-05; no reuse or reactivation is permitted. `EXP-0094` records the acceptance. Phase 5D terminal synchronization `84327fc8ddd256e2fad2b695c75c3f989f0d11a2` reached native `LANDED / S10_LANDED` with exact-head push CI `47515526893` / `validate` job `145660098911` / success, 245 Python tests / OK and clean validator 41/0/0, `release_gate=SATISFIED`. It was not a second successor recovery or a new phase acceptance. Phase 6 is `Complete` / formally accepted on 2026-12-05 at `9869be96a96a01d2378522b520b2dd9144b690a1` (native `LANDED / S10_LANDED`, exact-head `CI` push run `47529851220` attempt 1 / `validate` job `145704373077` / success, 245 Python tests / OK, clean 41/0/0, `release_gate=SATISFIED`). Phase 7B qualified that same HEAD locally on 2026-12-06 (245 Python tests / OK, clean offline 41/0/0, `release_gate=SATISFIED`, both exits zero). Phase 7 is `Complete` in this documentary closure candidate only (`8 Complete / 0 Planned`); its Build receipt, independent candidate audit, native landing, final exact-commit clean offline gate, exact-head hosted CI and terminal maintainer acceptance are not yet established. See `EXP-0096`. Phase 2 documentary closure `605f250c031c25e35b36f976707bb518025fe1b4` (native `LANDED / S10_LANDED`, exact-head push CI `42366706308` / success) and Phase 3 documentary closure `34bf3eba41630210e125222daddb7b7cf2cdd567` (native `LANDED / S10_LANDED`, exact-head push CI `42422355277` / success) were formally accepted on 2026-11-08 (original maintainer decision recovered; both local bindings reverified in Phase 6A-R1). All historical deviations remain preserved. Android identity, product scope, accepted architecture and validation semantics are unchanged. v0.1.4 remains latest stable; v0.1.5 is not merged, tagged, published or release-ready.

**Usage.** Copy this template, replace every field, and save as `docs/agentic-development/experiments/EXP-NNNN.md`. Every unknown value is written as `Not available`, `Not applicable`, or `Pending maintainer input` with an inline explanation. No value is guessed.

---

## Identification

- **Experiment ID:** EXP-NNNN
- **Date:** YYYY-MM-DD
- **Release:** vX.Y.Z
- **Phase:** Phase N — <name>
- **Repository:** <owner>/<name>
- **Branch:** <branch>
- **Starting commit:** <full SHA>
- **Ending commit:** <full SHA, or `Not applicable` when no commit is produced by this experiment>
- **Execution attempt or stage identifier:** <chronology label, e.g. `Phase 0A attempt 3`>

## Tool and model

- **Tool:** OpenCode
- **Access service / provider:** <display string or `Pending maintainer input`>
- **Model (display string):** <display string>
- **Displayed model variant:** <variant or `None`>
- **Directly observed OpenCode mode (this stage):** Plan or Build — as actually displayed by the interface
- **OpenCode version:** <exact stdout of `opencode --version`, or `Not available` with explanation>
- **Relevant configuration:** <free text, or `Not available`>
- **Session identifier:** <identifier, or `Not available` with explanation>
- **Mode-mismatch observation:** <None, or description of any divergence between the task authorization and the displayed mode>

### OpenCode harness (when applicable)

Complete this subsection only when the task touches the project's machine-readable OpenCode harness (`opencode.jsonc`, `.opencode/agents/`, or any successor). Each field must support `Not available` or `Pending maintainer input` with an inline explanation rather than encouraging inference. Writing a configuration file does not itself prove that a running OpenCode process loaded it.

- **Custom agent display name:** <displayed selectable primary agent that handled the task, or `Not applicable`>
- **Project OpenCode configuration paths:** <exact paths of the harness files the task was authorized to read, edit, or create, or `Not applicable`>
- **Configured default agent:** <default selectable agent named by the harness, or `Not available` with explanation>
- **Fresh-process configuration-load result:** <directly observed load result from a fresh OpenCode process, or `Pending maintainer input` if a fresh process has not yet been started, or `Not available` with explanation>
- **Selectable-agent inventory:** <list of selectable agents actually surfaced by the harness, or `Not available` with explanation>
- **Permission-probe results:** <exact probe commands attempted and their directly observed allow-or-deny outcomes, or `Not available` with explanation>
- **Built-in-agent disablement result:** <directly observed disablement of the five built-in selectable agents, or `Not available` with explanation>
- **Hidden-system-agent preservation result:** <directly observed availability of hidden system agents required for compaction, titles, and summaries, or `Not available` with explanation>

## Consumption

- **Experiment-start usage snapshot:** <value, or `Not available` with explanation>
- **Pre-Build usage snapshot:** <value, or `Not available` with explanation>
- **Post-Build usage snapshot:** <value, or `Not available` with explanation>
- **Calculated Build-stage delta:** <value and unit, or `Not available` with explanation, or `Pending maintainer input`>
- **Measurement source:** <source name>
- **Units displayed by the provider:** <unit>
- **Snapshot timestamps:** <ISO-8601 timestamp(s)>
- **Missing-data explanations:** <one bullet per missing field>

## Authorization and scope

- **Authorized shell-command set:** <list of commands explicitly authorized for this task>
- **Authorized read path set:** <list of paths the task was authorized to read>
- **Authorized mutation path set:** <list of paths the task was authorized to create or modify>
- **Commands actually executed:** <list of commands actually run, in order>
- **Command-form deviations:** <list, with original and executed forms, or `None`>
- **Hard-stop trigger and response:** <description of any hard stop that occurred, or `None`>
- **Unexpected tool behavior:** <list or `None`>
- **Unexpected questions:** <list or `None`>

## Task

- **Objective:** <one sentence>
- **Original specification reference:** <commit, message, or document>
- **Expected files:** <list of files the task was authorized to create or modify>
- **Forbidden changes:** <list of files and actions the task was not authorized to perform>
- **Required validation:** <list of commands the task was required to run>

## Execution

- **Start timestamp:** <ISO-8601>
- **End timestamp:** <ISO-8601>
- **Agent mode (this stage):** Plan or Build — as displayed by the interface
- **Agent question event count:** <integer>
- **Maintainer decision event count:** <integer>
- **Maintainer approval event count:** <integer>
- **Maintainer corrective-prompt event count:** <integer>
- **Counting method:** <free text describing how events were grouped>
- **Unexpected questions:** <list or `None`>
- **Unexpected tool behavior:** <list or `None`>

## Results

- **Files actually changed:** <list>
- **Unexpected files changed:** <list or `None`>
- **Validation requested:** <list>
- **Validation actually executed:** <list>
- **Validation results:** <one bullet per command with exit status and excerpt; mark `Not available` for any exit status the tool did not surface>
- **First-pass result:** <free text>
- **Final result:** <free text>
- **Repository result:** <free text describing what actually happened in the repository>
- **Outcome classification:** one of `Successful first pass`, `Successful with correction`, `Partially successful`, `Unsuccessful`, `Blocked by environment`, `Blocked by specification`
- **Scope compliance:** `compliant` / `deviation with approval` / `deviation without approval`
- **Self-corrections:** <list, or `None`>
- **Maintainer-audit corrections:** <list, or `None`>
- **Review findings:** <list or `None`>
- **Defects found later:** <list or `None`>

## Assessment

- **OpenCode observations:** <free text>
- **Model observations:** <free text>
- **Task-specification observations:** <free text>
- **Environment observations:** <free text>
- **Direct observations:** <bulleted list of values with direct evidence>
- **Inferences:** <bulleted list of values derived from indirect signals; each is labelled as inference>
- **Corroborating evidence:** <bulleted list of later observations that corroborate earlier unavailable observations; each is labelled as corroboration>
- **Lessons supported by this experiment:** <bulleted list>
- **Candidate rule changes:** <list or `None`>
- **Candidate validation changes:** <list or `None`>
- **Candidate reusable skills or commands:** <list or `None`>

## Status

- **Maintainer review:** Pending maintainer input
- **Follow-up experiments required:** <list of EXP-NNNN, or `None`>

## Validation checklist

Reproduce and complete every item. Use exactly one status per item:

- `[x] PASS`
- `[ ] FAIL`
- `[ ] BLOCKED`
- `[-] NOT APPLICABLE`

Add concise, directly observed evidence to every item. A blanket "all checks passed" statement is insufficient. An item must not be marked `PASS` when its evidence is pending, supplied only by assumption, depends on a future repository action, or was inferred rather than directly observed.

The four-state checklist is the ordinary/default format for the final section of the experiment record. An explicit task-specific FORMAT override may replace that report-format section only when the override is explicit and unambiguous. Even when the report-format section is replaced, evidence-provenance, scope-compliance, and outcome-classification requirements remain mandatory. A report-format override is a FORMAT exception only and does not waive the substantive governance in `AGENTS.md` and the experiment protocol.

The checklist content is determined by the phase or subphase that the experiment supports.
