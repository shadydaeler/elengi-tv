# Update the original AQUOS Home in place. Run from any directory.
[CmdletBinding()]
param([string]$Serial, [string]$Adb)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (!$env:ANDROID_HOME -and (Test-Path 'C:\Android\Sdk')) { $env:ANDROID_HOME = 'C:\Android\Sdk' }
if (!$Adb) {
    $Adb = if (Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe") {
        "$env:ANDROID_HOME\platform-tools\adb.exe"
    } else { (Get-Command adb -CommandType Application).Source }
}

function Invoke-PanelAdb {
    $output = & $Adb -s $Serial @args
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $output" }
    return ($output -join [Environment]::NewLine).Trim()
}

function Assert-PersonalLauncher {
    $model = Invoke-PanelAdb shell getprop ro.product.model
    if ($model -notmatch '^AQUOS[-_]TVX22A$') { throw "Unexpected TV: $model" }
    $owner = Invoke-PanelAdb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
    if ($owner -notmatch '(?m)^com\.gathin\.tvhome/(com\.gathin\.tvhome)?\.MainActivity\s*$') {
        throw "Expected the existing com.gathin.tvhome launcher. Home resolved to $owner"
    }
}

if (!$Serial) {
    $devices = @(& $Adb devices -l | ForEach-Object {
        if ($_ -match '^(\S+)\s+device\s+.*model:AQUOS[-_]TVX22A\b') { $Matches[1] }
    })
    if ($devices.Count -ne 1) { throw 'Connect one authorized AQUOS TVX22A or specify -Serial.' }
    $Serial = $devices[0]
}
Assert-PersonalLauncher

$previousJava = $env:JAVA_HOME
Push-Location -LiteralPath $root
try {
    $jbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path "$jbr\bin\java.exe") { $env:JAVA_HOME = $jbr }
    & .\gradlew.bat assemblePersonal
    if ($LASTEXITCODE -ne 0) { throw 'Personal build failed.' }
    $dir = 'app\build\outputs\apk\personal'
    $metadata = Get-Content "$dir\output-metadata.json" -Raw | ConvertFrom-Json
    if ($metadata.applicationId -cne 'com.gathin.tvhome' -or $metadata.elements[0].outputFile -cne 'app-personal.apk') {
        throw 'Unexpected APK identity. No installation attempted.'
    }
    Assert-PersonalLauncher
    $result = Invoke-PanelAdb install -r "$dir\app-personal.apk"
    if ($result -notmatch '(?m)^Success\s*$') { throw "Update failed: $result" }
    $start = Invoke-PanelAdb shell am start -W -n com.gathin.tvhome/.MainActivity
    if ($start -notmatch 'Status: ok') { throw "Could not start Home: $start" }
    Assert-PersonalLauncher
    for ($i = 0; $i -lt 12; $i++) {
        Start-Sleep -Milliseconds 500
        $window = Invoke-PanelAdb shell dumpsys window
        if ($window -match 'mCurrentFocus=.*\scom\.gathin\.tvhome/(com\.gathin\.tvhome)?\.MainActivity') {
            Write-Host 'Updated com.gathin.tvhome in place. Home is active.'
            return
        }
    }
    throw 'Installed, but could not verify foreground focus. Inspect the TV.'
} finally {
    Pop-Location
    $env:JAVA_HOME = $previousJava
}
