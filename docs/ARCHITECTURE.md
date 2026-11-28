# Architecture — LIBRARIUM

Version: 1.0  
Date: 2026-11-28

## 1. Architectural goals

- Keep the Android app native and straightforward to maintain.
- Make local data the single source of truth.
- Isolate external book catalogues behind provider interfaces.
- Keep business rules testable without Android UI dependencies.
- Preserve reading history and collection/series relationships.
- Avoid excessive Gradle modules and premature abstractions in v1.

## 2. Technology baseline

The environment baseline for the initial project is documented in `SETUP_WINDOWS_VSCODE.md`. At project creation, verify compatibility against official release notes and pin stable versions in `gradle/libs.versions.toml`.

Proposed baseline as of 2026-11-28:
- Android Gradle Plugin 9.4.0.
- Gradle Wrapper 9.6.0.
- JDK 17 or a newer JDK explicitly supported by the selected Gradle/AGP pair; JDK 17 is the conservative baseline.
- Android compile/target API 37, min API 26 (confirm installed SDK and phone compatibility).
- Kotlin through AGP 9 built-in Kotlin support; AGP 9.0–9.5 provides Kotlin Gradle Plugin 2.2.10 by default. For the AGP 9.4.0 baseline, use Kotlin/Compose compiler plugin 2.2.10 unless the compatibility matrix is re-verified and a deliberate newer Kotlin version is selected. Do not also apply `org.jetbrains.kotlin.android` when built-in Kotlin is enabled.
- Compose Compiler Gradle plugin version must match the effective Kotlin version.
- Stable Compose BOM `2026.11.01` at the date of this document.

Important: AGP 9 uses built-in Kotlin by default. Avoid mixing this with the legacy `org.jetbrains.kotlin.android` plugin. If a required plugin forces a different setup, document the incompatibility and use the smallest justified compatibility change.

## 3. High-level layers

```text
Compose UI
  -> ViewModel (StateFlow<UiState>, UI events)
    -> Domain use cases / domain rules
      -> Repository interfaces
        -> Data repositories
          -> Room DAOs / SQLite
          -> Local cover-file store
          -> Remote catalogue adapters (network only)
```

### Presentation

- Jetpack Compose screens and reusable design-system components.
- ViewModels expose immutable `StateFlow` UI state and accept explicit UI events.
- Screens do not query Room directly and do not call HTTP clients directly.
- Navigation is typed or route-safe; avoid passing whole entities through navigation. Pass IDs and load data through repositories.

### Domain

Contains plain Kotlin models and use cases, for example:
- `AddWorkUseCase`
- `CreateCollectionUseCase`
- `AddWorkToCollectionUseCase`
- `ReorderCollectionItemsUseCase`
- `CreateSeriesUseCase`
- `StartReadingRecordUseCase`
- `PauseReadingRecordUseCase`
- `CompleteReadingRecordUseCase`
- `StartReadingTimerUseCase`
- `StopReadingTimerUseCase`
- `AddManualReadingSessionUseCase`
- `GetLibraryStatisticsUseCase`
- `GetCollectionStatisticsUseCase`
- `SearchCatalogueUseCase`
- `ExportLibraryBackupUseCase`
- `ImportLibraryBackupUseCase`

Keep calculation functions pure where possible.

### Data

- Room DAOs and entities.
- Repository implementations mapping database entities to domain models.
- `CoverStorage` for copying, resizing, hashing, and deleting app-owned cover files safely.
- `BookCatalogueProvider` interface with separate Google Books and Open Library adapters.
- Search aggregator runs providers independently, handles partial failures, normalizes fields, and de-duplicates cautiously.
- Backup import/export services.

## 4. Suggested package structure

Use one Android app module initially. Feature packages organize code without introducing a multi-module Gradle build prematurely.

```text
app/src/main/java/com/librarium/app/
  LibrariumApplication.kt
  MainActivity.kt
  AppContainer.kt
  navigation/
  core/
    common/
    database/
    datastore/
    images/
    time/
    backup/
    network/
  data/
    local/
    remote/
    repository/
    mapper/
  domain/
    model/
    repository/
    usecase/
    statistics/
  design/
    color/
    typography/
    component/
    theme/
  feature/
    home/
    library/
    bookdetail/
    bookedit/
    catalogsearch/
    collections/
    series/
    reading/
    statistics/
    settings/
  util/
```

Manual dependency injection through `AppContainer` is sufficient in v1. Introduce Hilt only if the graph grows enough to justify the extra build/plugin complexity.

## 5. State and data flow

- Room is the source of truth for saved library state.
- UI observes Flows from repositories/DAOs.
- Search results are transient until the user selects a result; selection is saved as local data.
- Remote catalogue errors must never break browsing or editing the local library.
- Derived statistics are calculated from records and sessions; do not persist duplicate aggregate counters as independent truth.
- Cache derived results only if performance measurements later justify it.

## 6. Timer design

- The timer is a persisted open `ReadingSession`, not a counter that only exists in a Composable/ViewModel.
- Starting a timer performs a Room transaction: confirm there is no other open timer, verify the record is an active EBOOK record, insert an OPEN session.
- Persist UTC wall-clock start, local date, zone ID, and a monotonic elapsedRealtime value/boot marker where feasible.
- UI displays elapsed time as a calculation from start and current time; it does not write a database row every second.
- Stopping the timer atomically closes the open session and stores duration seconds.
- On relaunch, query the open session and restore the timer state.
- If boot marker differs or wall-clock and monotonic values indicate an anomaly, mark the timer for user review/correction. Never fabricate a duration.
- Exactly one global open timer is allowed in v1.

## 7. Time model

- Absolute event moments: UTC epoch milliseconds or `Instant` semantics.
- Calendar dates: ISO `YYYY-MM-DD` plus an IANA `ZoneId` captured at the time of the event.
- A reading record stores start and completion instants plus their corresponding local dates/time-zone IDs.
- A manually entered session stores the chosen local calendar date, zone ID, duration seconds, and entry mode. A manual entry need not invent a precise start time.
- Calendar elapsed days use inclusive local dates: `ChronoUnit.DAYS.between(startDate, completionDate) + 1`.
- Active e-book time sums completed sessions only. An OPEN session is never silently included in completed totals.

## 8. Catalogue integration

Define a provider contract similar to:

```kotlin
interface BookCatalogueProvider {
    val providerId: String
    suspend fun search(query: CatalogueQuery): Result<List<CatalogueBook>>
    suspend fun getByIsbn(isbn: String): Result<CatalogueBook?>
}
```

The actual implementation may adjust the API to avoid over-generalization. The important rule is provider independence.

Search aggregator behavior:
1. Normalize query whitespace and ISBN.
2. Call enabled providers independently (concurrently where appropriate).
3. Apply timeout and cancellation.
4. Return partial results even when one provider fails.
5. Normalize author/title/year/language/ISBN/cover metadata.
6. De-duplicate only when identifiers strongly match (ISBN, provider ID, or conservative title+author match). Keep distinct editions when edition data differs.
7. Cache transient search results briefly if useful; do not treat remote cache as the user's library.
8. On selection, create or match a canonical Work cautiously, create an Edition when appropriate, download selected cover, and persist local references.

Do not assume Google Books or Open Library has every Russian translation/edition. Manual creation/editing is a first-class path.

## 9. Cover storage

- Store cover files under app-internal storage; database stores relative path, dimensions, and optional checksum.
- Keep one normalized medium-size cover plus a thumbnail suitable for grids; avoid repeatedly decoding original high-resolution source images.
- Use content-based file names (UUID or hash) and safe atomic copy/write.
- Never store an external URL as the only cover representation.
- Deleting a Work/Collection must not delete shared files still referenced elsewhere. Use reference checks or a managed cover table.
- Show a neutral placeholder when no cover exists.

## 10. Backup

Versioned archive structure:

```text
librarium-backup.zip
  manifest.json
  data/
    works.json
    authors.json
    series.json
    series-works.json
    collections.json
    collection-items.json
    editions.json
    reading-records.json
    reading-sessions.json
    covers.json
    external-references.json
  covers/
    <cover-id>.webp
```

Exact serialization can be consolidated into one JSON file if that makes migration safer. The required properties are schema versioning, integrity validation, relative cover paths, and no machine-specific absolute paths.

Import process: inspect archive -> validate size/schema/checksums -> show summary -> explicit user confirmation -> import in transaction/staged process -> verify relationships -> commit -> cleanup temp files. A failed import must leave the existing library intact.

## 11. Error handling and observability

- Use typed domain/data errors or sealed results; do not swallow exceptions.
- User-visible messages must be understandable and actionable.
- Log diagnostic details locally without logging book contents unnecessarily.
- No analytics/telemetry upload in v1.
- Never log API keys or personal data.

## 12. Testing strategy

Unit tests:
- Calendar-day inclusive calculation.
- Active-time aggregation.
- Unique-work vs completed-record counts.
- Collection/series progress with duplicate membership protection.
- Re-read behavior.
- Reading status transition rules.
- Timer open/close/recovery and impossible-duration handling.
- Catalogue deduplication and partial-provider failure.
- Backup schema validation.

Database tests:
- Relations and ordering.
- Unique constraints.
- Transactional membership edits.
- No destructive migration.

UI tests:
- Add manual work.
- Start/stop timer.
- Manual session entry.
- Complete a work.
- Add works to collection and reorder.
- Audiobook date-only flow.
- Empty/offline library states.

## 13. Architecture decision records

Create `docs/decisions/` only when a decision needs a durable rationale. Initial decisions:
- Native Kotlin/Compose rather than cross-platform framework.
- Single app module, feature packages.
- Room as source of truth.
- Canonical Work distinct from Series, Collection, and Edition.
- ReadingRecord models each reading attempt.
- Timer session persisted as an OPEN database row.
- External metadata providers are adapters; manual entry is always supported.
