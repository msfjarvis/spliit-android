# Android migration status

`Android/` is based on `msfjarvis/android-template` at `685fba635c2b9c29abb5832086b1a2a82c01b37d`. Its namespace and application ID remain template values; determine the production ID and signing before release. The archived React Native app was iOS-only in its public repository; verify Play Console before assuming no legacy Android install exists.

## Implemented paths

- `SpliitNavigation.kt` routes groups, group create/edit, expenses, balances, totals, activity, identity, search, settings and QR scanning. `GroupsViewModel` and `RememberedGroupsStore` retain per-instance group IDs, names, flags, identity and optional default split. A missing or unknown default split does not discard a group.
- `expense/entry` and `expense/edit` create and update tRPC expenses; edits preserve category, recurrence, notes, conversion fields and documents. `documents/ui` uploads picked images before saving; `receipt/ReceiptCapture.kt` uses bundled ML Kit text recognition to prefill the form. The scan photo itself is not attached automatically. `ExpenseShares` implements deterministic whole-minor-unit apportionment but is not yet used in a live split preview.
- `links/IncomingLink.kt` validates OS-opened official HTTPS/custom-scheme links; self-hosted origins must be explicitly trusted. Pasted links and QR codes retain their own instance. Android App Links need the production package/signing certificate in the server's Digital Asset Links configuration.
- `categories/` translates the server's built-in categories into English/French with fallback for unknown values. The category picker and expense lists consume it.

## Outstanding release and parity risks

- The project currently accepts **HTTPS only**, including for self-hosted instances. iOS also allows local-network HTTP. Supporting it needs a local-only transport policy and redirect protection.
- Android backup is disabled; there is no cross-device equivalent for iCloud key-value sync or a legacy Android AsyncStorage importer. Group links are the only recovery path and must not be silently lost. The old public React Native source stored `recent-groups` and `spliit-settings`; Android AsyncStorage, if a prior Android app existed, uses `RKStorage` SQLite rather than the iOS manifest files.
- Receipt OCR has a rule parser and on-device text recognition, not Apple's Foundation Models; the parser has narrower date recognition. Camera capture/automatic receipt-photo attachment, default category suggestion, Siri/Shortcuts equivalents, and complete document viewing are not fully ported.
- App behavior still needs broad parity review against `CLAUDE.md`, live-server tests for create/update/delete/upload and self-hosted configurations, full Android UI/accessibility tests, and production identity/signing. Existing emulator checks used recorded responses, not a live server.
- The source iOS app has several locale and lifecycle edge cases; see `CLAUDE.md`. In particular, group currency precision, actor attribution, response renames, explicit clearing values, default splits and document upload lifecycle are load-bearing.

## Reference guides consulted

`ios-to-android/references/analysis-and-project-audit.md`, `project-setup-and-gradle.md`, `architecture-and-viewmodels.md`, `state-and-reactive-flows.md`, `ui-layout-swiftui-to-compose.md`, `navigation-compose.md`, `preferences-datastore.md`, `camera-camerax.md`, `permissions-runtime.md`. Further guides are required before porting their corresponding platform features.
