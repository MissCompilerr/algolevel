param(
    [string]$BaseUrl = "http://localhost:2000"
)

$ErrorActionPreference = "Stop"

# Pinned modern runtime versions from Piston's official package index:
# - python 3.10.0 (supports structural pattern matching match/case & X | Y types)
# - java 15.0.2 (latest in upstream Piston package index)
# - gcc 10.2.0 (supports C++20)
$PinnedVersions = @{
    "python" = if ($env:PISTON_PYTHON_VERSION) { $env:PISTON_PYTHON_VERSION } else { "3.10.0" }
    "java"   = if ($env:PISTON_JAVA_VERSION)   { $env:PISTON_JAVA_VERSION }   else { "15.0.2" }
    "gcc"    = if ($env:PISTON_GCC_VERSION)    { $env:PISTON_GCC_VERSION }    else { "10.2.0" }
}

Write-Host "==> Checking Piston at $BaseUrl..."
$runtimes = Invoke-RestMethod -Uri "$BaseUrl/api/v2/runtimes" -Method Get
Write-Host "Piston is online. Currently installed runtimes: $($runtimes.Count)"

Write-Host "==> Fetching available packages from Piston repo..."
$avail = Invoke-RestMethod -Uri "$BaseUrl/api/v2/packages" -Method Get

foreach ($lang in @("python", "java", "gcc")) {
    $matches = $avail | Where-Object { $_.language -eq $lang }
    if (-not $matches) {
        Write-Warning "No package found for $lang"
        continue
    }

    $pinned = $PinnedVersions[$lang]
    $target = $matches | Where-Object { $_.language_version -eq $pinned } | Select-Object -First 1
    if (-not $target) {
        $target = $matches | Sort-Object { [version]($_.language_version -replace '[^0-9\.]', '') } | Select-Object -Last 1
    }

    Write-Host "==> Installing $($target.language) version $($target.language_version)..."
    $body = @{
        language = $target.language
        version  = $target.language_version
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
