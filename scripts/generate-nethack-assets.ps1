param(
    [string]$Msys2Root = $(if ($env:MSYS2_ROOT) { $env:MSYS2_ROOT } else { "D:\MySoftware\mysys64" }),
    [switch]$KeepStage
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$core = Join-Path $projectRoot "app\src\main\cpp\NetHack"
$assetsDir = Join-Path $projectRoot "app\src\main\assets\nethackdir"
$stage = Join-Path $core ".nhdat-build"
$makeExe = Join-Path $Msys2Root "mingw64\bin\mingw32-make.exe"
$gccExe = Join-Path $Msys2Root "mingw64\bin\gcc.exe"

if (-not (Test-Path -LiteralPath $makeExe -PathType Leaf) -or
    -not (Test-Path -LiteralPath $gccExe -PathType Leaf)) {
    throw "MSYS2 not found at $Msys2Root; set MSYS2_ROOT or edit the script default"
}

try {
    if (Test-Path -LiteralPath $stage) {
        Remove-Item -LiteralPath $stage -Recurse -Force
    }
    New-Item -ItemType Directory -Path $stage -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $core "sys\windows\GNUmakefile") `
        -Destination (Join-Path $stage "GNUmakefile") -Force

    # Windows GNUmakefile expects the Lua sources under lib/lua-5.4.8.
    $luaRoot = Join-Path $core "lib\lua-5.4.8"
    New-Item -ItemType Directory -Path $luaRoot -Force | Out-Null
    $luaLink = Join-Path $luaRoot "src"
    if (-not (Test-Path -LiteralPath $luaLink)) {
        $luaDir = Join-Path (Split-Path -Parent $core) "Lua\lua"
        & cmd.exe /c "mklink /J `"$luaLink`" `"$luaDir`"" | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw "Could not create Lua junction: $luaLink"
        }
    }

    $oldPath = $env:PATH
    $env:PATH = "$Msys2Root\usr\bin;$Msys2Root\mingw64\bin;$oldPath"
    Push-Location -LiteralPath $stage
    try {
        & $makeExe -f GNUmakefile dlb tilemap "../win/win32/tiles.bmp"
        if ($LASTEXITCODE -ne 0) {
            throw "NetHack asset build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
        $env:PATH = $oldPath
    }

    $built = Get-ChildItem -LiteralPath (Join-Path $core "binary") `
        -Filter "nhdat*" -File |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if (-not $built) {
        throw "nhdat was not generated"
    }

    New-Item -ItemType Directory -Path $assetsDir -Force | Out-Null
    New-Item -ItemType Directory -Path (Join-Path $projectRoot "app\src\main\cpp") -Force | Out-Null
    New-Item -ItemType Directory -Path (Join-Path $projectRoot "app\src\main\assets\tiles") -Force | Out-Null

    Copy-Item -LiteralPath $built.FullName -Destination (Join-Path $assetsDir "nhdat") -Force
    Copy-Item -LiteralPath (Join-Path $core "dat\symbols") `
        -Destination (Join-Path $assetsDir "symbols") -Force
    Copy-Item -LiteralPath (Join-Path $core "dat\license") `
        -Destination (Join-Path $assetsDir "license") -Force

    # tilemap writes into core src/, which CMake also globs; move it out.
    $sourceTile = Join-Path $core "src\tile.c"
    if (-not (Test-Path -LiteralPath $sourceTile)) {
        throw "tile.c was not generated"
    }
    Move-Item -LiteralPath $sourceTile `
        -Destination (Join-Path $projectRoot "app\src\main\cpp\tile.c") -Force

    Add-Type -AssemblyName System.Drawing
    $tiles = [System.Drawing.Image]::FromFile((Join-Path $core "win\win32\tiles.bmp"))
    if (-not $tiles) {
        throw "tiles.bmp could not be read"
    }
    try {
        $tiles.Save(
            (Join-Path $projectRoot "app\src\main\assets\tiles\default_tiles_16x16.png"),
            [System.Drawing.Imaging.ImageFormat]::Png
        )
    } finally {
        $tiles.Dispose()
    }
    Write-Output "NetHack assets generated."
} finally {
    if (-not $KeepStage -and (Test-Path -LiteralPath $stage)) {
        Remove-Item -LiteralPath $stage -Recurse -Force
    }
}
