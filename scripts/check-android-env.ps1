$ErrorActionPreference = 'Continue'

Write-Host "=== LIBRARIUM Android environment check ===" -ForegroundColor Cyan
Write-Host "Date: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"

function Check-Command([string]$Name, [string]$Args = '--version') {
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if (-not $cmd) {
        Write-Host "[MISSING] $Name is not on PATH" -ForegroundColor Yellow
        return $false
    }
    Write-Host "[FOUND]   $Name -> $($cmd.Source)" -ForegroundColor Green
    try {
        & $Name $Args 2>&1 | Select-Object -First 3 | ForEach-Object { Write-Host "          $_" }
    } catch {
        Write-Host "[WARN]    Could not run $Name : $_" -ForegroundColor Yellow
    }
    return $true
}

Write-Host "`n--- Java ---" -ForegroundColor Cyan
Write-Host "JAVA_HOME: $env:JAVA_HOME"
$javaFound = Check-Command 'java' '-version'
if ($javaFound) {
    $javaLine = (& java -version 2>&1 | Select-Object -First 1).ToString()
    if ($javaLine -match 'version\s+"?(\d+)') {
        $major = [int]$Matches[1]
        if ($major -ge 17) { Write-Host "[OK] Java major version $major meets the JDK 17 baseline." -ForegroundColor Green }
        else { Write-Host "[WARN] Java $major is too old; AGP 9.4 requires JDK 17." -ForegroundColor Yellow }
    }
}

Write-Host "`n--- Android SDK ---" -ForegroundColor Cyan
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
Write-Host "SDK path: $sdk"
if (Test-Path $sdk) { Write-Host "[FOUND] Android SDK directory exists." -ForegroundColor Green }
else { Write-Host "[MISSING] Android SDK directory not found. Check SDK Manager location." -ForegroundColor Yellow }

$adb = Join-Path $sdk 'platform-tools\adb.exe'
$sdkmanager = Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
if (Test-Path $adb) {
    Write-Host "[FOUND] adb: $adb" -ForegroundColor Green
    & $adb version 2>&1 | Select-Object -First 2 | ForEach-Object { Write-Host "        $_" }
    Write-Host "Connected devices:"
    & $adb devices -l
} else { Write-Host "[MISSING] adb.exe. Install Android SDK Platform-Tools." -ForegroundColor Yellow }

if (Test-Path $sdkmanager) {
    Write-Host "[FOUND] sdkmanager: $sdkmanager" -ForegroundColor Green
    & $sdkmanager --version 2>&1 | Select-Object -First 2 | ForEach-Object { Write-Host "        $_" }
} else { Write-Host "[MISSING] sdkmanager.bat. Install Android SDK Command-line Tools (latest)." -ForegroundColor Yellow }

Write-Host "`n--- Gradle wrapper (if project has been initialized) ---" -ForegroundColor Cyan
if (Test-Path '.\gradlew.bat') {
    & .\gradlew.bat --version
} else {
    Write-Host "[INFO] No gradlew.bat yet. It will be created during Android project initialization."
}

Write-Host "`n=== Check complete ===" -ForegroundColor Cyan
Write-Host "Copy the full output into the ChatGPT conversation so the project setup can be verified."
