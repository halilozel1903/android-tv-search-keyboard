package com.halil.ozel

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class TvSearchKeyboardTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var query by mutableStateOf("")
    private val searches = mutableListOf<String>()

    @Test
    fun focusStartsOnTheFirstKey() {
        show { Keyboard() }
        key("a").assertIsFocused()
    }

    @Test
    fun focusStartsOnTheFirstKeyWhenTheKeyboardAppearsLater() {
        var visible by mutableStateOf(false)
        show { if (visible) Keyboard() }
        visible = true
        rule.waitForIdle()
        key("a").assertIsFocused()
    }

    @Test
    fun centerTypesTheFocusedKey() {
        show { Keyboard() }
        press(key("d"), Key.DirectionCenter)
        press(key("u"), Key.DirectionCenter)
        assertEquals("du", query)
    }

    @Test
    fun clearingFromTheFieldKeepsFocusInTheKeyboard() {
        query = "Dune"
        show { Keyboard() }
        val close = rule.onNode(hasContentDescription("Clear") and hasText("Clear").not())
        press(close, Key.DirectionCenter)
        assertEquals("", query)
        assertEquals(1, rule.onAllNodes(isFocused()).fetchSemanticsNodes().size)
    }

    @Test
    fun theEndOfALongQueryStaysVisible() {
        query = "The Lord of the Rings: The Fellowship of the Rin"
        show { Keyboard() }
        press(key("g"), Key.DirectionCenter)
        assertTrue(query.endsWith("Ring"))
        val field = key(query).getUnclippedBoundsInRoot()
        val search = rule.onNodeWithContentDescription("Search").getUnclippedBoundsInRoot()
        assertTrue("query ends at ${field.right}, search starts at ${search.left}", field.right < search.left)
    }

    @Test
    fun enterAfterHardwareTypingSearches() {
        show { Keyboard() }
        press(key("a"), Key.D)
        press(key("a"), Key.U)
        press(key("a"), Key.Enter)
        assertEquals("du", query)
        assertEquals(listOf("du"), searches)
    }

    @Test
    fun enterOnAKeyStillTypesItAfterMovingFocus() {
        show { Keyboard() }
        press(key("a"), Key.D)
        press(key("a"), Key.DirectionRight)
        press(key("b"), Key.Enter)
        assertEquals("db", query)
        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun layoutShiftAndSymbolsSurviveRecreation() {
        val tester = StateRestorationTester(rule)
        tester.setContent { Keyboard() }
        press(key("QWERTY"), Key.DirectionCenter)
        press(rule.onNodeWithContentDescription("Shift"), Key.DirectionCenter)
        key("Q").assertIsDisplayed()
        tester.emulateSavedInstanceStateRestore()
        key("Q").assertIsDisplayed()
    }

    @Test
    fun suggestionsKeepTheCallersTheme() {
        var primary = Color.Unspecified
        show {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color.Red)) {
                Keyboard(suggestions = { primary = MaterialTheme.colorScheme.primary })
            }
        }
        assertEquals(Color.Red, primary)
    }

    @Test
    fun everyRowFitsUnderATopBar() {
        show { Keyboard(Modifier.height(420.dp)) }
        val space = rule.onNodeWithContentDescription("Space").getUnclippedBoundsInRoot()
        assertTrue("action row is ${space.height} tall", space.height >= 36.dp)
        assertTrue("action row ends at ${space.bottom}", space.bottom <= 420.dp)
    }

    @Test
    fun lettersReadLeftToRightInRtlLocales() {
        show {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Keyboard() }
        }
        assertTrue(key("a").getUnclippedBoundsInRoot().left < key("b").getUnclippedBoundsInRoot().left)
    }

    @Test
    fun theSwitcherOffersOnlyTheGivenLayouts() {
        show { Keyboard(layouts = listOf(TvSearchKeyboardLayout.Alphabetical, TvSearchKeyboardLayout.Qwerty)) }
        key("QWERTY").assertIsDisplayed()
        key("Turkish").assertDoesNotExist()
    }

    @Test
    fun theSwitcherIsHiddenForASingleLayout() {
        show { Keyboard(layouts = listOf(TvSearchKeyboardLayout.Alphabetical)) }
        key("Alphabetical").assertDoesNotExist()
        key("a").assertIsDisplayed()
    }

    @Test
    fun theCallerCanChangeTheLayout() {
        var layout by mutableStateOf(TvSearchKeyboardLayout.Alphabetical)
        show { TvSearchKeyboard(query, { query = it }, { searches += it }, layout = layout) }
        key("ş").assertDoesNotExist()
        layout = TvSearchKeyboardLayout.Turkish
        rule.waitForIdle()
        key("ş").assertIsDisplayed()
    }

    @Composable
    private fun Keyboard(
        modifier: Modifier = Modifier,
        layouts: List<TvSearchKeyboardLayout> = TvSearchKeyboardLayout.entries,
        suggestions: (@Composable () -> Unit)? = null,
    ) {
        TvSearchKeyboard(
            query = query,
            onQueryChange = { query = it },
            onSearch = { searches += it },
            modifier = modifier,
            layouts = layouts,
            suggestions = suggestions,
        )
    }

    private fun show(content: @Composable () -> Unit) {
        rule.setContent { Box(Modifier.size(864.dp, 500.dp)) { content() } }
    }

    private fun key(label: String): SemanticsNodeInteraction = rule.onNodeWithText(label)

    private fun press(node: SemanticsNodeInteraction, key: Key) {
        node.requestFocus()
        node.performKeyInput { pressKey(key) }
    }

}
