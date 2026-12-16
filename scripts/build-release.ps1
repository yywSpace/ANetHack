$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not $env:JAVA_HOME -and (Test-Path "$env:USERPROFILE\.jdks\ms-21.0.12")) {
    $env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.12"
    $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}

$core = "app/src/main/cpp/NetHack"
$outputDir = Join-Path $root "app/release"
$versionLine = Select-String -Path "app/build.gradle.kts" -Pattern 'versionName\s*=\s*"([^"]+)"' |
    Select-Object -First 1
if (-not $versionLine) {
    throw "Could not read versionName from app/build.gradle.kts"
}
$version = $versionLine.Matches[0].Groups[1].Value

if (-not (Test-Path (Join-Path $root "keystore.properties"))) {
    throw "keystore.properties is missing. Configure release signing before building."
}
if (git -C $core status --porcelain) {
    throw "The core submodule has uncommitted changes; commit or stash them first."
}

function Use-CoreBranch([string]$branch) {
    git -C $core rev-parse --verify --quiet "refs/heads/$branch" | Out-Null
    if ($LASTEXITCODE -ne 0) {
        git -C $core fetch origin $branch
        if ($LASTEXITCODE -ne 0) {
            throw "Could not fetch core branch $branch"
        }
        git -C $core checkout -B $branch "origin/$branch"
    } else {
        git -C $core checkout $branch
    }
    if ($LASTEXITCODE -ne 0) {
        throw "Could not switch core branch to $branch"
    }
}

function Build-Variant([string]$branch, [string]$suffix) {
    Use-CoreBranch $branch
    & .\gradlew.bat :app:assembleRelease
    if ($LASTEXITCODE -ne 0) {
        throw "Release build failed for $branch"
    }
    $name = "ANetHack-$version$suffix.apk"
    $source = Join-Path $root "app/build/outputs/apk/release/$name"
    if (-not (Test-Path $source)) {
        throw "Expected release APK was not produced: $source"
    }
    New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
    $target = Join-Path $outputDir $name
    Copy-Item -LiteralPath $source -Destination $target -Force
    $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLower()
    "$hash  $name" | Set-Content -LiteralPath "$target.sha256" -Encoding ascii
    Write-Output "$name  $hash"
}

$originalBranch = (git -C $core branch --show-current | Out-String).Trim()
try {
    Build-Variant "NetHack-5.0-and" ""
    Build-Variant "NetHack-5.0-and-cn" "-cn"
} finally {
    if ($originalBranch) {
        git -C $core checkout $originalBranch | Out-Null
    }
}

Write-Output "Release APKs written to $outputDir"
