# Tech stack — LIBRARIUM

Verified: 2026-11-28. All versions are pinned in `gradle/libs.versions.toml`.
Snapshot, alpha, beta, RC and dynamic `+` versions are not used.

## Chosen versions

| Component | Version | Source |
|---|---|---|
| Android Gradle Plugin | 8.13.1 | https://developer.android.com/build/releases/gradle-plugin |
| Gradle Wrapper | 8.14 | https://docs.gradle.org/current/userguide/compatibility.html |
| JDK used for builds | 21 (Temurin) | https://developer.android.com/build/jdks |
| Kotlin | 2.2.20 | https://kotlinlang.org/docs/releases.html |
| KSP | 2.2.20-2.0.4 | https://github.com/google/ksp/releases |
| Compose Compiler plugin | 2.2.20 (matches Kotlin) | https://developer.android.com/develop/ui/compose/compiler |
| Compose BOM | 2026.01.01 | https://developer.android.com/develop/ui/compose/bom/bom-mapping |
| compileSdk / targetSdk | 36 | Installed SDK Platform 36 |
| minSdk | 26 | PRD §6 |
| Room | 2.8.4 | https://developer.android.com/jetpack/androidx/releases/room |
| Hilt | 2.57.2 | https://dagger.dev/hilt/ |
| Hilt Navigation Compose | 1.3.0 | https://developer.android.com/jetpack/androidx/releases/hilt |
| Navigation Compose | 2.9.6 | https://developer.android.com/jetpack/androidx/releases/navigation |
| Activity Compose | 1.11.0 | https://developer.android.com/jetpack/androidx/releases/activity |
| Lifecycle | 2.10.0 | https://developer.android.com/jetpack/androidx/releases/lifecycle |
| Core KTX | 1.17.0 | https://developer.android.com/jetpack/androidx/releases/core |
| DataStore Preferences | 1.1.7 | https://developer.android.com/jetpack/androidx/releases/datastore |
| Coil 3 | 3.3.0 | https://coil-kt.github.io/coil/ |
| Retrofit | 2.11.0 | https://square.github.io/retrofit/ |
| OkHttp | 4.12.0 | https://square.github.io/okhttp/changelogs/changelog/ |
| kotlinx.serialization | 1.9.0 | https://github.com/Kotlin/kotlinx.serialization/releases |
| kotlinx.coroutines | 1.10.2 | https://github.com/Kotlin/kotlinx.coroutines/releases |
| Robolectric | 4.16.1 | https://robolectric.org/ |
| JUnit 4 | 4.13.2 | https://junit.org/junit4/ |

## Why this combination

- **AGP 8.13.1 + Gradle 8.14 + Kotlin 2.2.20 instead of the AGP 9.4 baseline proposed in
  `docs/ARCHITECTURE.md`.** The mission requires compileSdk 36 (API 37 is not installed and must
  not be installed during this run). AGP 9.x is built around its own built-in Kotlin support;
  combining it with KSP and the Hilt Gradle plugin adds avoidable compatibility risk. AGP 8.13.x
  is the latest stable 8.x line, supports compileSdk 36, JDK 21 and Kotlin 2.2, and is used by
  the project's cached Gradle/Kotlin/KSP set. AGP 9.5.3 was the newest stable at verification
  time, but the safer, fully supported combination is preferred, as the task instructs.
- **Kotlin 2.2.20** is the latest stable Kotlin at verification time that matches KSP
  `2.2.20-2.0.4` and Compose Compiler plugin `2.2.20`. Kotlin 2.3.x / 2.4.x stable plugins exist
  but KSP and Hilt have not been verified against them here.
- **Compose BOM 2026.01.01** keeps all Compose artifacts aligned. Later BOMs move to newer
  AndroidX artifacts that may require compileSdk 37; the BOM is intentionally not the newest.
- **Room 2.8.4** is a stable 2.8 line compatible with compileSdk 36 and KSP2.
- **Hilt 2.57.2** is stable, KSP-compatible and works with Kotlin 2.2.
- **Coil 3.3.0** loads local cover files and transient remote catalogue previews, with the OkHttp
  network integration.
- **Retrofit 2.11 + OkHttp 4.12** provide documented Google Books / Open Library HTTP access.
  No API keys are required or stored.
- **Robolectric 4.16.1** runs Room DAO and timer-controller tests as JVM unit tests without a
  device.

## Compatibility constraints / known limitations

- Compile SDK stays at 36. Upgrading the Compose BOM, Navigation, Lifecycle or Activity to the
  newest 2026 releases may require installing Android SDK Platform 37. That is a deliberate
  blocker to keep the environment unchanged.
- AGP 9 built-in Kotlin is not used; do not add `org.jetbrains.kotlin.android` twice or switch
  AGP without re-verifying Hilt + KSP compatibility.
- Lint and unit tests were run locally. Instrumentation/UI tests require a connected device and
  are not executed in this environment.
- Charts are drawn with Compose `Canvas` (see `design/component/BarChart.kt`) instead of adding
  Vico. The chart requirements (monthly completions, monthly reading time, accessible labels) are
  fully met, and the dependency surface stays smaller. Vico can be introduced later without
  changing the data layer.
- WorkManager is not included: no background work exists in v1 (no sync, no reminders).
- DataStore is present for small preferences; v1 currently persists only library data in Room.
