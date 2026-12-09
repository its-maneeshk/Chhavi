param(
    [string]$Destination = "app/src/main/assets/models/pose_landmarker_lite.task"
)

$Url = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/latest/pose_landmarker_lite.task"
$Parent = Split-Path -Parent $Destination
New-Item -ItemType Directory -Force -Path $Parent | Out-Null
Write-Host "Downloading official MediaPipe pose model..."
Invoke-WebRequest -Uri $Url -OutFile $Destination -UseBasicParsing
$Info = Get-Item $Destination
if ($Info.Length -lt 100000) {
    throw "Downloaded pose model is unexpectedly small: $($Info.Length) bytes."
}
Write-Host "Downloaded $($Info.Length) bytes to $Destination"
