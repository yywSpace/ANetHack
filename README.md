# ANetHack

ANetHack is a NetHack client for Android. The Android UI is written in Kotlin and
connects to the NetHack C core through JNI.

## Related projects

- https://github.com/gurrhack/NetHack-Android
- https://github.com/NetHack/NetHack
- https://github.com/StackC00ki3/Nethack-cn

## Features

**Main screen:** The main screen centers on a full-screen map and integrates the status display, message bar, command bar, and on-screen keyboard into one game interface.  
**Themes and display:** The interface supports light, dark, and system themes, immersive mode, customizable message colors, and text reflow.  
**Map rendering:** The map can be rendered as ASCII or with multiple tilesets, including custom tilesets, and can play simple map animations.  
**Map controls:** Players can drag and pinch-zoom the map, tap to move, long-press to inspect, and use Travel, Run, and Look.  
**Camera and map aids:** Camera and map aids include player following, dead-zone following, a smooth camera, map indicators, a minimap, and a full-map dialog.  
**Status and messages:** The status display shows the current game state, while the message bar can expand into a full message dialog.  
**Keyboard and commands:** The on-screen keyboard offers a standard layout with customizable keyboard layouts and user-editable command panels.  
**Information lookups:** Information lookups cover items, monsters, price identification, highlighted names in messages, and configurable menu actions.  
**Config editor:** A built-in config editor lets players edit `.nethackrc` and the wizard kit.  
**Logs:** The log interface lets players view, export, and clear dump logs, app logs, and crash logs.

## Screenshots

| ASCII map | Tile map |
| --- | --- |
| <img src="docs/screenshots/main-ascii.webp" width="260" alt="ASCII map"> | <img src="docs/screenshots/main-tiles.webp" width="260" alt="Tile map"> |

## Runtime

- Minimum supported version: Android 10 (API 29)
- Target SDK: 34

## Repository layout

- `app/src/main/cpp/NetHack` — NetHack core fork.
- `app/src/main/cpp/Lua/lua` — Lua submodule used by the core.
- `app/src/main/cpp/android` — Android window, sound, and JNI integration.
- `app/src/main/java` — Kotlin Android UI.
- `app/src/main/assets/nethackdir` — runtime data copied into the APK.

Initialize the core and Lua submodules with:

```text
git submodule update --init app/src/main/cpp/NetHack app/src/main/cpp/Lua
```

## Core branches

The fork keeps the Android and Chinese changes separate:

```text
NetHack-5.0          upstream NetHack
NetHack-5.0-and      Android integration
NetHack-5.0-cn       Chinese translation
NetHack-5.0-and-cn   Android integration on top of the Chinese branch
```

`NetHack-5.0-and-cn` is the branch used by the Chinese build. It should contain
the CN history plus one Android integration commit, not repeated cherry-picks.

## Updating the Android core

Update the upstream branch first, then rebase the Android integration commit
onto it:

```text
git -C app/src/main/cpp/NetHack fetch upstream
git -C app/src/main/cpp/NetHack switch NetHack-5.0
git -C app/src/main/cpp/NetHack merge --ff-only upstream/NetHack-5.0
git -C app/src/main/cpp/NetHack switch NetHack-5.0-and
git -C app/src/main/cpp/NetHack rebase upstream/NetHack-5.0
```

Resolve conflicts in the Android integration files if prompted and continue
the rebase. If `NetHack-5.0-and` has already been pushed, update the remote
with `--force-with-lease` after a successful rebase.

The combined `NetHack-5.0-and-cn` branch should then be updated from CN with
the following procedure, not by merging `NetHack-5.0-and` into it.

## Updating the CN core

Fetch the CN remote and rebase the Android commit onto the latest CN history:

```text
git -C app/src/main/cpp/NetHack fetch cn
git -C app/src/main/cpp/NetHack switch NetHack-5.0-and-cn
git -C app/src/main/cpp/NetHack rebase cn/Nethack-CN-5.0.0
```

Resolve conflicts in the Android integration files if prompted, then continue
with `git rebase --continue`. The Gradle asset task regenerates the bundled
data on the next build, so do not copy `nhdat` or `tile.c` by hand.

## UI language

The UI language defaults to the installed build: the Chinese package starts in
Simplified Chinese and the English package starts in English. The setting also
offers Follow system, English, and 简体中文. Changing it only affects Android
resources, not the game core language.

## Default config templates

A fresh install initializes `.nethackrc` and `wizkit` from the template for
the installed core. The Chinese core uses `nethackrc.default.zh` and
`wizkit.default.zh`; other cores use the base templates. Existing user files
are never overwritten.

## Bundled NetHack data

The game data archive is generated from the current NetHack submodule by the
`generateNetHackAssets` Gradle task. It runs the Windows NetHack makefile through
`sys/windows/GNUmakefile`, packages `dat/` into `nhdat`, and writes it to
`app/src/main/assets/nethackdir/nhdat`, and copies `symbols` and `license`
from the core `dat/` directory before `preBuild`.

The task also runs `tilemap` and writes
`app/src/main/cpp/tile.c`. It runs `tile2bmp` to create the default
tile sheet and converts it to
`app/src/main/assets/tiles/default_tiles_16x16.png`. The custom tile sheets
(`nevanda_32x32.png`, `pixelhack_32x32.png`, and overlays) are separate assets
and are not handled by this task.

These generated files are ignored by Git and must not be edited by hand:

```text
app/src/main/assets/nethackdir/nhdat
app/src/main/assets/nethackdir/symbols
app/src/main/assets/nethackdir/license
app/src/main/cpp/tile.c
app/src/main/assets/tiles/default_tiles_16x16.png
```

Requirements on the build machine:

- Windows with MSYS2 `mingw32-make` and `gcc`
- MSYS2 installed at `D:/MySoftware/mysys64`, or `MSYS2_ROOT` set to the
  installation directory. The task falls back to the default when the variable
  is unset and fails with a clear error when the path is wrong
- The Lua submodule available at `app/src/main/cpp/Lua/lua`

Other supporting files under `app/src/main/assets/nethackdir/`, such as
`sysconf` and the default configuration files are maintained directly by this
Android project. They are not generated by the task.

When updating the NetHack submodule to a branch with different `dat/` content,
run:

```text
gradlew.bat :app:generateNetHackAssets
```

or simply build normally; `preBuild` depends on the same task.

`AssetsLoader` copies bundled assets when the APK versionCode changes. When
testing a rebuilt `nhdat` with the same versionCode, clear the app data or bump
`versionCode` before installing.

## Build requirements

- Android Studio 2026.2.2
- JDK 17
- Android SDK 34
- Android NDK 28.2.13676358
- CMake 3.22.1
- Git, used to detect the core branch for package naming
- MSYS2 with `mingw32-make` and `gcc`, installed at
  `D:/MySoftware/mysys64` or pointed to by `MSYS2_ROOT`
- Initialized `app/src/main/cpp/Lua/lua` submodule

## Building from source

Clone the repository and initialize the required submodules:

```text
git clone <repository-url>
cd ANetHack
git submodule update --init app/src/main/cpp/NetHack app/src/main/cpp/Lua
```

For the Chinese build, select the combined core branch and build normally:

```text
git -C app/src/main/cpp/NetHack switch NetHack-5.0-and-cn
```

```powershell
.\gradlew.bat :app:assembleDebug
```

The package name follows the checked-out core branch:

```text
NetHack-5.0-and-cn -> com.yywspace.anethack.cn
other branches     -> com.yywspace.anethack
```

Both versions use the `ANetHack` label and can be installed side by side. 
If MSYS2 is not installed at the default path, point the build at it:

```powershell
$env:MSYS2_ROOT = "D:\path\to\msys64"
```

Build the English debug APK:

```powershell
.\gradlew.bat :app:assembleDebug
```

`generateNetHackAssets` runs before the build and generates `nhdat`,
`symbols`, `license`, `tile.c`, and the default tile sheet from the current
core checkout. To run only that step:

```powershell
.\gradlew.bat :app:generateNetHackAssets
```

The APK is written to:

```text
English: app/build/outputs/apk/debug/ANetHack-5.0.0-app3.4.0.apk
Chinese: app/build/outputs/apk/debug/ANetHack-5.0.0-app3.4.0-cn.apk
```

Install it on a connected device with:

```powershell
adb install -r -t app/build/outputs/apk/debug/ANetHack-5.0.0-app3.4.0.apk
```

Use the `-cn` filename for the Chinese package.

Use `:app:assembleMinified` or `:app:assembleRelease` for the other variants.
The Chinese variant is also selected automatically from the core branch for `assembleMinified` and `assembleRelease`.

