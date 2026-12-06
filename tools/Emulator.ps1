param(
    [Parameter(Mandatory)][ValidateSet('Create','Start','Stop','Install','Provision','Recover','Reboot','Status')][string]$Action,
    [ValidateSet(30,35)][int]$Api = 30,
    [string]$Serial,
    [string]$Apk,
    [switch]$Headless
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$sdk = "$root\.tools\android-sdk"
$env:JAVA_HOME = (Get-ChildItem "$root\.tools\jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = $sdk
$env:ANDROID_USER_HOME = "$root\.tools\android-user"
$env:ANDROID_AVD_HOME = "$root\.tools\avd"
$adb = "$sdk\platform-tools\adb.exe"
$name = "Bramble_AOSP_$Api"
function Run-Adb([string[]]$Arguments) {
    & $adb -s $Serial @Arguments
    if ($LASTEXITCODE) { throw "Emulator command failed: $LASTEXITCODE" }
}
function Assert-Emulator {
    if ($Serial -notmatch '^emulator-\d+$') { throw 'An explicit emulator-NNNN serial is required. Physical devices are prohibited.' }
    $state = [string](& $adb -s $Serial get-state)
    if ($LASTEXITCODE -or $state.Trim() -ne 'device') { throw 'Emulator is not online' }
    $qemu = [string](& $adb -s $Serial shell getprop ro.kernel.qemu)
    if ($LASTEXITCODE -or $qemu.Trim() -ne '1') { throw 'Target is not a verified Android emulator' }
}
switch ($Action) {
    Create {
        New-Item -ItemType Directory -Force $env:ANDROID_AVD_HOME,$env:ANDROID_USER_HOME | Out-Null
        $path = Join-Path $env:ANDROID_AVD_HOME "$name.avd"
        if (Test-Path $path) { throw 'AVD already exists; refusing to overwrite userdata' }
        'no' | & "$sdk\cmdline-tools\latest\bin\avdmanager.bat" create avd -n $name -k "system-images;android-$Api;default;x86_64" -p $path
        if ($LASTEXITCODE) { throw 'AVD creation failed' }
        Add-Content -LiteralPath "$path\config.ini" -Value "`nhw.lcd.width=1920`nhw.lcd.height=1200`nhw.lcd.density=240`nhw.ramSize=3072`nhw.cpu.ncore=4`ndisk.dataPartition.size=32G`nhw.keyboard=yes`nhw.mainKeys=no`nshowDeviceFrame=no"
    }
    Start {
        $emulatorArgs = @('-avd',$name,'-no-snapshot-load','-gpu','auto')
        if ($Headless) { $emulatorArgs=@('-avd',$name,'-no-window','-no-snapshot-load','-no-snapshot-save','-gpu','swiftshader') }
        Start-Process -FilePath "$sdk\emulator\emulator.exe" -ArgumentList $emulatorArgs -WindowStyle Hidden -RedirectStandardOutput "$root\.tools\emulator-$Api.log" -RedirectStandardError "$root\.tools\emulator-$Api.err.log"
    }
    Install {
        Assert-Emulator
        if (-not $Apk) { $Apk = "$root\app\build\outputs\apk\debug\app-debug.apk" }
        if (-not (Test-Path -LiteralPath $Apk)) { throw 'APK missing' }
        Run-Adb @('install','-r','-t',$Apk)
    }
    Provision {
        Assert-Emulator
        Run-Adb @('shell','dpm','set-device-owner','org.bramble.launcher/.policy.BrambleAdmin')
        # Align the framework HOME role as well as DPC preferred HOME. Refreshes tablet taskbar ownership.
        Run-Adb @('shell','cmd','role','add-role-holder','--user','0','android.app.role.HOME','org.bramble.launcher')
        Run-Adb @('shell','am','start','-n','org.bramble.launcher/.MainActivity')
    }
    Recover {
        Assert-Emulator
        # Valid only for the testOnly development APK; preserves third-party app data.
        $result = & $adb -s $Serial shell am broadcast -n org.bramble.launcher/.policy.DevelopmentRecoveryReceiver
        $result | Write-Output
        if (($result -join "`n") -notmatch 'result=-1') {
            # Compatibility with the first development APK, before stock-launcher hiding existed.
            Run-Adb @('shell','dpm','remove-active-admin','org.bramble.launcher/.policy.BrambleAdmin')
        }
        Run-Adb @('shell','am','force-stop','org.bramble.launcher')
        Run-Adb @('shell','am','start','-a','android.settings.SETTINGS')
    }
    Status {
        Assert-Emulator
        Run-Adb @('shell','dumpsys','device_policy')
        Run-Adb @('shell','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
    }
    Reboot {
        Assert-Emulator
        Run-Adb @('reboot')
    }
    Stop { Assert-Emulator; Run-Adb @('emu','kill') }
}
