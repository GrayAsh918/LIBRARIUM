# Windows setup — VS Code + Cline + Android tooling

Date checked: 2026-11-28  
Goal: use VS Code and Cline as the daily coding environment, while keeping Android Studio installed for SDK management, device/emulator management, and reliable Android Gradle project inspection.

## 1. Recommended setup

Do **not** try to make VS Code replace every Android Studio feature. The Kotlin extension for VS Code exists, but its Android Gradle Plugin support is explicitly experimental and the Kotlin Language Server is still Alpha. Android Studio remains the most complete Android environment.

Recommended division of work:
- VS Code: editing, Cline, terminal, Git.
- Android Studio: install/update Android SDK, SDK Manager, Device Manager/emulator, inspect Gradle sync or Compose issues when needed.
- Gradle Wrapper (`gradlew.bat`): actual builds/tests from VS Code terminal.

## 2. Install Android Studio

1. Open the official page: https://developer.android.com/studio/install
2. Download the latest stable Windows installer (EXE).
3. Run the installer and keep the standard components selected.
4. Start Android Studio and complete the Setup Wizard using the Standard option.
5. Accept the Android SDK licenses.
6. Open **More Actions → SDK Manager** (or Settings → Languages & Frameworks → Android SDK).
7. Install/check:
   - Android SDK Platform 37.
   - Android SDK Build-Tools 36.0.0 (AGP 9.4.0 baseline).
   - Android SDK Platform-Tools.
   - Android SDK Command-line Tools (latest).
   - Android Emulator only if you intend to use an emulator.
8. Note the Android SDK Location shown in SDK Manager. Default is usually:
   `C:\Users\<WindowsUser>\AppData\Local\Android\Sdk`

Official current Android Studio system requirements list 16 GB RAM as the minimum for Studio + Emulator, with more recommended. With a 16 GB computer, a real Android phone is the lighter and usually simpler first test target. Emulator can be added later if virtualization (AMD-V) is enabled and enough memory is available.

## 3. Java / JDK

The project baseline uses JDK 17. Android Studio includes JetBrains Runtime (JBR), and the installed Studio runtime can be used for Gradle if it is JDK 17 or newer and compatible with the selected Gradle version.

1. Find the Android Studio installation directory. The default is often:
   `C:\Program Files\Android\Android Studio`
2. Its bundled runtime is usually in:
   `C:\Program Files\Android\Android Studio\jbr`
3. Open a new PowerShell window and test:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
```

Expected: Java 17 or higher. If this path does not exist, find the actual Android Studio install path. Do not paste a guessed path into permanent environment variables.

For permanent configuration (optional, after verifying the path):
- Windows Start → search “Environment Variables”.
- Edit user variable `JAVA_HOME` to the verified JBR/JDK directory.
- Add `%JAVA_HOME%\bin` to user `Path`.
- Open a new terminal and run `java -version`.

Do not install multiple JDKs unless there is a real compatibility problem. AGP 9.4.0 requires JDK 17; use the JDK version shown in the official AGP release notes if the baseline is updated later.

## 4. Android SDK environment variables

After confirming the SDK Location in SDK Manager, set a user variable:

`ANDROID_HOME = C:\Users\<WindowsUser>\AppData\Local\Android\Sdk`

Add these entries to user `Path`:

```text
%ANDROID_HOME%\platform-tools
%ANDROID_HOME%\cmdline-tools\latest\bin
%ANDROID_HOME%\emulator
```

Open a new PowerShell window and verify:

```powershell
adb version
sdkmanager --version
```

If `sdkmanager` is not found, verify that Command-line Tools (latest) is installed and that the `cmdline-tools\latest\bin` directory exists.

## 5. Connect a real Android phone (recommended first)

1. On the phone, open Settings → About phone.
2. Tap Build number repeatedly until Developer options are enabled (wording varies by manufacturer).
3. Open Developer options and enable USB debugging.
4. Connect the phone with a data-capable USB cable.
5. Accept the debugging authorization prompt on the phone.
6. Run:

```powershell
adb devices
```

Expected: one device listed with status `device`. If it shows `unauthorized`, unlock the phone and accept the prompt. If no device appears, try another cable/USB port and install the manufacturer's USB driver if Windows needs one.

For a Samsung phone, Samsung's official USB driver may be required on Windows. Do not download drivers from random third-party sites.

## 6. Optional Android Emulator

With 16 GB RAM, start with a real phone. If you still want an emulator:
- Open Android Studio → Device Manager → Create Device.
- Choose a moderate Pixel profile and an installed stable API 37 image.
- Prefer a modest memory allocation; close heavy apps while running it.
- Confirm CPU virtualization (AMD-V/SVM) is enabled in BIOS/UEFI.
- Do not install multiple system images unless needed.

## 7. VS Code extensions

Install from the VS Code Extensions view:

Required:
- **Cline** — AI coding agent.
- **Kotlin by JetBrains** — official Kotlin Language Server extension; currently Alpha.

Optional:
- **EditorConfig for VS Code** — consistent whitespace/editor rules.
- **Error Lens** — makes diagnostics easier to spot.

Do not expect the Kotlin extension to replace Android Studio's full Gradle/Android tooling. The Kotlin LSP's Android Gradle Plugin support is experimental. Use the Gradle Wrapper in the integrated terminal for authoritative build results.

After installing Kotlin by JetBrains:
1. Open the LIBRARIUM project folder in VS Code.
2. Open a `.kt` file after the first Kotlin files exist.
3. Wait for the language server to initialize.
4. If it reports Android Gradle limitations, continue using Cline and Gradle CLI; do not treat the LSP warning as a build failure.

## 8. Verify the environment

Run in a new VS Code PowerShell terminal:

```powershell
java -version
$env:JAVA_HOME
$env:ANDROID_HOME
adb version
sdkmanager --version
```

Then, once the Android project has its Gradle wrapper:

```powershell
.\gradlew.bat --version
.\gradlew.bat tasks
.\gradlew.bat assembleDebug
```

Use the project wrapper only. Do not install a global Gradle just for this project.

## 9. Run the included environment checker

From the LIBRARIUM project root in PowerShell, run:

```powershell
.\scripts\check-android-env.ps1
```

The script is read-only. It checks Java, SDK paths, adb, sdkmanager, connected devices, and (after project creation) the Gradle wrapper. Copy its complete output into the project setup conversation.

## 10. Version baseline for LIBRARIUM

Verified against official documentation on 2026-11-28:
- Android Studio stable page: Rabbit 2, 2026.2.2 Patch 3.
- Android Gradle Plugin: 9.4.0.
- Gradle: 9.6.0.
- JDK: 17.
- Maximum API level supported by AGP 9.4: API 37.
- Compose BOM: 2026.11.01.
- AGP 9 has built-in Kotlin enabled by default. Do not also apply the legacy `org.jetbrains.kotlin.android` plugin.
- AGP 9.0–9.5 provides Kotlin Gradle Plugin 2.2.10 by default when built-in Kotlin is enabled. For this baseline, use the Compose Compiler Gradle plugin matching Kotlin 2.2.10, unless you explicitly verify and pin a different supported Kotlin version.
- Compose Compiler Gradle plugin must match the effective Kotlin compiler version.

The exact dependencies beyond this baseline must be pinned in `gradle/libs.versions.toml` to stable versions compatible with AGP 9.4 / Gradle 9.6. Do not use dynamic versions or alpha/beta/RC artifacts.

## 11. Preparing an unattended Cline run

The VS Code extension asks for approval for tool actions unless Auto Approve is configured. For a long run while you are away, the Cline CLI may be more practical, but it must be tested once first.

1. Keep the project isolated in its own folder (for example `C:\Users\<WindowsUser>\projects\LIBRARIUM`).
2. Initialize Git and make a baseline commit before the agent run. Review `git status` first.
3. Install the CLI if needed: `npm install -g cline`.
4. Check `cline --help`, then run `cline auth` / `cline config` to verify the CLI has a working provider/model configuration. Do not assume the VS Code extension's provider configuration is automatically shared with the CLI.
5. Test a harmless task first, such as asking the CLI to read README.md and summarize the project.
6. For a planned unattended run, use a project-scoped working directory and an explicit timeout, for example:

```powershell
cline --cwd "C:\Users\<WindowsUser>\projects\LIBRARIUM" --timeout 7200 --auto-approve true "<implementation prompt>"
```

Auto-approval means the agent can edit files and run commands without asking. Cline's documentation warns that YOLO/auto-approval can run destructive commands or modify files; use it only in the isolated project folder, with a clean Git baseline, and review the diff afterward. Do not enable global YOLO mode in the VS Code extension just for convenience.

Official Cline references: https://docs.cline.bot/features/auto-approve and https://docs.cline.bot/usage/cli-overview.

## 11. Links to official sources

- Android Studio install: https://developer.android.com/studio/install
- Android Studio downloads: https://developer.android.com/studio
- Android Gradle Plugin 9.4.0 notes: https://developer.android.com/build/releases/agp-9-4-0-release-notes
- Java versions in Android builds: https://developer.android.com/build/jdks
- Kotlin Language Server for VS Code: https://kotlinlang.org/docs/kotlin-lsp.html
- Kotlin by JetBrains marketplace: https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server
- Compose compiler setup: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
