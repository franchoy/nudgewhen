# Security Policy

NudgeWhen is in an early experimental stage. This document explains how to report a suspected security vulnerability, what to expect, and what the project does and does not promise.

## Current state

NudgeWhen is an early experimental project. The current and historical release states are:

- [v0.1.5](https://github.com/franchoy/nudgewhen/releases/tag/v0.1.5) is the latest published experimental source release, with local reminders and persistence. Earlier releases remain historical evidence.
- v0.1.6 — Reliable Local Persistence — is the active release definition on `release/v0.1.6`. Phases 0–2 are formally `Complete`; the Phase 3 compatibility and recovery proof is landed and qualified within its JVM fixture boundary. This documentary candidate designates Phases 0–3 `Complete` and Phases 4–7 `Planned` (`4 Complete / 4 Planned`) conditional on qualified documentary landing and separate formal Phase 3 acceptance. The formal model remains `3 Complete / 5 Planned`; Phase 4 is not authorized. The Phase 0 bootstrap exception is permanently terminated; v0.1.6 has not been merged, tagged or published as a release.
- The released v0.1.5 save mechanism does not guarantee atomic replacement. The active v0.1.6 branch implements staged atomic replacement with bounded JVM save and compatibility/recovery proof, not general crash or power-loss durability or actual Android provider qualification. Do not rely on the application as the sole copy of critical reminders.
- Android source, local validation and CI exist. No production-readiness, stability, security or general compatibility guarantee is made.
- This document does not create a production support promise. There is no supported-version matrix at this stage. Supported-version guidance will be added when a releasable production-oriented version exists.

## Primary reporting route: GitHub private vulnerability reporting

GitHub private vulnerability reporting is enabled on this repository and is the primary route for reporting suspected security vulnerabilities. It submits the vulnerability privately to the repository maintainers.

To file a report:

1. Open the repository on GitHub.
2. Open the repository's **Security** area (sometimes labelled "Security and quality").
3. Select **Report a vulnerability**.
4. Complete and submit the private report.

This is the ordinary reporter workflow. It is distinct from the maintainer's draft-advisory workflow, which is not described here because it is not the reporter's route.

## Fallback route: minimal public issue requesting private contact

If GitHub private vulnerability reporting is not available for any reason, open a minimal public issue that requests a private contact route.

The issue body must contain only the request for private contact. It must NOT contain:

- Vulnerability details.
- Exploit steps.
- Reproduction steps.
- Proof of concept.
- Logs, stack traces, or screenshots.
- Personal data, credentials, or session identifiers.
- Affected component names, file paths, line numbers, or version strings.
- Any information that could be used to construct an exploit.

Sensitive material must not be filed as a normal public bug report.

## What to expect after a report

Reports are reviewed on a best-effort basis by the single project maintainer. The project does not promise:

- A response time.
- A remediation time.
- A coordinated-disclosure timeline or embargo length.
- CVE assignment.
- A bug bounty or any monetary award.
- A security audit or formal verification.
- A specific fix version or release date.
- Any other security guarantee.

## What the project does not have

The project does not currently have:

- A security audit.
- A bug bounty program.
- A published threat model.
- A signed release process.
- An out-of-band communication channel for security.
- Encryption guarantees beyond what the chosen platform provides.
- A privacy program.
- A production-readiness, stability, security, or compatibility guarantee.
- A supported-version matrix or a formal support channel.

## Ordinary non-security defects

Ordinary non-security defects (typos, broken links, missing documentation, application defects when an application exists) are reported through the bug-report issue form, not through the security-reporting route.

## Conduct reports are separate

Concerns about contributor behaviour are reported through the routes described in `CODE_OF_CONDUCT.md`, not through the security-reporting route.

## No invented contact channel

This document does not publish a personal email address. The reporting routes above are the only routes.

## Supported versions

There are no supported versions at this time. When a releasable version exists, this document will be updated to specify which versions receive security updates and on what basis.
