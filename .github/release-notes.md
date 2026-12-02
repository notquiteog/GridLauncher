GridLauncher 2.12.0 makes Start look and move much more like Windows Phone, and picks up the Android 17 additions that matter to a launcher.

### The big three

- **A real mosaic.** New installs open on a six-across Windows Phone grid with small, medium and wide tiles interlocking, already laid out: phone and messages, a block of small tiles, and live clock, calendar, weather and music tiles. Existing layouts are untouched; **Switch to the Windows Phone grid** in Customize Start converts a three-across layout without moving or resizing anything.
- **See-through tiles.** The Windows Phone 8.1 Start background: your wallpaper, including a live one, shows through the tiles and the page between them is solid. Off by default; one switch.
- **A weather live tile.** Temperature and sky, plus three days on a wide tile, from Open-Meteo for a town you type in. No location permission, no account, no key.

### Looks like Windows Phone

- **Segoe-metric type.** Start, All apps and settings are set in Selawik, Microsoft's open-source stand-in for Segoe UI, with the Light and Semilight weights Windows Phone leaned on. **Use the device font** switches it back.
- **Real flat tiles.** App icons are no longer cached through the system's circle or squircle mask. An adaptive icon is kept as the whole square it was designed on, so the tile takes that square's colour to its own corners and the glyph sits in the middle at Windows Phone proportions, clear of the label.
- **Accent tiles.** A new switch gives every app tile your accent colour with the app's glyph in one flat ink, the Windows Phone 8 look, and draws the same accent plates in All apps. Uses the app's monochrome layer where it publishes one.
- **No more white tiles.** An icon drawn on white (most of Google's) becomes an accent tile carrying the app's glyph, and tile text is white unless the tile is genuinely pale.
- **Square everything.** Dialogs, menus, sheets and fields lose their rounded corners.
- **Twenty accent colours**, up from six: the full Windows Phone 8 set, by name.
- **Group headers are captions, not tiles.** A group header is now one line of text over its tiles instead of a full-height coloured block.
- **No header on Start by default.** Tiles begin under the status bar, as they did on Windows Phone. **Date header on Start** brings the date back.
- **All apps letter tiles** are filled accent squares with the letter set low in the corner, and tapping one opens a full-screen **jump grid** of the whole alphabet instead of a dialog.

### Moves like Windows Phone

- **Tilt.** A pressed tile leans away under your finger instead of shrinking evenly.
- **Turnstile.** Opening an app swings the tiles away on a hinge down the left edge, feathered from the bottom up with the tapped tile last, and they swing back when you return. It can be switched off, and follows Reduce motion and Android's animation scale.

### Quality of life

- **Unpin and resize on the tile.** In edit mode every tile carries an unpin badge and a resize badge that steps small, wide, large. The full sheet is still one tap away.
- **Enter opens the first search result** in All apps.
- Dragging a tile across a group header lands on the row you dropped it on.

### Fixes

- **Tiles could be silently deleted.** An app whose icon failed to cache was dropped from the app list, and Start then removed its tile. The app now stays, and icon caching no longer races with itself.
- **Tinted icons drew nothing.** The tint filter produced fully transparent output; tinted icons are now actually drawn.
- **The system wallpaper never appeared.** A wallpaper path was recorded on first launch even when no wallpaper had been chosen, and nothing was drawn in its place.

### Android 17

- **System notification summaries.** Where Android 17 has summarised a notification, the tile shows the summary. It is held to the same rules as notification text: memory only, never written to disk.
- **Gesture haptics.** Picking up and dropping a tile is sent as gesture input, so it follows the system's own setting for that.
- **Widget hosting.** Hosted widgets are told which display they are on and when they are actually visible.

### Installation and compatibility

Requires Android 17 (API 37). Install **GridLauncher-Android17.apk**; it uses the existing release signing identity, so it updates 2.11 in place and keeps your tiles and settings. Icons are re-cached once on first launch. If you had the date header on, turn it back on in Customize Start.

The release pipeline runs unit tests, lint, Android 17 device tests and screenshot comparisons, verifies signing and alignment, and installs and launches the signed APK before publication. This release was also run by hand on an Android 17 emulator: the mosaic, see-through tiles over the system wallpaper, the live weather tile and the turnstile (slowed tenfold to photograph it) were all checked there. It has not been run on a physical phone.

See the [README](https://github.com/notquiteog/GridLauncher/blob/main/README.md) for setup, privacy controls and compatibility details.
