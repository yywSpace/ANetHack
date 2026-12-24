# Third-party notices

ANetHack is distributed under the NetHack General Public License (NGPL).
The full license text is in [LICENSE](LICENSE). The same license text is also
bundled with the game data as `app/src/main/assets/nethackdir/license`.

## NetHack

NetHack core, game data, and default tiles are copyright the NetHack
contributors and licensed under the NGPL.

- Upstream: <https://github.com/NetHack/NetHack>
- Android core fork: <https://github.com/yywSpace/NetHack>
- Chinese translation history: <https://github.com/StackC00ki3/Nethack-cn>

Android port modifications are recorded in the core fork and carry
modification notices in the modified files.

### Sound effects

The NetHack core stores its sound effects as uuencoded `.uu` files in
`sound/wav`. These are decoded during the asset build into the generated
`app/src/main/assets/sound/*.wav` files. The collection contains public-domain
(CC0) effects and effects licensed under Creative Commons Attribution 4.0
(CC BY 4.0). Per-file sources, authors, licenses, and modification notes are
copied from the core as `app/src/main/assets/sound/attributions.txt`.

## Fonts

The bundled `app/src/main/assets/fonts/monobold.ttf` is based on the
JetBrains Mono font family.

- Copyright 2020 The JetBrains Mono Project Authors
  (<https://github.com/JetBrains/JetBrainsMono>)
- License: SIL Open Font License, Version 1.1
- Full license: `app/src/main/assets/fonts/OFL.txt`
- Authors: `app/src/main/assets/fonts/AUTHORS.txt`

## Tilesets

- **Default tiles** (`default_tiles_16x16.png`): generated from the NetHack
  core; covered by the NGPL.
- **Nevanda 32x32** (`nevanda_32x32.png`): by Nevanda.
  Source: <http://nevanda.deviantart.com/art/nethack-tiles-32x32px-416691316>.
- **PixelHack 32x32** (`pixelhack_32x32.png`): by Samuel (Scunah).
  Source: <http://pixelhack.blogspot.com/>.
- **Overlay tiles** (`overlay_*.png`): carried over from the NetHack-Android
  UI baseline.

## Lua

The NetHack core bundles Lua in `app/src/main/cpp/NetHack/nhlua`.
Lua is Copyright 1994-2026 Lua.org, PUC-Rio and is licensed under the MIT
License: <https://www.lua.org/license.html>.

## Android libraries

The APK includes third-party Android libraries under the Apache License 2.0:
<https://www.apache.org/licenses/LICENSE-2.0>. Test-only dependencies are not
included in the distributed APK.

If a credit or notice is missing or incorrect, please open an issue so it can
be corrected.
