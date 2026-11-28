# Implementation log

Keep this file current as implementation progresses.

## 2026-11-28 — Project definition

- Prepared PRD, architecture, database, design system, roadmap, and Windows setup guide.
- Prepared initial launcher icon assets.
- No Android source code has been generated yet.
- Next: verify local development environment, then initialize the Android project.


## 2026-11-28 — Environment audit

- JDK 21 (Temurin 21.0.12.1) present; `JAVA_HOME` unchanged.
- Android SDK at `%LOCALAPPDATA%\Android\Sdk`; platforms 34/35/36, build-tools 35/36/37.
- Gradle not installed globally. Cached wrapper distributions include 8.14 and 9.3.1.
  The project wrapper was created from the cached Gradle 8.14 distribution; wrapper scripts/JAR
  were copied from an existing local project because the `wrapper` task could not validate the
  distribution URL in this environment (the distribution itself is present and used).
- Network access to Google Maven / Maven Central / services.gradle.org is available.

## 2026-11-28 — Document conflicts and decisions

1. **DI framework.** `docs/ARCHITECTURE.md` §4 recommends a manual `AppContainer` for v1, but the
   mission explicitly requires Hilt in Phase 0 and in the stack section. Decision: use Hilt
   (KSP, no kapt). Rationale: explicit user requirement; the graph has ~25 bindings.
2. **Reading statuses and formats.** The mission text mentions `LISTENING` and `PAPER`; `PRD.md`
   §4.6/§4.8 fixes statuses to PLANNED / IN_PROGRESS / PAUSED / COMPLETED / ABANDONED and formats
   to EBOOK / AUDIO, with “Читаю/Слушаю” derived from format + IN_PROGRESS. Decision: follow the
   PRD (product source of truth). `PAPER` remains only as informational `EditionFormat`.
3. **Toolchain baseline.** `ARCHITECTURE.md` proposes AGP 9.4.0 + Gradle 9.6 + compileSdk 37.
   API 37 is not installed and must not be installed in this run; AGP 9 built-in Kotlin adds
   risk with KSP/Hilt. Decision: AGP 8.13.1 + Gradle 8.14 + Kotlin 2.2.20 + compileSdk 36.
   Details and sources in `docs/TECH_STACK.md`.
4. **Charts.** Vico was considered; a small Compose Canvas bar chart is used instead
   (`design/component/BarChart.kt`) to avoid an extra dependency. All required monthly metrics
   are rendered with accessible labels.
5. **WorkManager** is not needed in v1 (no background work). Retrofit 2.11 + OkHttp 4.12 are used
   for catalogue providers.

## 2026-11-28 — Phase 0: foundation

- Single-module Android project `com.librarium.app`, minSdk 26, compile/targetSdk 36.
- Version catalog, Hilt, KSP, Room schema export, Kotlin serialization, Compose compiler plugin.
- LIBRARIUM design tokens (canvas/surface/ink/accent…), serif/sans typography, shapes.
- Adaptive launcher icon copied from `assets/android-res`.
- Four-destination navigation shell, Russian string resources, edge-to-edge activity.
- Verified: `gradlew.bat assembleDebug` → BUILD SUCCESSFUL, APK produced.

## 2026-11-28 — Phase 1: data and domain

- Room v1 schema: works, authors, work_authors, editions, series, series_works, collections,
  collection_items, reading_records, reading_sessions, covers, external_references.
- Schema exported to `app/schemas/.../1.json`. No destructive migrations; migrations array is
  empty because the initial schema is version 1.
- UUID string IDs, foreign keys with cascades, indexes on relation columns and dates.
- Single unfinished record per work: nullable unique `activeKey` (= workId while
  PLANNED/IN_PROGRESS/PAUSED, NULL when terminal).
- Single open timer globally: nullable unique `openTimerKey` (= "GLOBAL").
- Domain models, repository interfaces, pure rules (`ReadingRules`, `TimerRules`,
  `LibraryStatisticsCalculator`, `LibraryFiltering`).
- Repositories join one Room snapshot (`LibraryDataStore`) so library, detail and statistics
  views cannot disagree.
- Transactional writes via `withTransaction`. Insert paths use `@Insert(ABORT)` and update paths
  `@Update` (not `@Upsert`) so unique invariants fail instead of silently rewriting rows.
- Covers: import/download → sampled decode → 1200px medium + 360px thumbnail JPEG in
  app-internal `files/covers`; DB stores relative paths, dimensions, SHA-256. URLs are metadata.

## 2026-11-28 — Phase 2/3/4: library, reading engine, groupings

- Home: greeting/date, active e-book and audiobook cards, running-timer banner, month summary,
  recently completed, empty state.
- Library: works/series/collections tabs, cover grid and compact list, local search across
  title/subtitle/author/series/collection, status filters, locale-aware sorting, stable keys.
- Work editor: manual creation/editing, authors, type, optional metadata, SAF image picker,
  local thumbnail; works offline.
- Work detail: hero, reading actions, history with delete, memberships with add dialogs,
  aggregate active time, inclusive calendar duration, metadata, description.
- Reading engine: status transitions, date pickers, re-read via new record, persisted OPEN timer,
  one-second UI tick without DB writes, reboot/clock anomaly confirmation, manual sessions with
  chosen date, duration edit/delete, audiobook date-only flow.
- Series/collection screens: create/edit with cover, ordered members, add/remove, move up/down,
  completion marking, unique-work progress, aggregate time, delete without deleting works.

## 2026-11-28 — Phase 5: catalogue integration

- `BookCatalogueProvider` contract with independent adapters:
  - Google Books (`books/v1/volumes`, no API key) — title, subtitle, authors, description,
    year, language, page count, publisher, ISBN-10/13, thumbnail.
  - Open Library (`search.json` + Covers API, no key) — title, authors, year, ISBN, cover id.
- Aggregator runs both providers concurrently, returns partial results when one fails, reports
  failed providers in the UI, and de-duplicates conservatively by ISBN or normalized
  title+author+year. Distinct editions are kept.
- Selecting a result downloads the cover bytes (8 MB cap, HTTPS), re-encodes via CoverStorage to a
  local file, then creates a canonical Work. Catalogue failures never block manual creation.
- Attribution text is shown in search and settings.

## 2026-11-28 — Phase 6: statistics

- Unique completed works vs completed reading records, completed this month/year, total active
  e-book time, average active time per completed e-book record, average inclusive calendar days.
- Monthly completion and reading-time charts (12 months, Compose Canvas, accessible summary).
- Top authors by completed works, format breakdown, series/collection progress and aggregate time.
- Empty state and “—” placeholders instead of invented numbers.

## 2026-11-28 — Phase 7: backup and polish

- Versioned ZIP backup: `manifest.json`, `data.json`, `covers/...`.
  - `manifest.json` carries format version, creation time, app version, per-table counts and
    SHA-256 of `data.json`.
  - Import validates ZIP entry paths (no traversal), entry size limits, checksum, schema version
    and counts before touching the library; cover bytes must decode as images.
  - MERGE remaps conflicting IDs (UUIDs), reuses identical covers by SHA-256 and never overwrites
    existing rows. REPLACE clears the library only after a separate destructive confirmation.
  - Open timers are not restored (they would be phantom sessions); the number is reported.
  - A failed import leaves the previous library intact and removes newly written cover files.
- SAF document pickers for export/import; preview dialog before merge/replace.
- Accessibility: content descriptions for covers and icons, semantic chart description,
  48dp touch targets, system font scaling via sp() and Material defaults.
- Known limitation: editing a manually entered session changes its duration but not its date;
  the user can delete and re-add for a different date.
- Known limitation: series/collection cover is stored and shown on the detail screen, but the
  library tab rows currently show the designed placeholder for group cards.

## 2026-11-28 — Tests

JVM tests (`app/src/test`), all executed with Robolectric where Room is required:

- `ReadingRulesTest` — allowed/forbidden transitions, inclusive calendar days, invalid ranges.
- `TimerRulesTest` — monotonic timing, reboot, clock jump, missing marker, tolerance.
- `LibraryStatisticsCalculatorTest` — re-reads vs unique works, open sessions excluded,
  audiobook time, group progress, invalid dates, empty library.
- `LibraryFilteringTest` — search by title/author/series/collection, status filter, sorting.
- `LibrariumDatabaseTest` — work in multiple series/collections without duplication, author
  order, collection unique membership, ordering.
- `ReadingRecordsDatabaseTest` — single active record, re-read, cascades, single OPEN timer,
  session aggregation.
- `ReadingTimerControllerTest` — persisted open timer, restore after “process death”, stop,
  reboot confirmation, second timer rejection, manual session, completion, invalid durations,
  completion-before-start rejection.
- `BackupZipperTest` — archive roundtrip with covers, checksum tamper, unsupported version.

Instrumentation/UI tests are not included yet; no device/emulator was started in this run.

## 2026-11-28 — Verification and remaining work

- `gradlew.bat assembleDebug` — BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`.
- `gradlew.bat testDebugUnitTest` — BUILD SUCCESSFUL (44 tests).
- `gradlew.bat lintDebug` — BUILD SUCCESSFUL after fixing `local.properties`, backup rules and
  a `LocalResources` usage; remaining warnings are non-blocking (mostly unused string resources
  kept for future screens).
- Not implemented / next steps:
  - Compose UI/instrumentation tests for add-work, timer, manual session and collection flows.
  - Editing the date of an existing manual session (duration only today).
  - Series/collection covers on library cards.
  - Optional DataStore-persisted grid/list preference (currently screen state).
  - Domain “use case” wrapper classes are not introduced: ViewModels depend on repository
    interfaces, and all business rules live in pure `domain` objects (ReadingRules, TimerRules,
    LibraryStatisticsCalculator, LibraryFiltering). This keeps the graph small; add wrappers only
    when a real orchestration need appears.
  - KSP/Room must be re-run after schema changes; add explicit migrations when version 2 appears.


## 2026-11-28 — Catalogue reliability, Russian coverage and work type fix

### Audit result

- Google Books keyless queries returned HTTP 429 `RESOURCE_EXHAUSTED` with
  `quota_limit_value: "0"` for the anonymous project. The URL, Retrofit setup, UTF-8 query
  encoding and INTERNET permission were correct; the provider itself refuses keyless traffic on
  the tested network.
- Open Library returned 200 and good English results, but 0 documents for several Russian titles
  and occasional 30+ second responses.
- The old UI showed `catalog_all_failed` whenever results were empty and any provider failed,
  so a valid empty Open Library answer plus the Google 429 produced «Источники недоступны».
- There was no cache, debounce, pagination, per-provider timeout or provider status.
- `WorkEditScreen` attached `Modifier.clickable` to a read-only `OutlinedTextField`; the field
  consumed pointer input, so the work-type menu never opened.

Full evidence and the source comparison table: `docs/CATALOGUE_RESEARCH.md`.

### Changes

- New provider contract `BookSearchProvider` with typed outcomes
  (`SUCCESS/EMPTY/UNAVAILABLE/RATE_LIMITED/TIMEOUT`), independent timeouts and cancellation.
- `OpenLibraryProvider` rewritten with `Response<T>`, page support, error mapping and sources.
- `WikidataProvider` added: Wikipedia Search API only discovers Wikidata items; metadata comes from
  Wikidata claims (CC0). P31 filtering excludes films/series/people; title relevance ordering.
- `GoogleBooksProvider` kept as best effort; 429 is a provider state, never a global failure.
- `SearchCoordinator` runs providers concurrently, emits partial snapshots, retries only transient
  failures once, and cancels in-flight work with the collector.
- `SearchResultDeduplicator` merges only equal ISBN or title+primary author+year; keeps different
  editions; unions source identifiers; never fills known values with blanks.
- Room schema v2 adds `catalogue_cache` with a 7-day freshness window and a real v1→v2 migration.
- Import creates Work + Edition + ExternalReference transactionally; duplicate ISBN import reuses
  the existing work/edition.
- Catalogue UI: debounce, explicit retry, next-page button, compact provider statuses, cached and
  offline notes, partial-result note; all-source failure is shown only without results/cache.
- Work types extended: NOVEL, NOVELLA, SHORT_STORY, STORY_COLLECTION, NOVELETTE, NOVELETTA, POEM,
  PLAY, ESSAY, NON_FICTION, POETRY, OTHER. Selector is an `OutlinedButton` + `DropdownMenu`
  (`WorkTypeSelector`), usable by touch and TalkBack. Unknown legacy values fall back to OTHER.
- New strings are in `res/values/strings.xml`; no hard-coded user-facing text added.

### Real HTTP checks (development PC, not a device)

The app's Kotlin providers were run against live endpoints for eight control queries. Results:
Open Library 15/5/20/20/4 documents for the working queries, Wikidata 1–3 literature items,
Google Books `RATE_LIMITED` for every query. RU/EN books are found; «Страж» А. Пехова is absent
from all keyless sources. Raw output: `app/build/audit/live-results.txt` (generated, not committed).

### Verification observed

- `.\gradlew.bat testDebugUnitTest` — BUILD SUCCESSFUL, 86 JVM tests, 0 failures (18 suites).
- `.\gradlew.bat lintDebug` — BUILD SUCCESSFUL.
- `.\gradlew.bat assembleDebug` — BUILD SUCCESSFUL.
- No device/emulator was connected, so instrumentation tests and on-device checks were not run.
  This is recorded as a blocker, not claimed as passed.

### Remaining limitations

- Google Books keyless 429; no key added.
- Wikidata has no covers and often no ISBN for Russian books.
- Some modern Russian books are missing from keyless sources; manual add stays first-class.
- No device verification; no Compose instrumentation suite.


## 2026-11-28 — FantLab integration (Russian catalogue priority)

### Official API research

- Repository: <https://github.com/FantLab/FantLab-API>. Base URL: `https://api.fantlab.ru`,
  version v0.9 test mode.
- Public read/search endpoints need **no API key and no OAuth**. `/login` + `X-Session` are for
  user actions only and were not used.
- Used endpoints: `GET /search-works?q=...&page=...&onlymatches=0` and
  `GET /work/{id}/extended`.
- Editions come from `editions_blocks` (`edition_id`, `isbn`, `publisher`, `year`, `pages`,
  `lang_code`); work images from `image`/`image_preview`. No separate edition calls were made.
- No numeric rate limit is documented; the client is bounded to one search + up to 4 extended
  cards, and 2 child cards for a cycle. Results use the existing seven-day cache.
- Detailed evidence and the complete control-query table: `docs/FANTLAB_RESEARCH.md`.

### Control results

- «Страж» А. Пехова: found (id 197819), 7 editions, 6 Russian, 5 with ISBN, cover HTTP 200.
- «Хроники Амбера»: cycle id 72, 224 editions, 156 Russian, 121 with ISBN; expanded to separate
  novels with Series/SeriesWork.
- «Девять принцев Амбера», «Лабиринт отражений», «Понедельник начинается в субботу»,
  «Пикник на обочине», «Трудно быть богом», «Мастер и Маргарита»: found with Russian editions.
- Dune, The Stand, The Name of the Wind, The Lord of the Rings, The Left Hand of Darkness:
  found with Russian titles/editions.

### Changes

- `FantLabProvider`: independent provider, HTTP mapping, bounded extended-card loading, cycle
  expansion, Russian/English work-type mapping, optional fields tolerated, image URL normalization.
- FantLab DTOs/mapper: handle numeric-or-string IDs, `parents.cycles` array-of-array shape,
  bb/HTML cleanup, ISBN normalization (hyphenated multi-ISBN strings), type filtering.
- `CatalogueBook` extended with `originalTitle`, `altTitles`, `workType`, `editions`,
  `seriesTitle`, `seriesExternalId`, `seriesPosition`; editions have their own model.
- Deduplication now merges different ISBNs of the same Work into one card and preserves every
  edition; different authors/titles/years are not merged. Russian title wins when titles are
  otherwise equal.
- Import creates Work + all available Editions + ExternalReference rows for work and edition IDs,
  plus Series/SeriesWork for FantLab parent cycles; repeated imports are idempotent. Existing Works
  from Open Library are reused by ISBN or title/original-title matching.
- UI shows original title, work type, series and edition count; FantLab status/provider label added.
  Provider order: FantLab, Open Library, Wikidata, Google Books.
- No Room schema change was needed; `CatalogueCache` payload is backward-compatible because new
  fields have defaults.

### Verification observed

- `.\gradlew.bat cleanTestDebugUnitTest testDebugUnitTest` — BUILD SUCCESSFUL, 102 tests,
  0 failures (21 suites).
- `.\gradlew.bat lintDebug` — BUILD SUCCESSFUL, 0 errors (94 warnings).
- `.\gradlew.bat assembleDebug` — BUILD SUCCESSFUL.
- Real HTTP checks were run with the Kotlin provider; no device/emulator was connected, so
  on-device and instrumentation checks were not run. This is not claimed as a device pass.

### Remaining limitations

- FantLab v0.9 may change response fields.
- Cycle child editions are fetched only for the first two novels to limit requests; other child
  Works import without Edition and can be searched individually.
- Original title is displayed/used for merging but not persisted as a separate Work column.
- FantLab does not always provide a work cover; placeholder is used.
- Google Books keyless remains HTTP 429 on the tested network.


## 2026-11-28 — Full cycle catalogue, import identity and covers

### Scope

- New Room v3 `series_catalogue_items` table with provider work ID, position, original/alternative
  titles, authors, year, source preview URL, local cover link, nullable Work link, item status and
  timestamps. `Series` gained provider/external cycle ID and sync status/timestamps.
- Explicit `2 → 3` migration; exported `3.json`; migration test from a real v2 database preserves
  old Series, SeriesWork and Work rows.
- Import identity fixed: provider work ID first, then normalized title/alt title + author, then ISBN
  only with a same-title/same-author check. Conflicting ISBNs and edition/work references are
  skipped and logged; references are never overwritten.
- FantLab cycle composition is now independent of the personal library. Import schedules a
  background synchronization; `SeriesCatalogueSynchronizer` reads all `children` in source order,
  calls official `/search-ids` in ≤200-ID batches for metadata/covers, links existing Works by
  `work:<id>`, and downloads local preview covers with concurrency 3.
- Partial status model: NOT_LOADED, LOADING, COMPLETE, PARTIAL, FAILED. Cycle/child/cover failures
  do not roll back the main import; old items survive partial refreshes; cancellation propagates.
- Series UI rewritten: cover, position, title, original title, authors, year, library/reading
  statuses, progress, sync state, refresh action, details/add dialog. Collections keep their
  existing separate model and flows.
- Backup format v2 includes SeriesCatalogueItem rows and series external identity; v1 backups remain
  readable; cover files and Work/series links are restored.
- New tests: identity/ISBN conflict cases, cycle sync/partial/failure/cancellation, local cover
  download, series UI mapping, item linking, multiple works sharing one cycle, backup codec/restore,
  and v2→v3 migration.

### Real FantLab checks

- Cycle 72 «Хроники Амбера»: 32 children, 25 literary items; 14 available preview covers.
  `children` order is preserved; `search-ids` returned all 25 cards.
- Queries verified SUCCESS: «Девять принцев Амбера» (`work:18`), «Ружья Авалона» (`work:22`),
  «Страж Алексей Пехов» (`work:197819`, `series:204782`), «Понедельник начинается в субботу»
  (`work:560`, `series:38045`), «Дюна» (`work:4325`, `series:17877`/`series:4324`).
- No key/OAuth used; API v0.9 test mode and undocumented rate limit remain known constraints.

### Verification

- `.\gradlew.bat cleanTestDebugUnitTest testDebugUnitTest` — 119 tests, 0 failures across 25
  suites.
- `.\gradlew.bat lintDebug` — 0 errors, 95 warnings.
- `.\gradlew.bat assembleDebug` — BUILD SUCCESSFUL.
- No Android device/emulator was connected; instrumentation/on-device verification is explicitly
  not claimed.

