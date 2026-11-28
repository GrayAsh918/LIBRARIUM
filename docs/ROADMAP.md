# Development roadmap — LIBRARIUM

The goal is a working, tested app in increments. Keep the app buildable after every phase. Update this document and `PROJECT_STATE.md` as work progresses.

## Phase 0 — Tooling and project foundation

- [x] Verify JDK, Android SDK, adb, Gradle wrapper availability.
- [x] Create Kotlin Android app project with Jetpack Compose.
- [x] Configure package ID `com.librarium.app` and app label LIBRARIUM.
- [x] Configure stable plugin/dependency versions through version catalog.
- [x] Add app theme, design tokens, navigation shell, Russian resources.
- [x] Add provided adaptive launcher icon assets.
- [x] Add basic unit test and verify `assembleDebug`, `testDebugUnitTest`, `lintDebug`.

Exit gate: debug APK builds; launching on a physical device was not possible in this run
(no device/emulator was started).

## Phase 1 — Domain model and Room database

- [x] Implement Work, Author, WorkAuthor, Edition, Series, SeriesWork, Collection, CollectionItem, ReadingRecord, ReadingSession, BookCover, ExternalReference.
- [x] Implement enums and validation rules.
- [x] Implement Room relations/DAOs and repositories.
- [x] Add transaction-safe collection/series membership operations.
- [x] Add test fixtures for a ten-work collection and shared series. (Tests cover shared works
  across series and collections; a literal ten-work fixture is not required by any assertion.)
- [x] Add domain tests for statuses, duplicates, unique work counts, and re-reading.

Exit gate: repository tests demonstrate correct Work/Series/Collection/ReadingRecord relationships.

## Phase 2 — Manual library experience

- [x] Home screen with active reading/listening and recent completions.
- [x] Library grid/list toggle.
- [x] Local search, status filters, sorting.
- [x] Manual work creation/editing.
- [x] Work detail screen.
- [x] Local cover import, thumbnail creation, placeholder.
- [x] Collection create/edit/member reorder.
- [x] Series create/edit/member reorder.

Exit gate: user can build the full “Chronicles of Amber” collection manually without network.

## Phase 3 — Reading engine

- [x] Planned/in-progress/paused/completed/abandoned status transitions.
- [x] E-book timer persisted in Room.
- [x] Restore open timer after process death.
- [x] Timer anomaly/reboot review flow.
- [x] Manual e-book session entry/edit/delete.
- [x] Audiobook start/completion date-only flow.
- [x] Re-read creates a new ReadingRecord and preserves old history.
- [ ] Unit and UI tests for all primary flows. (Unit + Room + timer-controller tests pass; Compose
  UI tests are still pending.)

Exit gate: e-book active time, calendar elapsed days, and audiobook dates behave exactly as specified.

## Phase 4 — Collections and series aggregation

- [x] Unique-work progress.
- [x] Aggregate active reading time by unique member Work.
- [x] Completed reading-record vs unique completed-work statistics.
- [x] Prevent duplicate member Works within a collection/series.
- [x] Verify works can belong to multiple groupings without duplication.

Exit gate: all collection/series acceptance scenarios pass.

## Phase 5 — External catalogue integration

- [x] Provider interface and normalized catalogue model.
- [x] FantLab API adapter (primary Russian source; official keyless read endpoints).
- [x] Google Books adapter (best effort; keyless endpoint can return HTTP 429).
- [x] Open Library adapter.
- [x] Wikidata/Wikipedia supplemental adapter for Russian metadata.
- [x] Cycle expansion into Works + Series/SeriesWork; multiple FantLab editions imported.
- [x] Independent cycle composition (`SeriesCatalogueItem`) with full `children` order, batch
  mini-cards, local covers, partial sync states and manual refresh. Importing one novel does not add
  every cycle book to the personal library.
- [x] Provider work-ID-first identity resolution; ISBN is only a guarded hint and never overwrites
  another work's external reference.
- [x] Search aggregation with per-provider statuses, timeouts, cancellation and partial results.
- [x] Conservative deduplication and edition matching.
- [x] Seven-day search cache and offline cached results (Room v2).
- [x] Debounced search, retry and next-page loading.
- [ ] Search result selection/edit-before-save. (Results are imported, then fully editable in the
  work editor; there is no pre-save edit form inside the search screen.)
- [x] Download selected cover to local storage.
- [x] Provider attribution/rate-limit/error UX.

Exit gate: catalogue failure never blocks the local library; manually-created works remain first-class.

## Phase 6 — Statistics

- [x] Month/year overview.
- [x] Completed records and unique works as separate metrics.
- [x] Active e-book time and average time metrics.
- [x] Calendar elapsed days.
- [x] Monthly completion and reading-time charts.
- [x] Author and work/series/collection detail summaries.
- [x] Tests for date ranges, time zones, repeat reads, and empty data.

Exit gate: all displayed metrics reconcile with database fixtures.

## Phase 7 — Backup, polish, release candidate

- [x] Versioned JSON/ZIP backup export.
- [x] Backup format v2 includes cycle catalogue items, series external identity and local covers;
  v1 archives remain readable.
- [x] Validate archive before import.
- [x] Safe merge and restore flows.
- [x] Preserve cover files through export/import.
- [ ] Accessibility and font-scale pass. (Content descriptions, 48dp targets, semantic chart labels
  and sp-based typography are in place; a TalkBack/font-scale device pass is still pending.)
- [ ] Performance pass with 2,000+ works and large session history.
- [x] Room migration tests. (`CatalogueCacheMigrationTest` covers v1 → v3 and
  `SeriesCatalogueMigrationTest` covers v2 → v3 with existing Series/SeriesWork data.)
- [ ] Final lint/unit/instrumented checks where device is available. (lint/unit pass; instrumented
  checks were not run.)
- [x] Release notes and APK output instructions.

Exit gate: full acceptance scenarios in `PRD.md` pass; no known data-loss issue; final report is honest about any remaining limitations.
