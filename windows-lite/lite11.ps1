#Requires -RunAsAdministrator
# lite11.ps1 - build a lite Windows 11 x64 ISO from an official ISO
param(
    [Parameter(Mandatory)][string]$Iso,
    [string]$Edition = 'Windows 11 Pro',
    [string]$Work = 'C:\lite',
    [string]$Out = 'C:\Win11-Lite.iso'
)
$ErrorActionPreference = 'Stop'
$Iso = (Resolve-Path $Iso).Path
$src = "$Work\src"; $mnt = "$Work\mount"; $wim = "$Work\install.wim"

$oscdimg = "${env:ProgramFiles(x86)}\Windows Kits\10\Assessment and Deployment Kit\Deployment Tools\amd64\Oscdimg\oscdimg.exe"
if (-not (Test-Path $oscdimg)) { throw 'Install Windows ADK (Deployment Tools): https://learn.microsoft.com/windows-hardware/get-started/adk-install' }
if (Test-Path $Work) { throw "$Work already exists. Delete it or pass -Work." }
New-Item -ItemType Directory $src, $mnt | Out-Null

Write-Host '[1/6] Copying ISO'
$drive = (Mount-DiskImage $Iso -PassThru | Get-Volume).DriveLetter
try { Copy-Item "${drive}:\*" $src -Recurse -Force } finally { Dismount-DiskImage $Iso | Out-Null }
Get-ChildItem $src -Recurse -File | ForEach-Object { $_.IsReadOnly = $false }

Write-Host '[2/6] Extracting edition'
$image = "$src\sources\install.wim"
if (-not (Test-Path $image)) { $image = "$src\sources\install.esd" }
$index = (Get-WindowsImage -ImagePath $image | Where-Object ImageName -eq $Edition).ImageIndex
if (-not $index) { Get-WindowsImage -ImagePath $image | Format-Table ImageIndex, ImageName; throw "Edition '$Edition' not found. Pass -Edition." }
Export-WindowsImage -SourceImagePath $image -SourceIndex $index -DestinationImagePath $wim -CompressionType Maximum | Out-Null
Remove-Item $image -Force

function Set-Reg($key, $name, $value, $type = 'REG_DWORD') {
    reg.exe add $key /v $name /t $type /d $value /f | Out-Null
    if ($LASTEXITCODE) { throw "reg add failed: $key $name" }
}

$apps = 'Clipchamp|Bing|Xbox|GamingApp|ZuneMusic|ZuneVideo|Solitaire|People|PowerAutomate|Todos|Teams|OutlookForWindows|windowscommunicationsapps|FeedbackHub|GetHelp|Getstarted|WindowsMaps|YourPhone|CrossDevice|QuickAssist|DevHome|Copilot|OfficeHub|StickyNotes|SoundRecorder|WindowsAlarms|WindowsCamera|Family'
$caps = 'InternetExplorer|MathRecognizer|WindowsMediaPlayer|PowerShell\.ISE|StepsRecorder|WordPad|Fax\.Scan|Hello\.Face|Language\.Handwriting|Language\.OCR|Language\.Speech|Language\.TextToSpeech'

Write-Host '[3/6] Debloating'
Mount-WindowsImage -ImagePath $wim -Index 1 -Path $mnt | Out-Null
$ok = $false
try {
    Get-AppxProvisionedPackage -Path $mnt | Where-Object DisplayName -match $apps | ForEach-Object {
        Write-Host "  - $($_.DisplayName)"
        try { Remove-AppxProvisionedPackage -Path $mnt -PackageName $_.PackageName | Out-Null } catch { Write-Warning $_ }
    }
    Get-WindowsCapability -Path $mnt | Where-Object { $_.State -eq 'Installed' -and $_.Name -match $caps } | ForEach-Object {
        Write-Host "  - $($_.Name)"
        try { Remove-WindowsCapability -Path $mnt -Name $_.Name | Out-Null } catch { Write-Warning $_ }
    }

    Write-Host '[4/6] Registry tweaks'
    reg.exe load HKLM\zSOFT "$mnt\Windows\System32\config\SOFTWARE" | Out-Null
    reg.exe load HKLM\zUSER "$mnt\Users\Default\NTUSER.DAT" | Out-Null
    try {
        Set-Reg 'HKLM\zSOFT\Policies\Microsoft\Windows\CloudContent' DisableWindowsConsumerFeatures 1
        Set-Reg 'HKLM\zSOFT\Policies\Microsoft\Windows\DataCollection' AllowTelemetry 0
        Set-Reg 'HKLM\zSOFT\Policies\Microsoft\Windows\Windows Search' AllowCortana 0
        Set-Reg 'HKLM\zSOFT\Policies\Microsoft\Dsh' AllowNewsAndInterests 0
        Set-Reg 'HKLM\zSOFT\Policies\Microsoft\Windows\WindowsCopilot' TurnOffWindowsCopilot 1
        Set-Reg 'HKLM\zSOFT\Microsoft\Windows\CurrentVersion\OOBE' BypassNRO 1
        Set-Reg 'HKLM\zUSER\Software\Microsoft\Windows\CurrentVersion\Explorer\VisualEffects' VisualFXSetting 2
        Set-Reg 'HKLM\zUSER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize' EnableTransparency 0
        Set-Reg 'HKLM\zUSER\Software\Microsoft\Windows\CurrentVersion\GameDVR' AppCaptureEnabled 0
        cmd.exe /c 'reg delete HKLM\zUSER\Software\Microsoft\Windows\CurrentVersion\Run /v OneDriveSetup /f >nul 2>&1'
    } finally {
        reg.exe unload HKLM\zSOFT | Out-Null
        reg.exe unload HKLM\zUSER | Out-Null
    }
    dism.exe /Image:$mnt /Cleanup-Image /StartComponentCleanup /ResetBase
    $ok = $true
} finally {
    if ($ok) { Dismount-WindowsImage -Path $mnt -Save | Out-Null }
    else { Dismount-WindowsImage -Path $mnt -Discard | Out-Null }
}

Write-Host '[5/6] Compressing and patching setup checks'
Export-WindowsImage -SourceImagePath $wim -SourceIndex 1 -DestinationImagePath "$src\sources\install.wim" -CompressionType Maximum | Out-Null
Mount-WindowsImage -ImagePath "$src\sources\boot.wim" -Index 2 -Path $mnt | Out-Null
$ok = $false
try {
    reg.exe load HKLM\zSYS "$mnt\Windows\System32\config\SYSTEM" | Out-Null
    try {
        'TPM', 'SecureBoot', 'RAM', 'CPU', 'Storage' | ForEach-Object { Set-Reg 'HKLM\zSYS\Setup\LabConfig' "Bypass${_}Check" 1 }
    } finally { reg.exe unload HKLM\zSYS | Out-Null }
    $ok = $true
} finally {
    if ($ok) { Dismount-WindowsImage -Path $mnt -Save | Out-Null }
    else { Dismount-WindowsImage -Path $mnt -Discard | Out-Null }
}

Write-Host '[6/6] Building ISO'
& $oscdimg -m -o -u2 -udfver102 "-bootdata:2#p0,e,b$src\boot\etfsboot.com#pEF,e,b$src\efi\microsoft\boot\efisys.bin" $src $Out
if ($LASTEXITCODE) { throw 'oscdimg failed' }
Write-Host "Done: $Out"
