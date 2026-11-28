# LIBRARIUM — current project state

Status: working Android application with a local Room v3 library, reading engine, statistics,
resilient catalogue search, independent cycle catalogue, and ZIP backup. Builds, unit tests and
lint pass on 2026-11-28 (120 JVM tests, 25 suites).

## Completed

- Android project, version catalog, Hilt/KSP, Compose theme and navigation shell.
- Room v3 schema with Work / Author / Edition / Series / SeriesWork / SeriesCatalogueItem /
  Collection / ReadingRecord / ReadingSession / Cover / ExternalReference / CatalogueCache,
  exported schemas, foreign keys and indexes. Explicit v1 → v2 → v3 migrations.
- Enforced invariants at the database level: one unfinished reading record per work and one
  open reading timer globally (nullable unique keys).
- Home, Library (grid/list, search, filters, sorting), Work detail, Work editor.
- Reading engine: status transitions, re-reads, persisted timer with reboot/clock confirmation,
  manual sessions with chosen date, audiobook date-only flow.
- Series and collection screens with ordering, membership, completion marking and progress.
- Statistics with distinct unique-work and completed-record metrics, monthly charts, authors,
  formats and group summaries.
- Catalogue search: FantLab primary for Russian-language works/editions, Open Library broad
  international source, Wikidata supplemental, Google Books best effort. FantLab cycles are expanded
  into separate Works with Series/SeriesWork; Russian editions with ISBNs are imported; per-provider
  statuses, independent timeouts, cancellation, partial results, retry, debounce, next-page loading,
  conservative merging, seven-day Room cache and offline cached results. No keys or scraping.
- Catalogue import creates Work + all available Editions + ExternalReference rows + optional Series
  link transactionally; repeated imports do not duplicate data. Identity is resolved by provider
  work ID, then normalized title/alternative title + author, and ISBN only after a same-work check.
  ISBN conflicts never overwrite another Work's external reference.
- FantLab cycle composition is stored independently in `SeriesCatalogueItem`. Importing one novel
  loads the full available cycle, links existing Works by FantLab ID, and does not add unimported
  books to the library. Sync is background, partial-safe, manually refreshable, and stores local
  covers with bounded parallelism.
- Series screen shows the complete cycle with local covers, position, author, year, library/reading
  status and progress; unlinked items open a details dialog and can be added without duplicates.
- Work type selector is a real button-backed menu; all requested types are supported, saved in
  Room, editable later, with safe fallback for unknown legacy values.
- Versioned ZIP backup export/import with checksum validation, merge/remap and full restore,
  including catalogue items, series external identity and their local covers. Backup format v2 is
  backward compatible with v1.
- JVM unit tests (rules, statistics, filtering, Room, timer, backup, providers, coordinator, cache,
  migration, work-type persistence, cycle synchronization, identity conflicts and selector UI) —
  120 tests, 0 failures.

## Known limitations

- Google Books without a key returns HTTP 429 (anonymous quota 0) on the tested network. It is
  shown as `RATE_LIMITED`; Open Library/Wikidata continue to work. No key was added.
- Wikidata has no cover images; Open Library/Wikidata often lack ISBN for Russian records. Empty
  fields stay empty and can be completed in the editor.
- Some modern Russian books are still absent from keyless sources; manual creation remains available.
  FantLab closes the main control gaps (including «Страж» А. Пехова), but coverage is not universal.
  See `docs/CATALOGUE_RESEARCH.md` and `docs/FANTLAB_RESEARCH.md`.
- FantLab cycles no longer use the old "first two child editions" import limit. Full literary
  composition is loaded from `children`; mini-cards provide metadata and 14/25 covers for the
  control cycle «Хроники Амбера». Items without a source cover keep a placeholder. Detailed
  editions for unimported child works are not fetched in advance; the user imports a book to obtain
  its editions, and the cycle item is then linked.
- FantLab `originalTitle` is stored on catalogue items but is not a separate Work column.
- FantLab API is v0.9 test mode; no numeric rate limit is documented, so requests are bounded.
  A cycle query is expanded into child works; there is no dedicated cycle-import screen in v1, so
  importing the first child is the supported path to create the full cycle without adding all books.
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

Run the app on a real device, verify «Девять принцев Амбера» / «Ружья Авалона» import and full
cycle rendering with covers/statuses, manual cycle and collection reordering, backup restore and
TalkBack/font scaling. Then consider optional Compose instrumentation tests for the remaining flows
(timer, manual session, collection reorder, backup roundtrip) and an optional user-supplied Google
Books key (build-time only, never committed).
