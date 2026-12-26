# Configure the launcher

Most changes use the remote. Hold OK on Home to choose apps. In All apps, hold OK to pick up a tile, use the arrows and press OK to save. This order also drives Home.

## Build defaults

Edit [config.xml](../app/src/main/res/values/config.xml) and rebuild. The file includes options inherited from CleanYourTV. Several apply only to its original layout.

| Key | Effect |
| --- | --- |
| `vertical_dial` | Enables the Elengi interface. Setting it to false restores the inherited layout. |
| `dock_apps` | Initial package ordering before the user saves a custom order. Missing packages are skipped. |
| `hidden_apps` | Packages excluded from the launcher catalog. This is separate from unchecking a Home tile. |
| `animations` / `reduced_motion` | Enable animation or simplify motion on slower devices. |
| `settings_key_scancodes` / `settings_key_keycodes` | Device-specific mappings for the optional remote helper. Review them before enabling it. |

The defaults reflect the development TV. Netflix and SmartTube are early entries when installed. The MediaTek TV center and Mi Gallery are excluded. The Sharp remote mappings include scan code 520 and Android key code 83.

## Source map

- [VerticalDial.java](../app/src/main/java/com/gathin/tvhome/VerticalDial.java) draws the Home screen, clock and grid, and handles remote navigation.
- [AppAdapter.java](../app/src/main/java/com/gathin/tvhome/AppAdapter.java) supplies artwork, color sampling and launch actions.
- [MainActivity.java](../app/src/main/java/com/gathin/tvhome/MainActivity.java) connects Home to Android lifecycle events and TV controls.
- [LastOpened.java](../app/src/main/java/com/gathin/tvhome/LastOpened.java) tracks launches from Home.
- [Config.java](../app/src/main/java/com/gathin/tvhome/Config.java) reads defaults and supported overrides.

The dial uses a 1280 × 720 coordinate system scaled to the display. Its grid uses four columns and three visible rows regardless of the inherited layout's column setting.
