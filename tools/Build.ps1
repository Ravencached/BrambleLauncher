param([string[]]$Tasks = @(':app:assembleDebug', ':app:testDebugUnitTest', ':app:lintDebug', ':fixture:assembleDebug'))
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$env:JAVA_HOME = (Get-ChildItem "$root\.tools\jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$root\.tools\android-sdk"
$env:GRADLE_USER_HOME = "$root\.tools\gradle-cache"
Push-Location $root
try { & "$root\.tools\gradle-8.11.1\bin\gradle.bat" @Tasks --console=plain; if ($LASTEXITCODE) { throw "Gradle failed: $LASTEXITCODE" } }
finally { Pop-Location }
