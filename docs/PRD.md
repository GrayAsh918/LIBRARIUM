# Product Requirements Document — LIBRARIUM

Version: 1.0  
Date: 2026-11-28  
Platform: Android smartphone  
Primary language: Russian  
Product mode: personal, offline-first

## 1. Product vision

LIBRARIUM is a beautiful personal digital library for tracking books, series, collections, and reading history. The user should be able to add a book in seconds, see what is currently being read or listened to, finish an individual work inside a multi-book collection, and later understand how long each book and an entire series took.

The product should feel like a modern, carefully designed book catalogue or reading journal—not a corporate dashboard, social network, or gamified habit tracker.

## 2. Target user and primary scenario

The primary user reads electronic books and listens to audiobooks. A typical scenario:

- The user owns one EPUB/PDF compilation containing all ten novels of Roger Zelazny's *Chronicles of Amber*.
- The user creates a collection named “Хроники Амбера” and adds its ten individual works in reading order.
- The collection can optionally be linked to a literary series also named “Хроники Амбера”.
- The user starts and completes each individual work separately.
- For an e-book, the user can run a timer or manually add a reading session.
- For an audiobook, the user records start and completion dates only.
- The collection and series screens show progress and aggregate reading statistics without creating duplicate works.

## 3. Product principles

1. **Fast capture:** manual book creation must be possible without internet and without mandatory external metadata.
2. **Offline-first:** local library, cover images, reading records, sessions, and statistics work with no network.
3. **Canonical works:** a literary work is stored once even if it appears in multiple editions, series, or collections.
4. **History is append-preserving:** re-reading creates a new reading record; it never overwrites an earlier completed record.
5. **Explicit time semantics:** active reading time and calendar elapsed time are distinct metrics.
6. **No fake precision:** audiobook listening duration is not estimated or inferred in v1.
7. **Calm visual design:** readable typography, generous spacing, clear covers, restrained motion, and no clutter.

## 4. In scope for v1

### 4.1 Library and navigation

Four primary destinations:
- Home
- Library
- Statistics
- Settings

The app has a prominent add action available from Home and Library.

Library supports:
- Cover grid and compact list views.
- Local search by title, subtitle, author, series, and collection name.
- Filters: All, Planned, Reading, Listening, Paused, Completed, Abandoned.
- Sorting by title, author, date added, start date, completion date, and last activity.
- Empty, loading, and error states.

### 4.2 Book creation and editing

A work can be created manually with only a title. Other metadata is optional:
- Title and subtitle.
- One or more authors.
- Description.
- Original/publication year when known.
- Language.
- Work type: novel, novella, short story, short-story collection, novelette, novelletta, poem,
  play, essay, non-fiction, poetry, other. The selector is always available on create and edit.
- Page count when known.
- Genre/tags may be deferred; do not build a complex taxonomy in v1.
- User-selected cover image.

All metadata remains editable after import. A failed remote search must never prevent manual creation.

### 4.3 External catalogue search

Search providers are independent adapters behind a single search aggregator:
- FantLab API (primary keyless source for Russian-language works and editions, including
  `/search-works` and `/work/{id}/extended`; cycles are expanded into separate Works).
- Open Library Search API and Covers API (broad international source).
- Wikidata, discovered through the official Wikipedia Search API, as a supplemental Russian/English
  metadata source (CC0 claims; no HTML parsing).
- Google Books API, best effort without a key. It may return HTTP 429 on some networks; this must be
  shown as a provider limit and must never block the other providers.

Requirements:
- Query by title and/or author; support ISBN when user enters one.
- Provider failure must not block results from another provider; show per-provider status.
- Normalize provider results into one UI model.
- De-duplicate cautiously; never merge records solely because their titles look similar. Different
  ISBNs/publication years remain distinct editions; preserve all provider identifiers.
- Cache normalized results for about seven days and show them offline; never cache a provider error
  as a successful empty result.
- Show source/provider information where useful.
- User chooses a result before it is added to the library.
- Imported fields remain editable.
- Selected cover is downloaded and stored locally; external URL is not the permanent source of the app's cover display.
- Respect API rate limits, attribution requirements, and terms. No website scraping.
- Do not require developer API keys in v1 unless the official provider API requires one; if a key becomes necessary, do not hard-code it.

### 4.4 Literary series

A series is an ordered relationship between canonical works. A work may belong to more than one series. The same work must not be duplicated just because it is linked to another series.

Series supports:
- Name, optional description, optional cover.
- Ordered member works.
- Optional sequence label/order (allow values such as 1, 2, 2.5, 3 or a free-form display label).
- Progress by unique member works completed at least once.
- Aggregate reading statistics derived from reading records of member works.
- A provider-backed catalogue composition (FantLab) that can contain works not yet added to the
  personal library. These catalogue items are not Works and must not be counted as completed,
  read, owned, or automatically added. A catalogue item can later be linked to a real Work.
- Composition sync states and a manual refresh. A failed or partial sync must not remove already
  stored items and must never roll back a successful book import.

### 4.5 Collections and compilations

A collection is a user-defined container/grouping, such as a single EPUB/PDF compilation containing ten novels. It is not the same as a literary series.

Collection supports:
- Name, optional author/editor, description, cover, optional publication metadata.
- Ordered list of existing works.
- Add an existing work or create a missing work inline.
- Reorder and remove membership without deleting the underlying work.
- Optional association with one or more literary series is deferred; the user can view the series separately.
- Progress based on distinct Work IDs, so duplicate membership cannot inflate totals.
- Aggregate active reading time based on the member works' reading records.

A collection itself is not counted as an additional completed book. The individual works are the counted reading units.

### 4.6 Reading records and status

A reading record represents one attempt/passage through a work. A user can have multiple completed records for the same work over time (re-reading), but only one non-terminal active/planned record per work at a time.

Formats in v1:
- EBOOK
- AUDIO

Statuses in v1:
- PLANNED
- IN_PROGRESS
- PAUSED
- COMPLETED
- ABANDONED

UI labels are localized in Russian. “Reading” and “Listening” are derived from format + IN_PROGRESS rather than duplicated status values.

Core actions:
- Add to planned.
- Start reading/listening.
- Pause.
- Resume.
- Complete with an editable completion date.
- Abandon.
- Correct dates and status when the user made a mistake.
- Start a new record for a re-read.

### 4.7 E-book reading sessions

E-book records support two session entry methods:
1. Timer: Start / Stop.
2. Manual entry: choose local date and enter duration.

Rules:
- Only one active timer can run globally at a time.
- A timer belongs to one EBOOK ReadingRecord.
- Timer state survives process death and app relaunch.
- On normal stop, save one completed session.
- If a timer appears to have crossed a device reboot or suspicious clock change, ask the user to confirm/correct duration instead of silently trusting an implausible value.
- Manual entries can be added or edited retroactively.
- Duration is stored in integer seconds.
- Do not infer e-book time from screen-on time or reader-app integrations.

### 4.8 Audiobooks

Audiobook records support:
- Start date.
- Completion date.
- Status.

Do not track listening time, playback position, speed, chapter, or player integration in v1. Do not invent estimated listening duration.

### 4.9 Time and statistics definitions

**Active e-book time:** sum of completed e-book ReadingSession durations for the selected ReadingRecord or aggregate scope.

**Calendar elapsed days:** inclusive number of local calendar dates from the reading record's start date through its completion date. If start and completion occur on the same local date, the result is 1 day. Store the relevant IANA time-zone ID and local date context so travel/time-zone changes do not silently move historic dates.

**Completed reading records:** count of completed passages, including re-reads.

**Unique works completed:** count of distinct Work IDs with at least one completed reading record.

Statistics must label these two measures distinctly. Collection/series progress uses unique works; reading-history counts can include re-reads.

Statistics v1:
- Unique works completed.
- Completed reading records.
- Completed books this month and year.
- Total active e-book time.
- Average active e-book time per completed e-book record (show “—” when no data).
- Average calendar days per completed record when valid dates exist.
- Monthly completion chart.
- Reading time by month.
- Top authors by completed works (distinct works in a selected period).
- Per-work, per-series, and per-collection summaries.

Do not present correlation/causation claims. No reading goals, achievements, or social comparison in v1.

### 4.10 Data safety and backup

- All app-owned data stored locally in Room/SQLite.
- Covers stored as local files with database metadata.
- Export a versioned ZIP backup containing JSON manifest/data and cover assets.
- Import validates the archive and schema before changing the current library.
- Support merge and full restore as clearly distinguished operations; default to a safe preview/confirmation.
- Never use destructive Room migrations for user data.

## 5. Out of scope for v1

- User accounts, cloud sync, subscription, social network, followers, public reviews.
- Built-in EPUB/PDF reader or audiobook player.
- Listening-duration or playback-position tracking.
- Quotes, annotations, notes, highlights, review editor.
- AI recommendations, semantic search, AI assistant.
- Gamification, streaks, badges, points.
- Wear OS app, iOS app, desktop app.
- Automatic import from third-party reading apps.

## 6. Non-functional requirements

- Android-native Kotlin + Jetpack Compose.
- `minSdk` target should be chosen conservatively (initial proposal API 26); `compileSdk`/`targetSdk` follow the selected current stable SDK baseline.
- Offline library browse/add/edit and statistics.
- No account/login required.
- UI remains responsive with at least 2,000 works and thousands of session records.
- Cover loading must be thumbnail-based and memory-safe.
- All user-facing strings are in Android string resources; first locale is Russian.
- Support light theme as primary; architecture allows dark theme later.
- Screen-reader labels, suitable contrast, minimum touch targets, and font scaling.
- Unit tests for core calculations and repository/domain rules; Room DAO tests; Compose UI tests for essential flows.

## 7. Acceptance scenarios

1. Create a collection “Хроники Амбера”.
2. Add ten individual Work records in order, either by selecting catalogue results or creating them manually.
3. Mark the collection cover and add a local cover file.
4. Start an e-book record for “Девять принцев Амбера”, use timer, stop, and see duration in the record.
5. Add a second session manually for the next local date; total active time is the sum of both sessions.
6. Complete the work; calendar elapsed days are inclusive and shown separately from active time.
7. Start the next work in the same collection; collection progress changes from 1/10 to 2/10 after completion, with no collection itself counted as an extra book.
8. Start an audiobook for another work; record dates, but no listening-duration field appears.
9. Add the same Work to both a series and a collection; the library still contains one canonical Work.
10. Re-read a completed work; a new ReadingRecord is created and old dates/sessions remain unchanged.
11. Turn off internet; the library, covers, history, and statistics still work.
12. Export backup, clear app data in a test environment, restore backup, and verify works, memberships, sessions, and cover files.
