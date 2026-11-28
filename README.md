# LIBRARIUM

**LIBRARIUM** — personal, offline-first Android library and reading tracker.

The first release focuses on a beautiful, calm library experience and reliable reading history. It is not a social network, e-reader, audio player, or recommendation engine.

## Start here

1. Read [`docs/PRD.md`](docs/PRD.md).
2. Read [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and [`docs/DATABASE.md`](docs/DATABASE.md).
3. Follow [`docs/SETUP_WINDOWS_VSCODE.md`](docs/SETUP_WINDOWS_VSCODE.md) to prepare Android tooling.
4. Open this folder in VS Code and give Cline the implementation prompt prepared after the environment check.
5. Cline must follow [`AGENTS.md`](AGENTS.md) and [`ROADMAP.md`](docs/ROADMAP.md).

## Product decisions already made

- Android-native app using Kotlin and Jetpack Compose.
- Local-first; the personal library works without internet.
- Warm, light, editorial/bookish visual identity.
- Library first; no notes, quotes, social features, or AI recommendations in v1.
- E-books: manual reading sessions and a start/stop timer.
- Audiobooks: start and completion dates only; do not track listening duration or playback position in v1.
- Collections and literary series are separate concepts.
- One collection can contain multiple works; a work can belong to multiple collections and series.
- Re-reading is represented as a new reading record, not by overwriting previous completion history.

## Catalogue search

- **FantLab** is the primary keyless source for Russian-language works and editions. It uses the
  official API (`/search-works`, `/work/{id}/extended`, `/search-ids`), expands cycles into separate
  works, and imports Russian editions with ISBNs when available.
- A literary cycle's full composition is stored independently of the personal library. Importing one
  novel loads the available cycle, shows covers/statuses for all items, and does not add unimported
  books to the library. See [`docs/SERIES_CATALOGUE.md`](docs/SERIES_CATALOGUE.md).
- **Open Library** is the broad international source (search + covers).
- **Wikidata** (found through the official Wikipedia Search API) supplements Russian and English
  metadata: authors, publication year, ISBN/pages when present. No HTML is parsed.
- **Google Books** is kept as a best-effort keyless provider. On some networks it returns HTTP 429
  (anonymous quota 0); the UI reports it as a provider limit and other sources keep working.
- Search results are cached locally for seven days and remain visible offline. Provider errors are
  never cached as successful empty results.
- Manual book creation and editing are always available and never depend on the network.

Coverage is measured, not assumed. See [`docs/CATALOGUE_RESEARCH.md`](docs/CATALOGUE_RESEARCH.md)
and [`docs/FANTLAB_RESEARCH.md`](docs/FANTLAB_RESEARCH.md) for the source comparison and known gaps.

## Build and verify

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Starter assets

- `assets/icon-preview.png` — square launcher preview.
- `assets/source/librarium-icon-source.png` — original generated artwork.
- `assets/android-res/` — Android launcher resources, including adaptive icon XML and density-specific legacy PNGs.

## Package identity

Initial application ID: `com.librarium.app`. Change it before the first release if a different reverse-domain identifier is preferred.
