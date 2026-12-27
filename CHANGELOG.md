# Changelog

## 1.0.0 — Unreleased

First standalone Elengi TV release candidate, based on the Android launcher from CleanYourTV.

### Home and navigation

- A vertical app dial keeps the selected app at the top, with smaller previews below.
- Hold OK on Home to choose visible apps. Hold OK in All apps to reorder tiles.
- A full-screen 4 × 3 grid slides in from the right.
- App artwork supplies a muted background color. A translucent clock card shows the local time, weekday and date.
- Inputs, Wi-Fi and Settings are available from the icon toolbar.

### Packaging

- Added a desktop ADB installer with optional Home replacement, guarded stock launcher disabling and rollback.
- Separate release and debug application IDs allow side-by-side installation with the development launcher.
- The app runs offline. Release builds require a maintainer signature.

### Known limits

- The custom dial has English labels. Some app descriptions are available only for recognized packages.
- TV firmware controls Home selection, input switching and remote key delivery.
- Preferences from the earlier personal build stay with that installation.
