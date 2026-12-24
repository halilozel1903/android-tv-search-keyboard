# Android TV Search Keyboard

[![CI](https://github.com/halilozel1903/android-tv-search-keyboard/actions/workflows/ci.yml/badge.svg)](https://github.com/halilozel1903/android-tv-search-keyboard/actions/workflows/ci.yml)
[![JitPack](https://jitpack.io/v/halilozel1903/android-tv-search-keyboard.svg)](https://jitpack.io/#halilozel1903/android-tv-search-keyboard)
[![minSdk 23](https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white)](#requirements)
[![Compose for TV](https://img.shields.io/badge/Compose%20for%20TV-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/training/tv/playback/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-lightgrey.svg)](LICENSE)

A YouTube-style search keyboard for Android TV and Google TV, built with Compose for TV.

Compose for TV has no on-screen keyboard of its own, and the system keyboard opens on top of your results. This library is one composable that puts a query field, a D-pad friendly keyboard, and your suggestions on the same screen.

<p align="center">
  <img src="docs/images/demo.gif" alt="Typing 'dune' with the D-pad, moving into the suggestions, and picking Dune: Part Two" width="820">
</p>

## Highlights

- **Made for the remote.** Every key is reachable with the D-pad, and the focused key is easy to see from the sofa.
- **Three layouts.** Alphabetical, QWERTY, and Turkish, plus a `&123` page for titles such as *Spider-Man* or *Grey's Anatomy*.
- **Hardware keyboards.** USB and Bluetooth keyboards and remote number pads type straight into the query.
- **Your content beside the keys.** A slot for suggestions or live results, composed in your own theme.
- **Easy to adapt.** Colors, shapes, layouts, and every label are parameters.
- **Small.** No Material icons artifact and no resources to merge.

## Requirements

| | Minimum |
| --- | --- |
| `minSdk` | 23 |
| `compileSdk` | 35 |
| Android Gradle Plugin | 8.6 |
| Kotlin | 2.1, with the Compose compiler plugin |

Compose UI, Compose Foundation, and TV Material come with the library. You do not need a Compose BOM, and if you use one, its newer versions win.

## Installation

**1.** Add JitPack to `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

**2.** Add the dependency to your TV module:

```kotlin
dependencies {
    implementation("com.github.halilozel1903:android-tv-search-keyboard:1.2.0")
}
```

<details>
<summary>With a version catalog</summary>

```toml
[versions]
tvSearchKeyboard = "1.2.0"

[libraries]
tv-search-keyboard = { module = "com.github.halilozel1903:android-tv-search-keyboard", version.ref = "tvSearchKeyboard" }
```

```kotlin
implementation(libs.tv.search.keyboard)
```

</details>

## Quick start

A complete search screen:

```kotlin
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.halil.ozel.TvSearchKeyboard

class SearchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var query by rememberSaveable { mutableStateOf("") }

            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F0F0F))
                    .padding(horizontal = 48.dp, vertical = 20.dp),
            ) {
                TvSearchKeyboard(
                    query = query,
                    onQueryChange = { query = it },
                    onSearch = { text -> /* run your search */ },
                    suggestions = { /* your results for query */ },
                )
            }
        }
    }
}
```

Register it with a theme that has no action bar, otherwise the bar covers the query field:

```xml
<activity
    android:name=".SearchActivity"
    android:exported="true"
    android:theme="@android:style/Theme.Material.NoActionBar">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
    </intent-filter>
</activity>
```

Two things to know:

- **You own the query.** Every edit arrives in `onQueryChange`, and the field shows whatever you pass back as `query`.
- **You own the background.** The keyboard fills the space it is given and draws nothing behind itself. The default colors expect a dark surface.

## Recipes

### Voice search

Passing `onVoiceSearch` shows the microphone button. The library does not record audio, so start the recognizer you prefer. This one uses the system recognizer:

```kotlin
val voice = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
    result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.let { query = it }
}

TvSearchKeyboard(
    query = query,
    onQueryChange = { query = it },
    onSearch = onSearch,
    onVoiceSearch = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        try {
            voice.launch(intent)
        } catch (_: ActivityNotFoundException) {
            // This device has no speech recognizer.
        }
    },
)
```

### Choose the layouts

```kotlin
TvSearchKeyboard(
    // ...
    layout = TvSearchKeyboardLayout.Qwerty,
    layouts = listOf(TvSearchKeyboardLayout.Qwerty, TvSearchKeyboardLayout.Alphabetical),
    onLayoutChange = { /* remember the viewer's choice */ },
)
```

`layout` is the one shown first and `layouts` are the ones on offer. With a single entry the switcher disappears and the keys get its space.

### Translate the labels

Labels default to English. Pass your own strings:

```kotlin
TvSearchKeyboard(
    // ...
    placeholder = stringResource(R.string.search_hint),
    searchLabel = stringResource(R.string.search),
    clearLabel = stringResource(R.string.clear),
    layoutLabels = TvSearchKeyboardLayoutLabels(
        alphabetical = stringResource(R.string.layout_alphabetical),
    ),
)
```

Icon keys use their label as the content description, so translate `voiceSearchLabel`, `shiftLabel`, `spaceLabel`, and `deleteLabel` too.

### Match your brand

Override only the roles you need:

```kotlin
TvSearchKeyboard(
    // ...
    colors = TvSearchKeyboardDefaults.colors(
        keyFocusedContainer = Color(0xFFFFD54F),
        keyFocusedContent = Color(0xFF1A1A1A),
        primaryFocusedContainer = Color(0xFFFFD54F),
    ),
    shapes = TvSearchKeyboardDefaults.shapes(key = RoundedCornerShape(12.dp)),
)
```

| Role | Used by |
| --- | --- |
| `key*` | Letter and symbol keys. The focused colors apply to every key except search. |
| `action*` | Microphone, shift, `&123`, space, delete, clear, and the layout switcher track. |
| `field*`, `caret` | Query field, placeholder, border, and caret. |
| `primary*` | Search button. |
| `chip*` | Layout switcher segments. |

## Parameters

`query`, `onQueryChange`, and `onSearch` are required.

| Parameter | Default | Description |
| --- | --- | --- |
| `query`, `onQueryChange` | | Current text, and the callback for every edit. |
| `onSearch` | | Receives the query when the viewer presses search. |
| `modifier` | `Modifier` | Applied to the keyboard and the suggestions together. |
| `placeholder` | `"Search"` | Hint shown while the query is empty. |
| `suggestions` | `null` | Content to the right of the keys. |
| `onVoiceSearch` | `null` | Shows the microphone button when set. |
| `layout`, `onLayoutChange` | `Alphabetical` | Layout to start with, and the callback when the viewer switches. |
| `layouts` | all three | Layouts offered by the switcher, in order. |
| `showLayoutSelector` | `true` | Set to `false` to hide the switcher. |
| `requestInitialFocus` | `true` | Focuses the first key when the keyboard appears. |
| `acceptHardwareKeyboard` | `true` | Lets physical keyboards and number pads edit the query. |
| `colors`, `shapes` | `TvSearchKeyboardDefaults` | See [Match your brand](#match-your-brand). |
| `*Label`, `layoutLabels` | English | See [Translate the labels](#translate-the-labels). |

## Behavior

### Input

| Input | Result |
| --- | --- |
| D-pad and OK | Moves focus and presses the focused key. |
| Long press on delete | Clears the query. |
| Letters and digits on a hardware keyboard | Typed into the query. Backspace deletes one character. |
| Enter right after typing on a hardware keyboard | Searches. After a D-pad move, Enter presses the focused key again. |
| Back | Not handled, so your navigation stays in control. |

### Layouts

| Layout | Keys |
| --- | --- |
| `Alphabetical` | A to Z and digits in six columns, the order YouTube uses on TV. |
| `Qwerty` | English typewriter rows with a digit row. |
| `Turkish` | The full Turkish alphabet, with separate keys for `i` / `İ` and `ı` / `I`. |

Shift stays on until it is pressed again. The current layout, shift, and the symbols page survive activity recreation.

### Size

Keys are 52 to 64dp tall on a full-height screen. Under a top bar they shrink to as little as 36dp so the bottom row stays visible. Give the keyboard at least 392dp of height, or 348dp without the layout switcher.

<table>
  <tr>
    <td align="center"><img src="docs/images/search-symbols.png" alt="Symbols page while searching for Spider-Man"><br><sub>Symbols page</sub></td>
    <td align="center"><img src="docs/images/search-turkish.png" alt="Turkish layout"><br><sub>Turkish layout</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/search-qwerty.png" alt="QWERTY layout"><br><sub>QWERTY layout</sub></td>
    <td align="center"><img src="docs/images/search-empty.png" alt="No matching titles"><br><sub>Empty state in the sample</sub></td>
  </tr>
</table>

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Could not find androidx.compose.foundation:foundation:.` | A bug in 1.1.0 for apps without a Compose BOM. Update to 1.2.0. |
| `Could not find com.github.halilozel1903:android-tv-search-keyboard` | Add the JitPack repository to `settings.gradle.kts`, not to the module. |
| A title bar covers the query field | Give the activity a `NoActionBar` theme, as in [Quick start](#quick-start). |
| The keys are invisible | The background is light. Put the keyboard on a dark surface or pass your own `colors`. |
| Suggestion text is black | `suggestions` uses your theme, not the library's. Set a text color or wrap your screen in your `MaterialTheme`. |
| Focus starts somewhere else | Another component requested focus after the keyboard did. |

## Sample app

The `sample` module is a full search screen with a mock catalog, live filtering, and an empty state. Run it on a TV or an Android TV emulator:

```bash
./gradlew :sample:installDebug
```

## FAQ

**Does it work with Leanback?**
Yes. Host it in a `ComposeView` inside your fragment.

**Can I add my language?**
Layouts live in [`TvKeyboardLayouts.kt`](src/main/kotlin/com/halil/ozel/TvKeyboardLayouts.kt). Open an issue or a pull request with the alphabet and its upper-case forms.

## Contributing

Issues and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) explains how to build and test the project, and [CHANGELOG.md](CHANGELOG.md) lists what changed in each release. Please follow the [Code of Conduct](CODE_OF_CONDUCT.md).

## License

[MIT](LICENSE)
