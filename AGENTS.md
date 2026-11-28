# Instructions for AI coding agents

You are implementing LIBRARIUM, a Kotlin / Jetpack Compose Android application. Treat the documents in `docs/` as the product and architecture source of truth.

## Non-negotiable rules

1. Read `README.md`, all files in `docs/`, and `.clinerules/project-rules.md` before editing code.
2. Work in small, verifiable phases. Keep the project buildable after every phase.
3. Do not silently change product decisions, architecture, package identity, database semantics, or scope. Record proposed changes in `IMPLEMENTATION_LOG.md` and explain why.
4. Do not add social, cloud sync, subscriptions, AI features, an e-reader, an audio player, quotes, notes, or achievements to v1.
5. The library must remain usable offline. Remote catalog search is an optional enrichment feature, never a dependency for creating or viewing a book.
6. Never use network image URLs as the only stored cover. Download/import and store a local cover copy after explicit selection; show a local placeholder if unavailable.
7. Do not scrape websites. Use documented APIs and respect provider attribution, rate limits, and terms.
8. Never store secrets, API keys, personal data, or machine-specific paths in source control.
9. Do not use alpha, beta, RC, snapshot, or dynamic `+` dependency versions. Pin stable versions in `gradle/libs.versions.toml` and explain any compatibility constraint.
10. Prefer the simplest solution that satisfies the requirements. Avoid speculative abstractions and unnecessary Gradle modules.
11. Use Room migrations for every schema change after the initial schema. Never use destructive migrations for user data.
12. All multi-table business operations must be transactional where consistency requires it.
13. No fake functionality. If a feature is not implemented, show a clear empty/disabled state rather than a misleading control.
14. Do not claim a build or test passed unless you ran it and observed a successful exit code.

## Required engineering practices

- Kotlin, Jetpack Compose, Material 3 primitives customized through the LIBRARIUM design system.
- MVVM with unidirectional UI state/events, domain use cases, repository interfaces, and a Room-backed data layer.
- Manual dependency injection through a small app container for v1 unless there is a concrete reason to introduce a DI framework.
- Coroutines and Flow for asynchronous work and observable database state.
- Room + SQLite as the source of truth.
- UUID strings for app-owned IDs; never use remote IDs as primary keys.
- Use Java `Instant` / `LocalDate` / `ZoneId` semantics deliberately. Persist absolute instants in UTC and preserve local calendar-date context where specified.
- Use `SystemClock.elapsedRealtime()` for in-process timer duration when possible; persist enough state to restore an open timer after process death. Detect reboot/clock anomalies and require correction rather than silently inventing time.
- UI strings must live in Android resources. First language is Russian; avoid hard-coded user-facing text in Composables.
- Provide loading, empty, error, and success states for every async screen.
- Accessibility: content descriptions for meaningful images, adequate contrast, touch targets, system font scaling, and TalkBack semantics.
- Use stable keys in lazy lists and avoid loading full-size cover assets into grids.

## Verification gates

At each phase, run the relevant checks and record exact outcomes:

- `gradlew.bat testDebugUnitTest`
- `gradlew.bat lintDebug`
- `gradlew.bat assembleDebug`
- Instrumentation tests only when a configured device/emulator is available.

Do not hide failing tests, disable lint, weaken assertions, or mark TODO code as complete to get a green build. Fix the issue or document the precise blocker.

## Files to maintain

Create and maintain:

- `IMPLEMENTATION_LOG.md` — phase-by-phase work, decisions, commands, results, blockers.
- `PROJECT_STATE.md` — current state, completed features, known issues, exact next step.
- `docs/ROADMAP.md` — check off tasks only when implemented and verified.

At the end, provide a concise report with: implemented scope, build/test results, generated APK path (if build succeeded), remaining work, and any manual steps required. Never claim the whole roadmap is done if only part is complete.
