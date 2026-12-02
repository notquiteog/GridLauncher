GridLauncher 2.12.0 makes Start look and move much more like Windows Phone, and picks up the Android 17 additions that matter to a launcher.

### Looks like Windows Phone

- **Segoe-metric type.** Start, All apps and settings are set in Selawik, Microsoft's open-source stand-in for Segoe UI, with the Light and Semilight weights Windows Phone leaned on. **Use the device font** switches it back.
- **Real flat tiles.** App icons are no longer cached through the system's circle or squircle mask. An adaptive icon is kept as the whole square it was designed on, so the tile takes that square's colour to its own corners and the glyph sits in the middle at Windows Phone proportions, clear of the label.
- **Accent tiles.** A new switch gives every app tile your accent colour with the app's glyph in one flat ink, the Windows Phone 8 look, and draws the same accent plates in All apps. Uses the app's monochrome layer where it publishes one.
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

### Android 17

- **System notification summaries.** Where Android 17 has summarised a notification, the tile shows the summary. It is held to the same rules as notification text: memory only, never written to disk.
- **Gesture haptics.** Picking up and dropping a tile is sent as gesture input, so it follows the system's own setting for that.
- **Widget hosting.** Hosted widgets are told which display they are on and when they are actually visible.

### Installation and compatibility

Requires Android 17 (API 37). Install **GridLauncher-Android17.apk**; it uses the existing release signing identity, so it updates 2.11 in place and keeps your tiles and settings. Icons are re-cached once on first launch. If you had the date header on, turn it back on in Customize Start.

The release pipeline runs unit tests, lint, Android 17 device tests and screenshot comparisons, verifies signing and alignment, and installs and launches the signed APK before publication. Motion is covered by unit tests of its geometry and a device test of the tilt direction; it has not been filmed on hardware.

See the [README](https://github.com/notquiteog/GridLauncher/blob/main/README.md) for setup, privacy controls and compatibility details.
