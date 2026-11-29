param(
    [string]$BaseUrl = 'http://127.0.0.1:18080',
    [Parameter(Mandatory)]
    [string]$AdminPasswordFile
)

$ErrorActionPreference = 'Stop'
$authBase = "$BaseUrl/api/v1/auth"
$password = (Get-Content -Raw -LiteralPath $AdminPasswordFile) -replace '\r?\n$', ''
$csrf = Invoke-RestMethod "$authBase/csrf" -SessionVariable armpClient
$credentials = @{ username = 'admin'; password = $password } | ConvertTo-Json -Compress

$loginResponse = Invoke-WebRequest "$authBase/login" -Method Post -WebSession $armpClient `
    -Headers @{ 'X-CSRF-TOKEN' = $csrf.token } -ContentType 'application/json' -Body $credentials
if ($loginResponse.StatusCode -ne 200) {
    throw 'Connexion Admin refusée.'
}

$adminProfile = Invoke-RestMethod "$authBase/me" -WebSession $armpClient
if ($adminProfile.role -ne 'ADMIN' -or -not $adminProfile.id) {
    throw 'Le profil authentifié ne correspond pas à un Admin.'
}

$csrf = Invoke-RestMethod "$authBase/csrf" -WebSession $armpClient
$logoutResponse = Invoke-WebRequest "$authBase/logout" -Method Post -WebSession $armpClient `
    -Headers @{ 'X-CSRF-TOKEN' = $csrf.token }
if ($logoutResponse.StatusCode -ne 204) {
    throw 'Déconnexion Admin refusée.'
}

$afterLogout = Invoke-WebRequest "$authBase/me" -WebSession $armpClient -SkipHttpErrorCheck
if ($afterLogout.StatusCode -ne 401) {
    throw 'La session est toujours utilisable après déconnexion.'
}

Write-Output 'Smoke P1.2 OK (connexion, profil Admin et déconnexion via Nginx).'
