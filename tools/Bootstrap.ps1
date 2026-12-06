param([switch]$InstallSdk)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$toolRoot = Join-Path $root '.tools'
New-Item -ItemType Directory -Force $toolRoot | Out-Null
function Fetch([string]$Name,[string]$Url,[string]$Sha) {
    $file = Join-Path $toolRoot $Name
    if (-not (Test-Path -LiteralPath $file)) {
        & curl.exe -L --fail --silent --show-error -o $file $Url
        if ($LASTEXITCODE) { throw "Download failed: $Name" }
    }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $Sha) { throw "Checksum mismatch: $Name. Do not execute it." }
    return $file
}
$gradle = Fetch 'gradle.zip' 'https://services.gradle.org/distributions/gradle-8.11.1-bin.zip' 'F397B287023ACDBA1E9F6FC5EA72D22DD63669D59ED4A289A29B1A76EEE151C6'
$jdk = Fetch 'jdk.zip' 'https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_windows_hotspot_17.0.21.1_2.zip' 'EAFBA0944F777ABDC74D5AAD16049C9B5A1275B6CE99E2939BA9F7F3E6F08C87'
$android = Fetch 'android.zip' 'https://dl.google.com/android/repository/commandlinetools-win-15859902_latest.zip' '90AE805D20434428BFFCB699C290860F19BB5F66A67E6B330067E3DE801FB04A'
if (-not (Test-Path "$toolRoot\gradle-8.11.1")) { Expand-Archive -LiteralPath $gradle -DestinationPath $toolRoot }
if (-not (Test-Path "$toolRoot\jdk")) { Expand-Archive -LiteralPath $jdk -DestinationPath "$toolRoot\jdk" }
if (-not (Test-Path "$toolRoot\android-sdk\cmdline-tools\latest")) {
    Expand-Archive -LiteralPath $android -DestinationPath "$toolRoot\android-unpack" -Force
    New-Item -ItemType Directory -Force "$toolRoot\android-sdk\cmdline-tools" | Out-Null
    Move-Item -LiteralPath "$toolRoot\android-unpack\cmdline-tools" -Destination "$toolRoot\android-sdk\cmdline-tools\latest"
}
if ($InstallSdk) {
    $env:JAVA_HOME = (Get-ChildItem "$toolRoot\jdk" -Directory | Select-Object -First 1).FullName
    $env:ANDROID_HOME = "$toolRoot\android-sdk"
    # Interactive license review, then download only the packages used by this project.
    & "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" --sdk_root=$env:ANDROID_HOME --licenses
    & "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" --sdk_root=$env:ANDROID_HOME 'platform-tools' 'platforms;android-35' 'build-tools;35.0.0' 'emulator' 'system-images;android-30;default;x86_64' 'system-images;android-35;default;x86_64'
    if ($LASTEXITCODE) { throw 'SDK installation failed' }
}
