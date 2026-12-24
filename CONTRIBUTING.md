# Contributing

Thanks for looking at the keyboard. Issues and pull requests are welcome.

## Build

You need JDK 17 or newer and the Android SDK. `compileSdk` is 37. If `ANDROID_HOME` is unset, the build uses `~/Library/Android/sdk` or `~/Android/Sdk` when that directory exists.

```bash
git clone https://github.com/halilozel1903/android-tv-search-keyboard.git
cd android-tv-search-keyboard
./gradlew :assembleRelease :sample:assembleDebug
./gradlew :test :sample:testDebugUnitTest
./gradlew :lintRelease :sample:lintDebug
```

| Task | Purpose |
| --- | --- |
| `:assembleRelease` | Builds the library AAR. |
| `:sample:assembleDebug` | Builds the sample TV app. |
| `:test` | Runs the unit and behavior tests against the oldest supported Compose. |
| `:sample:testDebugUnitTest` | Runs the sample screen on a newer Compose. |
| `:sample:recordRoborazziDebug` | Regenerates the screenshots in `docs/images`. |

The tests run on JDK 17. Gradle downloads it when it is not installed.

The sample module is an Android TV app. Install `sample/build/outputs/apk/debug/sample-debug.apk` on a television or an Android TV emulator. Touch is not required.

## Changes

- Keep the public API in the root library, package `com.halil.ozel`, small and documented with KDoc.
- Do not intercept the system Back key. Delete stays a key on the keyboard.
- UI strings, docs, and commit messages are English.
- The Turkish layout is a character set. Its API name and on-screen label stay English (`Turkish`).
- Keep `compose` and `kotlinMinimum` in `gradle/libs.versions.toml` as low as `tv-material` allows. They become the minimum for every app that uses the library.
- Cover behavior changes with a test in `TvSearchKeyboardTest`.
- Add a `CHANGELOG.md` note for user-visible changes.

## Pull requests

Open a pull request against `main`. Describe what changed and how you checked it. GitHub Actions builds, lints, and tests the library and the sample, and checks that the library can be published.
