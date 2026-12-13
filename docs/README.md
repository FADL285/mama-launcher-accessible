# Documentation

Start here. Code, commits and docs are in English; the family guide and user-facing strings are Arabic.

## Current guides

| Document | Use it for |
| --- | --- |
| [Screens and flows](screens-and-flows.md) | What each screen does and how people move between them |
| [Settings and protection](settings-and-protection.md) | Settings sections, stored preferences, PIN and session rules |
| [Permissions and privacy](permissions-and-privacy.md) | Each permission, behavior on denial, data kept, Google Play status |
| [Architecture](architecture.md) | Modules, data ownership, lifecycle and safety invariants |
| [Build and test](build-and-test.md) | Toolchain, CI gates, golden review, signing and update continuity |
| [Releases and the Google Play path](release-and-play.md) | Flavors, versions, build types and what Play still needs |
| [Decisions](decisions.md) | Owner decisions the code depends on |
| [Release notes](release-notes.md) | What users gain and lose in each release |
| [Family guide (Arabic)](family-guide.ar.md) | Setup, everyday use, permission/speech recovery and safe handoff |
| [Performance baseline](performance-baseline.md) | Measurement protocol for low-end phones (results still pending) |
| [Enhancement plan](plans/2026-11-11-enhancement-plan.md) | Tasks T-01 to T-17, their scope and order |

## Validation and audit records

Dated records tied to a specific commit. Their counts and statuses are not current unless a current guide repeats them.

- [0.14 audit](audit-014.md) and [0.14 handset fixes](handset-feedback-014.md).
- [Audits of 2026-11-11 and 2026-11-12](audits/).
- [No-notification candidate validation](no-notification-candidate.md) and [notification/history feature validation](notification-history-validation.md).

## History, not current release instructions

- [0.13 handset feedback](handset-feedback-013.md), [bounded audit](audit-013.md), [PR8 triage](pr8-review-triage.md).
- [PR7 handset/dialpad triage](pr7-handset-dialpad-triage.md).
- [PR6 review triage](pr6-review-triage.md).
- [Dialer and voice research, 2026-11-09](dialer-voice-research-2026-11-09.md): options research, not a shipped Egyptian voice or tablet plan.
- [Initial security audit](../SECURITY-AUDIT.md) and [earlier review follow-up](../REVIEW-FOLLOWUP.md).

Use current source and tests to settle behavior questions. Historical documents are evidence of earlier work, not permission to change a release or merge a PR.
