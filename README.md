# NudgeWhen

NudgeWhen is an early-stage experimental open-source project exploring a voice-first, local-first contextual-reminder application for Android. The long-term vision is a useful, privacy-respecting application that works offline by default and lets users capture reminders through voice or contextual triggers.

## Project status

NudgeWhen is currently in the `v0.1.6` release train — **Reliable Local Persistence**. The current active branch is `release/v0.1.6`. Phase 0 is formally Complete following exact-head qualification and terminal closure landing; its bootstrap exception is permanently terminated. The Phase 1 architecture decision is owner-adopted. This documentary candidate designates Phases 0–1 `Complete` and Phases 2–7 `Planned` (`2 Complete / 6 Planned`) conditional on qualified landing and separate formal Phase 1 acceptance. The formal model remains `1 Complete / 7 Planned`; Phase 2 is not authorized. No v0.1.6 product implementation or release is claimed.

The latest published release is [v0.1.5 — Set Reminder Time](https://github.com/franchoy/nudgewhen/releases/tag/v0.1.5), published on 2026-12-07. All eight v0.1.5 lifecycle phases are accepted. Merged main: `18e04dcac9be705ca99757242baafd8be9472876`. Android artifact identity remains `6 / 0.1.5`; the v0.1.6 target `7 / 0.1.6` is future alignment only.

The published release record supersedes pending-state assertions in the immutable [v0.1.5 README snapshot](https://github.com/franchoy/nudgewhen/blob/18e04dcac9be705ca99757242baafd8be9472876/README.md) and its historical phase documents. The release tree and earlier evidence remain unchanged.

## What exists now

- Local textual reminder creation, listing, editing, permanent removal, done state, optional local date/time, and startup restoration.
- NWR3 storage with NWR1/NWR2 backward loading and lazy same-file migration. No-op operations do not write. The current store overwrites the live file; interrupted or failed writes are not guaranteed to preserve its previous bytes.
- Kotlin, Jetpack Compose, one app module and one launcher activity; Gradle 9.6.1, AGP 9.4.1, compile SDK 37, target SDK 36, minimum SDK 26.
- [Local validation](docs/local-validation.md), JVM tests, GitHub Actions CI and the bounded OpenCode governance harness. Retained v0.1.5 final Python regression: 245/OK; definitive clean validator: 41/0/0, gate satisfied. These are historical results, not v0.1.6 tests.
- Accepted physical-device evidence is limited to one Android 13 device. The published release is experimental source, not a production installer.

## What still does not exist

Automatic time notifications, alarms, recurrence, background scheduling, voice capture, location/context triggers, networking and sync are outside the current product scope. Reaching a stored time performs no automatic action. No general Android compatibility or production-readiness guarantee is made.

## Long-term design intentions

Voice-first capture, local-first processing and context-triggered reminders remain goals. The next bounded step is reliable local persistence before introducing notification scheduling.

## Agentic-development experiment

The repository retains the [experiment protocol](docs/agentic-development/experiment-protocol.md), [evaluation template](docs/agentic-development/evaluation-template.md) and [historical experiment records](docs/agentic-development/experiments/). Exact-path and separate repository-action authorization remain mandatory. Hermes is not integrated.

## Current release train

The single product promise for v0.1.6 is preservation of the last committed reminder list across failed or interrupted pre-commit saves, within the defined failure boundary. NWR3 and legacy loading remain unchanged. The adopted Phase 1 architecture selects exclusive private same-directory staging, complete channel writing, explicit file synchronization and established close, followed by one atomic namespace replacement. The actual replacement is the commit point; unconfirmed close or an unacknowledged move fences further writes until fresh-process recovery. No silent non-atomic fallback or universal crash-safety claim is permitted.

The unfinished post-v0.1.5 maintenance work is explicitly separated from product development. D0 is PARKED after terminal NONPASS; D1 and all other operational holds remain unchanged. The maintenance window is not declared complete. No consumed authorization is reopened. Dependency upgrades are deferred.

See the [active charter](docs/releases/v0.1.6/release-charter.md), [phase list](docs/releases/v0.1.6/phase-list.md) and [adopted reliable persistence architecture](docs/releases/v0.1.6/reliable-persistence-architecture.md).


## Reproducible local build

### Prerequisites

- JDK 17 or newer.
- Android SDK Platform 37 (the validator accepts the android-37 and android-37.0 directory layouts).
- Android SDK Build Tools 36.0.0.
- An Android SDK environment configured through `ANDROID_HOME` or `ANDROID_SDK_ROOT`.

The Phase 3 build was verified using OpenJDK 25.0.2 on Linux x86_64. This does not imply that this is the only supported environment. Other configurations may work, but they were not validated during Phase 3.

### Commands

```bash
./gradlew projects
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

### Output

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Build output and caches are ignored and not committed.

## Physical-device verification (v0.1.0 Phase 3 historical evidence)

The `v0.1.0` Phase 3 application was installed and launched on one physical device, not as a compatibility matrix:

- Device: UMIDIGI A15T.
- Android version: 13.
- Processor: MediaTek Helio G95.
- Memory: 8 GB RAM.
- Installation and launch succeeded.
- The exact static text was visible.

This is one evidence device, not a general compatibility statement.

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the kinds of contributions useful at this stage, the issue-first discussion convention, the small-and-focused pull-request convention, the AI-assistance disclosure requirement, and the rules of engagement.

## Code of conduct

All participants are expected to follow the project code of conduct. See [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## Security

To report a suspected security vulnerability, see [SECURITY.md](SECURITY.md). The primary route is GitHub private vulnerability reporting. The fallback is a minimal public issue requesting a private contact route, with no sensitive content. Security vulnerabilities are not filed as ordinary public bug reports.

## Support

This is an experimental project with a single maintainer and no formal support channel. Best-effort help is available through the configured GitHub issue forms when one matches the request:

- Defects use the bug-report form.
- Proposals use the feature-request form.
- Security reports use [SECURITY.md](SECURITY.md).
- Conduct reports use [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

No dedicated general-support form exists at this stage. No response time or support availability is guaranteed.

## License

This project is licensed under the Apache License 2.0. See [LICENSE](LICENSE) for the full license text.

## Related documents

- [Release charter — v0.1.6 (active)](docs/releases/v0.1.6/release-charter.md)
- [Phase list — v0.1.6 (active)](docs/releases/v0.1.6/phase-list.md)
- [Release charter — v0.1.5 (historical)](docs/releases/v0.1.5/release-charter.md)
- [Phase list — v0.1.5 (historical)](docs/releases/v0.1.5/phase-list.md)
- [EXP-0095 — Phase 6 integrated audit and reconciliation](docs/agentic-development/experiments/EXP-0095.md)
- [EXP-0096 — Phase 7 full pre-release gate](docs/agentic-development/experiments/EXP-0096.md)
- [Release charter — v0.1.4 (historical)](docs/releases/v0.1.4/release-charter.md)
- [Phase list — v0.1.4 (historical)](docs/releases/v0.1.4/phase-list.md)
- [Release charter — v0.1.3 (historical)](docs/releases/v0.1.3/release-charter.md)
- [Phase list — v0.1.3 (historical)](docs/releases/v0.1.3/phase-list.md)
- [Release charter — v0.1.2 (historical)](docs/releases/v0.1.2/release-charter.md)
- [Phase list — v0.1.2 (historical)](docs/releases/v0.1.2/phase-list.md)
- [Release charter — v0.1.1 (historical)](docs/releases/v0.1.1/release-charter.md)
- [Phase list — v0.1.1 (historical)](docs/releases/v0.1.1/phase-list.md)
- [Release charter — v0.1.0 (historical)](docs/releases/v0.1.0/release-charter.md)
- [Phase list — v0.1.0 (historical)](docs/releases/v0.1.0/phase-list.md)
- [Experiment protocol](docs/agentic-development/experiment-protocol.md)
- [Evaluation template](docs/agentic-development/evaluation-template.md)
- [Local validation guide](docs/local-validation.md)
- [Experiment records directory](docs/agentic-development/experiments/)
- [EXP-0006 — Phase 3 evidence](docs/agentic-development/experiments/EXP-0006.md)
- [EXP-0007 — Phase 4 evidence](docs/agentic-development/experiments/EXP-0007.md)
- [AGENTS.md](AGENTS.md)
- [OpenCode governance companion](docs/agentic-development/opencode-governance.md)
