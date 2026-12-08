$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$source = Join-Path (Split-Path -Parent $projectRoot) "web-ui"
$destination = Join-Path $projectRoot "app\src\main\assets\web"

if (-not (Test-Path (Join-Path $source "index.html"))) {
    throw "Web UI entry point was not found at $source"
}

New-Item -ItemType Directory -Force -Path $destination | Out-Null
Copy-Item -Path (Join-Path $source "*") -Destination $destination -Recurse -Force
Write-Output "Web UI copied to $destination"
