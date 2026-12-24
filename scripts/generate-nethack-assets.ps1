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

    # Prepare the generated sound directory, clear stale output, and copy attributions.
    $soundSource = Join-Path $core "sound\wav"
    $soundAssets = Join-Path $projectRoot "app\src\main\assets\sound"
    New-Item -ItemType Directory -Path $soundAssets -Force | Out-Null
    Get-ChildItem -LiteralPath $soundAssets -File | Where-Object {
        $_.Extension -eq ".wav" -or $_.Name -eq "attributions.txt"
    } | Remove-Item -Force
    Copy-Item -LiteralPath (Join-Path $soundSource "attributions.txt") `
        -Destination (Join-Path $soundAssets "attributions.txt") -Force

    # Build uudecode.c and run NetHack's uu2wav.cmd to decode the sound effects.
    $encodedSounds = @(Get-ChildItem -LiteralPath $soundSource -Filter "*.uu" -File)
    $decoderDir = Join-Path $stage "sound\wav"
    $decoderUtilDir = Join-Path $stage "util"
    New-Item -ItemType Directory -Path $decoderDir, $decoderUtilDir -Force | Out-Null
    Get-ChildItem -LiteralPath $soundSource -Filter "*.uu" -File |
        Copy-Item -Destination $decoderDir
    Copy-Item -LiteralPath (Join-Path $soundSource "uu2wav.cmd") `
        -Destination $decoderDir -Force
    & $gccExe -O2 -o (Join-Path $decoderUtilDir "uudecode.exe") `
        (Join-Path $core "sys\share\uudecode.c")
    if ($LASTEXITCODE -ne 0) {
        throw "NetHack uudecode build failed with exit code $LASTEXITCODE"
    }
    Push-Location -LiteralPath $decoderDir
    try {
        & cmd.exe /c "uu2wav.cmd >nul 2>&1"
        if ($LASTEXITCODE -ne 0) {
            throw "NetHack sound decoding failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
    $decodedSounds = @(Get-ChildItem -LiteralPath $decoderDir -Filter "*.wav" -File)
    if ($decodedSounds.Count -ne $encodedSounds.Count) {
        throw "NetHack sound decoding produced $($decodedSounds.Count) WAV files, expected $($encodedSounds.Count)"
    }
    $decodedSounds | Copy-Item -Destination $soundAssets -Force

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
