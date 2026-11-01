param(
    [string]$BaseUrl = "http://localhost:2000"
)

$ErrorActionPreference = "Stop"

Write-Host "==> Checking Piston at $BaseUrl..."
$runtimes = Invoke-RestMethod -Uri "$BaseUrl/api/v2/runtimes" -Method Get
Write-Host "Piston is online. Currently installed runtimes: $($runtimes.Count)"

Write-Host "==> Fetching available packages from Piston repo..."
$avail = Invoke-RestMethod -Uri "$BaseUrl/api/v2/packages" -Method Get

$targetLangs = @("python", "java", "gcc")

foreach ($lang in $targetLangs) {
    $matches = $avail | Where-Object { $_.language -eq $lang }
    if (-not $matches) {
        Write-Warning "No package found for $lang"
        continue
    }
    $target = $matches | Select-Object -Last 1
    Write-Host "==> Installing $($target.language) version $($target.language_version)..."
    
    $body = @{
        language = $target.language
        version = $target.language_version
    } | ConvertTo-Json

    try {
        $res = Invoke-RestMethod -Uri "$BaseUrl/api/v2/packages" -Method Post -Body $body -ContentType "application/json"
        Write-Host "Install response: $($res | ConvertTo-Json -Compress)"
    } catch {
        Write-Warning "Error installing $($target.language): $_"
    }
}

Write-Host "`nInstalled runtimes after installation:"
$installed = Invoke-RestMethod -Uri "$BaseUrl/api/v2/runtimes" -Method Get
foreach ($item in $installed) {
    $aliasStr = $item.aliases -join ', '
    Write-Host ("- {0} ({1}) [aliases: {2}]" -f $item.language, $item.version, $aliasStr)
}

