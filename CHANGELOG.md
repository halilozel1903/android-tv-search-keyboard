# Changelog

## 1.2.0

### Added

- `layouts` chooses which layouts the switcher offers, and in which order.
- Enter on a hardware keyboard searches when it is pressed right after typing.

### Changed

- Lower requirements: `compileSdk` 35, Android Gradle Plugin 8.6, and Kotlin 2.1. Version 1.1.0 needed `compileSdk` 37 and AGP 9.1.
- `suggestions` is composed in the caller's theme. It used to get the library's own `MaterialTheme`, so check text styles if you relied on that.
- The unused `tv-foundation` dependency is gone.

### Fixed

- Apps without a Compose BOM can resolve the library. In 1.1.0 they failed with `Could not find androidx.compose.foundation:foundation:.`.
- Focus moves to the first key when the clear button in the query field disappears. It used to be lost.
- The shift, space, and delete row stays visible when the keyboard sits under a top bar. Keys now shrink to 36dp instead of pushing it off screen.
- Hardware Enter no longer types the focused key after typed text.
- Letters keep their left-to-right order in RTL languages.
- The layout, shift, and symbols page survive activity recreation.
- Initial focus no longer depends on the first layout pass finishing in time.

## 1.1.0

### Added

- `&123` page with digits and punctuation, for titles such as "Spider-Man" or "Grey's Anatomy". Set its labels with `symbolsLabel` and `lettersLabel`.
- Hardware keyboard input. Printable keys and Backspace from a USB or Bluetooth keyboard, or the number pad on a remote, edit the query. Turn it off with `acceptHardwareKeyboard = false`.
- A long press on Delete clears the query.

### Changed

- YouTube-style redesign: bare glyph keys, pill-shaped field and controls, and a neutral dark palette.
- Icon buttons for voice, search, clear, shift, space, and delete, with content descriptions for screen readers.
- Segmented layout switcher.
- The search button is grey until it has focus, so focus on it is easy to see.
- Compose UI and Foundation are `api` dependencies, and the library is built in explicit API mode.

### Fixed

- JitPack builds. Earlier tags failed because JitPack injected a second `maven-publish` plugin, so the published coordinate could not be resolved.
- Key presses that arrive faster than the caller recomposes are no longer dropped.

## 1.0.0

- Publish the library from the root project. The JitPack coordinate is `com.github.halilozel1903:android-tv-search-keyboard:1.0.0`.
- README screenshots of the alphabetical search screen, the QWERTY layout, and the empty result state.

## 0.1.0

- First public release of the Android TV search keyboard.
- Alphabetical, QWERTY, and Turkish key arrangements.
- Controlled query field, search, delete, clear, space, and shift.
- Optional voice-search callback and suggestions slot.
- Dark 10-foot defaults for color and shape.
- Sample Android TV search screen.
