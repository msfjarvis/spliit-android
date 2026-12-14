# Android migration status

`Android/` was copied from `msfjarvis/android-template` at `685fba635c2b9c29abb5832086b1a2a82c01b37d`; its namespace and application ID remain the template's and must be resolved against the legacy Android app before release. See `slopdocs/plans/20261214-android-migration.md`.

Current slice: `MainActivity` displays `GroupsListScreen`; `GroupsViewModel` validates pasted HTTPS group links, looks up `groups.list` on that specific instance and stores IDs, instance URLs and names with `RememberedGroupsStore`. Refresh shows saved names if an instance fails. Group detail navigation and creation are not yet implemented. Plain HTTP instances are not yet supported; enabling them needs an explicit local-network-only policy because group IDs are access credentials. Backup is disabled until a recovery/sync policy is decided. No React Native Android data migration has been implemented; do not ship as an update before investigating it.

`ExpenseShares` ports the iOS whole-minor-unit, UTF-16/FNV rotation logic and has host-side cases, but is not yet used by an expense UI. tRPC read coverage is limited to group summaries; no server-backed or device UI test has been performed. Receipt scanning, expense CRUD, balances, activity, settings, deep links, iCloud replacement and Android platform integrations remain outstanding.

Reference guides consulted from the `ios-to-android` skill: `analysis-and-project-audit.md`, `project-setup-and-gradle.md`, `architecture-and-viewmodels.md`, `state-and-reactive-flows.md`, `ui-layout-swiftui-to-compose.md`, `navigation-compose.md`, `preferences-datastore.md`. Further guides are required before porting their corresponding features.
