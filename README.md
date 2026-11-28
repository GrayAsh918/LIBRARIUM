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

## Starter assets

- `assets/icon-preview.png` — square launcher preview.
- `assets/source/librarium-icon-source.png` — original generated artwork.
- `assets/android-res/` — Android launcher resources, including adaptive icon XML and density-specific legacy PNGs.

## Package identity

Initial application ID: `com.librarium.app`. Change it before the first release if a different reverse-domain identifier is preferred.
