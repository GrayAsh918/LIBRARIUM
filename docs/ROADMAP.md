# Development roadmap — LIBRARIUM

The goal is a working, tested app in increments. Keep the app buildable after every phase. Update this document and `PROJECT_STATE.md` as work progresses.

## Phase 0 — Tooling and project foundation

- [ ] Verify JDK, Android SDK, adb, Gradle wrapper availability.
- [ ] Create Kotlin Android app project with Jetpack Compose.
- [ ] Configure package ID `com.librarium.app` and app label LIBRARIUM.
- [ ] Configure stable plugin/dependency versions through version catalog.
- [ ] Add app theme, design tokens, navigation shell, Russian resources.
- [ ] Add provided adaptive launcher icon assets.
- [ ] Add basic unit test and verify `assembleDebug`, `testDebugUnitTest`, `lintDebug`.

Exit gate: debug APK builds and launches to a styled but minimal shell on a physical device or emulator.

## Phase 1 — Domain model and Room database

- [ ] Implement Work, Author, WorkAuthor, Edition, Series, SeriesWork, Collection, CollectionItem, ReadingRecord, ReadingSession, BookCover, ExternalReference.
- [ ] Implement enums and validation rules.
- [ ] Implement Room relations/DAOs and repositories.
- [ ] Add transaction-safe collection/series membership operations.
- [ ] Add test fixtures for a ten-work collection and shared series.
- [ ] Add domain tests for statuses, duplicates, unique work counts, and re-reading.

Exit gate: repository tests demonstrate correct Work/Series/Collection/ReadingRecord relationships.

## Phase 2 — Manual library experience

- [ ] Home screen with active reading/listening and recent completions.
- [ ] Library grid/list toggle.
- [ ] Local search, status filters, sorting.
- [ ] Manual work creation/editing.
- [ ] Work detail screen.
- [ ] Local cover import, thumbnail creation, placeholder.
- [ ] Collection create/edit/member reorder.
- [ ] Series create/edit/member reorder.

Exit gate: user can build the full “Chronicles of Amber” collection manually without network.

## Phase 3 — Reading engine

- [ ] Planned/in-progress/paused/completed/abandoned status transitions.
- [ ] E-book timer persisted in Room.
- [ ] Restore open timer after process death.
- [ ] Timer anomaly/reboot review flow.
- [ ] Manual e-book session entry/edit/delete.
- [ ] Audiobook start/completion date-only flow.
- [ ] Re-read creates a new ReadingRecord and preserves old history.
- [ ] Unit and UI tests for all primary flows.

Exit gate: e-book active time, calendar elapsed days, and audiobook dates behave exactly as specified.

## Phase 4 — Collections and series aggregation

- [ ] Unique-work progress.
- [ ] Aggregate active reading time by unique member Work.
- [ ] Completed reading-record vs unique completed-work statistics.
- [ ] Prevent duplicate member Works within a collection/series.
- [ ] Verify works can belong to multiple groupings without duplication.

Exit gate: all collection/series acceptance scenarios pass.

## Phase 5 — External catalogue integration

- [ ] Provider interface and normalized catalogue model.
- [ ] Google Books adapter.
- [ ] Open Library adapter.
- [ ] Search aggregation with partial-failure handling.
- [ ] Conservative deduplication and edition matching.
- [ ] Search result selection/edit-before-save.
- [ ] Download selected cover to local storage.
- [ ] Provider attribution/rate-limit/error UX.

Exit gate: catalogue failure never blocks the local library; manually-created works remain first-class.

## Phase 6 — Statistics

- [ ] Month/year overview.
- [ ] Completed records and unique works as separate metrics.
- [ ] Active e-book time and average time metrics.
- [ ] Calendar elapsed days.
- [ ] Monthly completion and reading-time charts.
- [ ] Author and work/series/collection detail summaries.
- [ ] Tests for date ranges, time zones, repeat reads, and empty data.

Exit gate: all displayed metrics reconcile with database fixtures.

## Phase 7 — Backup, polish, release candidate

- [ ] Versioned JSON/ZIP backup export.
- [ ] Validate archive before import.
- [ ] Safe merge and restore flows.
- [ ] Preserve cover files through export/import.
- [ ] Accessibility and font-scale pass.
- [ ] Performance pass with 2,000+ works and large session history.
- [ ] Room migration tests.
- [ ] Final lint/unit/instrumented checks where device is available.
- [ ] Release notes and APK output instructions.

Exit gate: full acceptance scenarios in `PRD.md` pass; no known data-loss issue; final report is honest about any remaining limitations.
