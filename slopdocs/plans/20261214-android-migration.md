# Android migration

Keep the template-based Gradle project in `Android/` so ports can be compared with iOS in this repository. Start with a vertical slice; do not present incomplete features as parity.

- Preserve the template build tooling; add only dependencies needed by each slice. The copied template namespace is provisional and must not be published as a production application ID without deciding upgrade compatibility with the existing Android app.
- Port pure SpliitCore arithmetic and recorded API fixtures into fast JVM tests; keep currency-dependent minor units and UTF-16 FNV share rotation identical to upstream.
- Persist remembered groups and their individual instance URLs durably; fetch tRPC group summaries per instance. Group IDs are the means of access and must never be silently discarded on storage errors.
- Next slices: group details, expense CRUD and validation, balances/statistics/activity, documents, receipt OCR, settings and deep links. Preserve iOS edge cases documented in `CLAUDE.md`.
- iCloud key-value synchronization and Apple Foundation Models have no direct Android equivalent; Android backup/sync and local OCR need explicit product and privacy choices, not silent substitution. Investigate legacy Android React Native storage and package identity before offering an in-place upgrade.
- Migrate English and French together; use Android system formatting and accessible platform controls. Verify every increment with JVM tests and a debug build, then exercise critical flows against a real Spliit server.
