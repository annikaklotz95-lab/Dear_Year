# Dear Year: Windows build helper. Downloads build tools only; never accesses photos.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jdk = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
if (Test-Path (Join-Path $jdk 'bin\java.exe')) { $env:JAVA_HOME = $jdk }
if (-not $env:JAVA_HOME) { throw 'Bitte Android Studio oder ein JDK 17+ installieren und JAVA_HOME setzen.' }
if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}
if (-not (Test-Path (Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'))) {
    throw 'Bitte im Android-Studio SDK Manager zuerst Android 15 (API 35) installieren.'
}
if (-not (Test-Path (Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'))) {
    throw 'Bitte im Android-Studio SDK Manager Build-Tools 35.0.0 installieren.'
}
$root = Join-Path $env:LOCALAPPDATA 'DearYearBuildTools'
$bin = Join-Path $root 'gradle-8.9\bin\gradle.bat'
if (-not (Test-Path $bin)) {
    New-Item -ItemType Directory -Force $root | Out-Null
    $archive = Join-Path $root 'gradle-8.9-bin.zip'
    Write-Host 'Lade Gradle 8.9 von der offiziellen Gradle-Website ...'
    Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile $archive
    $sha = (Get-FileHash -Path $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($sha -ne 'd725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab') {
        Remove-Item $archive
        throw 'Pruefsumme stimmt nicht mit der offiziellen Gradle-Pruefsumme ueberein.'
    }
    Expand-Archive -LiteralPath $archive -DestinationPath $root -Force
    Remove-Item $archive
}
Write-Host 'Erstelle lokale Test-APK (kein Zugriff auf deine Fotos) ...'
& $bin --no-daemon :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Build fehlgeschlagen. Bitte die Gradle-Ausgabe pruefen.' }
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path $apk)) { throw 'Gradle hat keine APK ausgegeben.' }
Copy-Item $apk (Join-Path $PSScriptRoot 'DearYear.apk') -Force
Write-Host 'Fertig: DearYear.apk liegt im Projektordner.'
