$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true

if (-not $env:ARMP_DEV_DB_PASSWORD) {
    $env:ARMP_DEV_DB_PASSWORD = [guid]::NewGuid().ToString('N')
}

Push-Location (Join-Path $PSScriptRoot '../..')
try {
    docker compose config --quiet
    docker compose up --build --detach
    $port = $env:ARMP_DEV_PORT ?? '18080'
    $url = "http://127.0.0.1:$port"
    $deadline = [DateTime]::UtcNow.AddSeconds(90)
    do {
        $health = $null
        try {
            $health = Invoke-RestMethod "$url/api/v1/health" -TimeoutSec 3
        } catch {
            Start-Sleep -Seconds 2
        }
    } until ($health.status -eq 'UP' -or [DateTime]::UtcNow -ge $deadline)

    if ($health.status -ne 'UP') {
        docker compose logs --tail 80 api nginx
        throw 'API indisponible après 90 secondes.'
    }

    $armpHomeResponse = Invoke-WebRequest "$url/" -TimeoutSec 5
    if ($armpHomeResponse.StatusCode -ne 200 -or $armpHomeResponse.Content -notmatch '<app-root>') {
        throw 'Entrée Angular absente.'
    }

    Write-Output 'Smoke P0 OK (Angular et API via Nginx).'
} finally {
    Pop-Location
}
