# Lấy dữ liệu phiên + log diagnostics + logcat từ đồng hồ về máy Windows qua ADB.
# Dùng (PowerShell):  .\tools\pull_sessions.ps1 [-Device 192.168.1.136:44209] [-Dest .\datasets\raw]
# Yêu cầu: adb trong PATH, đồng hồ đã kết nối (adb devices), app là bản debug (run-as).
param(
    [string]$Device = "",
    [string]$Dest = (Join-Path (Split-Path -Parent $PSScriptRoot) "datasets\raw")
)
$ErrorActionPreference = "Stop"
$Pkg = "dev.wearpolygraph.recorder"
$adb = if ($Device) { "adb -s $Device" } else { "adb" }

New-Item -ItemType Directory -Force -Path $Dest | Out-Null
Write-Host "Thiết bị:"; & cmd /c "$adb devices -l"

$tarFile = Join-Path $Dest "polygraph-data.tar"
# PowerShell làm hỏng dữ liệu nhị phân khi dùng '>', nên để cmd.exe ghi file tar.
Write-Host "Đang lấy files/sessions và files/diagnostics ..."
& cmd /c "$adb exec-out run-as $Pkg sh -c `"cd files && tar -cf - sessions diagnostics 2>/dev/null`" > `"$tarFile`""
if ((Get-Item $tarFile).Length -eq 0) {
    Write-Warning "File tar rỗng: app chưa có dữ liệu, hoặc không phải bản debug."
} else {
    tar -xf $tarFile -C $Dest
    Write-Host "Đã giải nén vào $Dest (giữ nguyên $tarFile để upload)."
}

$logFile = Join-Path $Dest "watch-log.txt"
& cmd /c "$adb logcat -d -v time -s SamsungSensorSource:* RecordingController:* AndroidRuntime:* > `"$logFile`""
Write-Host "Logcat: $logFile"
Write-Host "Gửi 2 file này cho Claude: $tarFile và $logFile"
