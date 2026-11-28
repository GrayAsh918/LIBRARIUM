# LIBRARIUM — current project state

Status: working Android application with a local Room library, reading engine, statistics,
resilient catalogue search and ZIP backup. Builds, unit tests and lint pass on 2026-11-28.

## Completed

- Android project, version catalog, Hilt/KSP, Compose theme and navigation shell.
- Room v2 schema with Work / Author / Edition / Series / Collection / ReadingRecord /
  ReadingSession / Cover / ExternalReference / CatalogueCache, exported schemas, foreign keys and
  indexes. Explicit v1 → v2 migration.
- Enforced invariants at the database level: one unfinished reading record per work and one
  open reading timer globally (nullable unique keys).
- Home, Library (grid/list, search, filters, sorting), Work detail, Work editor.
- Reading engine: status transitions, re-reads, persisted timer with reboot/clock confirmation,
  manual sessions with chosen date, audiobook date-only flow.
- Series and collection screens with ordering, membership, completion marking and progress.
- Statistics with distinct unique-work and completed-record metrics, monthly charts, authors,
  formats and group summaries.
- Catalogue search: Open Library primary, Wikidata (via Wikipedia Search API) supplemental,
  Google Books best effort. Per-provider statuses, independent timeouts, cancellation, partial
  results, retry, debounce, next-page loading, conservative dedupe, seven-day Room cache and
  offline cached results. No keys or scraping.
- Catalogue import creates Work + Edition + ExternalReference rows transactionally; repeated ISBN
  imports do not duplicate data.
- Work type selector is a real button-backed menu; all requested types are supported, saved in
  Room, editable later, with safe fallback for unknown legacy values.
- Versioned ZIP backup export/import with checksum validation, merge/remap and full restore.
- JVM unit tests (rules, statistics, filtering, Room, timer, backup, providers, coordinator, cache,
  migration, work-type persistence and selector UI) — 86 tests, 0 failures.

## Known limitations

- Google Books without a key returns HTTP 429 (anonymous quota 0) on the tested network. It is
  shown as `RATE_LIMITED`; Open Library/Wikidata continue to work. No key was added.
- Wikidata has no cover images; Open Library/Wikidata often lack ISBN for Russian records. Empty
  fields stay empty and can be completed in the editor.
- Some modern Russian books are absent from all keyless sources. Control query «Страж» А. Пехова
  returned no results from Open Library/Wikidata; manual creation remains available. See
  `docs/CATALOGUE_RESEARCH.md`.
- No Compose instrumentation tests on a physical device and no device run: no device/emulator was
  connected. Provider checks were real HTTP checks from the development PC plus MockWebServer tests.
- A manual session's duration can be edited, but not its date (delete and re-add to change date).
- Group cards in the Library list use the designed placeholder instead of a stored group cover.
- Grid/list mode and filters are not persisted across app restarts (DataStore dependency present,
  preference persistence not wired).
- Statistics charts use a small Compose Canvas implementation, not Vico.
- Catalogue providers require network; the local library never depends on them.

## Verify locally

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Next step

Run the app on a real device, verify Russian/English search, partial provider failure, offline
cached results and work-type editing with TalkBack/font scaling. Then consider optional Compose
instrumentation tests for the remaining flows (timer, manual session, collection reorder, backup
roundtrip) and an optional user-supplied Google Books key (build-time only, never committed).
