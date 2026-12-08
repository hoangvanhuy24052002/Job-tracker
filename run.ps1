<#
  Job Tracker - one-command start for Windows.

  .\run.ps1          Start the app (starts Docker Desktop if needed) and open it in your browser
  .\run.ps1 -Stop    Stop the app (your jobs stay saved)
  .\run.ps1 -Logs    Show the app's live log (Ctrl + C to leave)
  .\run.ps1 -Reset   Stop the app and delete all saved data

  If Windows says "running scripts is disabled", double-click run.cmd instead, or run:
  powershell -ExecutionPolicy Bypass -File .\run.ps1
#>
param(
    [switch]$Stop,
    [switch]$Logs,
    [switch]$Reset
)

# Docker prints progress to stderr; "Continue" stops Windows PowerShell 5.1 from treating that as a failure.
$ErrorActionPreference = "Continue"
Set-Location -Path $PSScriptRoot
$AppUrl = "http://localhost:8080"

function Write-Step($text) { Write-Host "> $text" -ForegroundColor Cyan }
function Write-Ok($text)   { Write-Host "  $text" -ForegroundColor Green }
function Write-Bad($text)  { Write-Host "  $text" -ForegroundColor Red }

function Test-DockerEngine {
    docker info *> $null
    return ($LASTEXITCODE -eq 0)
}

# ---- 1. Docker ---------------------------------------------------------------
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Write-Bad "Docker Desktop is not installed."
    Write-Host "  Install it with:  winget install Docker.DockerDesktop"
    Write-Host "  Then restart your PC and run this script again."
    exit 1
}

if (-not (Test-DockerEngine)) {
    $dockerDesktop = Join-Path $env:ProgramFiles "Docker\Docker\Docker Desktop.exe"
    if (-not (Test-Path $dockerDesktop)) {
        Write-Bad "Docker is installed but Docker Desktop wasn't found at: $dockerDesktop"
        Write-Host "  Open Docker Desktop yourself, wait for 'Engine running', then run this script again."
        exit 1
    }
    Write-Step "Starting Docker Desktop (this can take 1-2 minutes)..."
    Start-Process $dockerDesktop
    $ready = $false
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Seconds 5
        if (Test-DockerEngine) { $ready = $true; break }
        Write-Host "." -NoNewline
    }
    Write-Host ""
    if (-not $ready) {
        Write-Bad "Docker didn't finish starting."
        Write-Host "  Look at the Docker Desktop window for a message. If it mentions WSL, run:"
        Write-Host "    wsl --update"
        Write-Host "  then restart your PC and run this script again."
        exit 1
    }
}
Write-Ok "Docker is running."

# ---- Stop / logs / reset -------------------------------------------------------
if ($Stop)  { Write-Step "Stopping Job Tracker...";  docker compose --profile app down;    Write-Ok "Stopped. Your jobs are saved."; exit 0 }
if ($Reset) { Write-Step "Deleting all saved data..."; docker compose --profile app down -v; Write-Ok "Done. Next start begins with an empty database."; exit 0 }
if ($Logs)  { docker compose --profile app logs -f app; exit 0 }

# ---- 2. Login secret (kept in .env so you stay signed in between restarts) -----
$envFile = Join-Path $PSScriptRoot ".env"
$hasSecret = (Test-Path $envFile) -and (Select-String -Path $envFile -Pattern '^JWT_SECRET=(?!replace-me)\S{40,}' -Quiet)
if (-not $hasSecret) {
    Write-Step "Creating a private login secret in .env (only on this PC, never uploaded)..."
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $secret = [Convert]::ToBase64String($bytes)
    $lines = @()
    if (Test-Path $envFile) { $lines = Get-Content $envFile | Where-Object { $_ -notmatch '^JWT_SECRET=' } }
    $lines = @("JWT_SECRET=$secret") + $lines
    Set-Content -Path $envFile -Value $lines -Encoding ASCII
    Write-Ok "Saved."
}

# ---- 3. Build and start --------------------------------------------------------
Write-Step "Building and starting Job Tracker (the first time takes a few minutes)..."
docker compose --profile app up --build -d
if ($LASTEXITCODE -ne 0) {
    Write-Bad "Docker couldn't start the app. Read the error above."
    Write-Host "  If it says port 5432 or 8080 is already in use, close the program using it"
    Write-Host "  (often a local PostgreSQL service) and run this script again."
    exit 1
}

# ---- 4. Wait until it answers, then open the browser ---------------------------
Write-Step "Waiting for the app to be ready..."
$up = $false
for ($i = 0; $i -lt 60; $i++) {
    try {
        $res = Invoke-WebRequest -Uri "$AppUrl/index.html" -UseBasicParsing -TimeoutSec 3
        if ($res.StatusCode -eq 200) { $up = $true; break }
    } catch { }
    Start-Sleep -Seconds 3
    Write-Host "." -NoNewline
}
Write-Host ""

if (-not $up) {
    Write-Bad "The app didn't respond. See what happened with:  .\run.ps1 -Logs"
    exit 1
}

Write-Ok "Job Tracker is running at $AppUrl"
Start-Process $AppUrl
Write-Host ""
Write-Host "  Stop it any time with:  .\run.ps1 -Stop"
