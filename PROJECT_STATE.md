# LIBRARIUM — current project state

Status: working Android application with a local Room library, reading engine, statistics,
catalogue search and ZIP backup. Builds and unit tests pass on 2026-11-28.

## Completed

- Android project, version catalog, Hilt/KSP, Compose theme and navigation shell.
- Room v1 schema with Work / Author / Edition / Series / Collection / ReadingRecord /
  ReadingSession / Cover / ExternalReference, exported schema, foreign keys and indexes.
- Enforced invariants at the database level: one unfinished reading record per work and one
  open reading timer globally (nullable unique keys).
- Home, Library (grid/list, search, filters, sorting), Work detail, Work editor.
- Reading engine: status transitions, re-reads, persisted timer with reboot/clock confirmation,
  manual sessions with chosen date, audiobook date-only flow.
- Series and collection screens with ordering, membership, completion marking and progress.
- Statistics with distinct unique-work and completed-record metrics, monthly charts, authors,
  formats and group summaries.
- Google Books + Open Library search with partial-failure handling, conservative dedupe and local
  cover download; manual creation always available.
- Versioned ZIP backup export/import with checksum validation, merge/remap and full restore.
- JVM unit tests (rules, statistics, filtering, Room, timer, backup) — passing.

## Known limitations

- No Compose instrumentation/UI tests; none were run because no device/emulator was started.
- A manual session's duration can be edited, but not its date (delete and re-add to change date).
- Group cards in the Library list use the designed placeholder instead of a stored group cover.
- Grid/list mode and filters are not persisted across app restarts (DataStore dependency present,
  preference persistence not wired).
- Statistics charts use a small Compose Canvas implementation, not Vico.
- Catalogue providers require network; the local library never depends on them.

## Verify locally

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Next step

Run the app on a real device, exercise the acceptance scenarios in `docs/PRD.md` §7, then add
Compose UI tests for: manual work creation, timer start/stop with confirmation, manual session,
collection reorder and backup roundtrip.
