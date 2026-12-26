# Contributing to Elengi TV

Start with the [build instructions](README.md#build-your-own) and [source map](docs/CONFIGURATION.md#source-map). Use a short branch from `main` and keep each pull request focused on one behavior.

## Before opening a pull request

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug assembleRelease
```

Use `.\gradlew.bat` on Windows. Inspect `app/build/reports/lint-results-release.html` and avoid adding warnings. Include regression tests for logic changes where practical. Keep the app usable offline and avoid blocking the UI thread.

For interface changes, include before and after screenshots and describe the remote sequence. Check Home selection, a short OK press, a held OK press, the last partially filled grid row, Back, and return from another app. Check both normal and reduced motion when changing animations. State whether you used an emulator, injected keys or a physical remote.

## Scope and attribution

Elengi TV focuses on the Android launcher. Keep device cleanup scripts, private backups, local SDK paths, signing keys and APKs out of commits. Preserve upstream notices and include licenses for new fonts or artwork. Contributions are accepted under the [MIT license](LICENSE).

Use the [security reporting process](SECURITY.md) for sensitive issues.
