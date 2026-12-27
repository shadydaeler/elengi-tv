# Privacy

Elengi TV works offline. Its [manifest](app/src/main/AndroidManifest.xml) does not request Internet access. The launcher has no analytics service, online account or remote quote feed.

## Local data

The launcher reads installed app labels and artwork to build the grid and calculate background colors. It stores Home selections, app order, launcher preferences and the time it launched each app. The last-opened line reflects launches through Home and can miss activity started elsewhere.

Clearing the launcher’s app storage resets its preferences and history. This also removes your custom layout. Android backup is disabled for the launcher.

The optional desktop installer stores the previous Home component and restore mode under `~/.elengi-tv/` on your computer. Its filename uses a device identifier to match the TV across network changes. Keep recovery files private.

## Android permissions

- Network and Wi-Fi state support connectivity indicators. Android can require location access to display a Wi-Fi name. The standalone installer does not grant location access.
- Optional remote and recovery features include accessibility and notification listener services. They require separate system approval. Basic dial navigation works without enabling them.
- The inherited secure settings permission supports privileged integrations. A regular installation does not grant it. The theme provider also requires this permission from callers.
- Boot listing and TV source permissions support specific manufacturers’ firmware.

When you open another app, its own privacy policy applies. Before filing an issue, remove account names, network details and viewing history from screenshots and logs.
