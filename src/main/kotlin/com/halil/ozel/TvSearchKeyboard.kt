package com.halil.ozel

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme

private val QueryHeight = 60.dp
private val ChipHeight = 36.dp
private val SectionGap = 8.dp
private val FocusedScale = 1.1f
private val PressedScale = 1.02f

/** Shortest key that still fits its glyph. */
private val MinKeyHeight = 36.dp

/**
 * Sizes the key grid for the height that is left after the query field, layout switcher, and
 * the action row. Keys stay inside 52–64dp on a full-height screen. In a shorter window, such as
 * under a top navigation bar, the gap shrinks first and then the keys, down to [MinKeyHeight], so
 * the action row stays on screen.
 */
internal fun keyboardMetrics(
    columnHeight: Dp,
    glyphRows: Int,
    showLayouts: Boolean,
): KeyboardMetrics {
    val layoutBlock = if (showLayouts) ChipHeight + SectionGap else 0.dp
    val fixed = QueryHeight + layoutBlock + SectionGap + SectionGap
    val available = (columnHeight - fixed).coerceAtLeast(0.dp)
    val bands = glyphRows + 1
    for (gap in listOf(8.dp, 6.dp, 4.dp)) {
        val gaps = gap * (glyphRows - 1).coerceAtLeast(0)
        val key = if (bands == 0) 0.dp else (available - gaps) / bands
        if (key >= 52.dp) {
            return KeyboardMetrics(keyHeight = key.coerceAtMost(64.dp), rowGap = gap)
        }
    }
    val gap = 4.dp
    val gaps = gap * (glyphRows - 1).coerceAtLeast(0)
    val key = if (bands == 0) 52.dp else ((available - gaps) / bands).coerceAtLeast(MinKeyHeight)
    return KeyboardMetrics(keyHeight = key.coerceAtMost(64.dp), rowGap = gap)
}

/**
 * The last text the keyboard reported. [sync] adopts any new value the caller passes in, such as
 * a query set from a suggestion or trimmed by the caller.
 */
private class QueryBuffer(initial: String) {
    var text: String = initial
    private var lastSeen: String = initial

    fun sync(query: String) {
        if (query != lastSeen) {
            lastSeen = query
            text = query
        }
    }
}

/**
 * Tells a hardware Enter that follows typed text, which submits the search, from an Enter that
 * presses the focused key. Some remotes send Enter for their OK button, so moving focus with the
 * D-pad hands Enter back to the keys.
 */
private class HardwareTyping {
    private var typing = false
    private var submitted = false

    fun onTyped() {
        typing = true
    }

    /** Returns true when the event belongs to a submit and must not reach the focused key. */
    fun onEnter(event: KeyEvent, submit: () -> Unit): Boolean {
        if (event.type == KeyEventType.KeyUp) return submitted.also { submitted = false }
        if (submitted) return true
        if (!typing) return false
        typing = false
        submitted = true
        submit()
        return true
    }

    fun onOtherKey(key: Key) {
        if (key in FocusKeys) typing = false
    }

    private companion object {
        val FocusKeys = setOf(
            Key.DirectionUp,
            Key.DirectionDown,
            Key.DirectionLeft,
            Key.DirectionRight,
            Key.DirectionCenter,
            Key.Tab,
        )
    }
}

internal data class KeyboardMetrics(
    val keyHeight: Dp,
    val rowGap: Dp,
) {
    fun gridHeight(rows: Int): Dp = keyHeight * rows + rowGap * (rows - 1).coerceAtLeast(0)
}

/**
 * 10-foot search keyboard for Android TV.
 *
 * The [query] is controlled by the caller. D-pad focus moves across the grid; the focused key
 * scales slightly and inverts to a light surface with dark text. Delete is its own key, and a long
 * press on it clears the query. The `&123` key swaps the letters for digits and punctuation. This
 * composable does not handle the system Back key.
 *
 * Text typed on a hardware keyboard, or on the number pad of a remote, goes into the query as
 * well. Backspace deletes, and Enter right after typing searches. Turn this off with
 * [acceptHardwareKeyboard].
 *
 * Pass [onVoiceSearch] to show a voice button. The library does not record or transcribe speech.
 * Pass [suggestions] to place a results column to the right of the keys. It is composed in the
 * caller's own theme.
 *
 * The keyboard fills the space it is given and draws no background, so place it on a dark surface
 * or pass [colors] that suit yours. The chosen layout, shift, and the symbols page survive
 * activity recreation.
 *
 * @param query Current query text.
 * @param onQueryChange Called when a key, delete, clear, or space changes the query.
 * @param onSearch Called with the current query when the search key is pressed.
 * @param modifier Modifier for the keyboard, including the suggestions column when present.
 * @param placeholder Shown inside the query field while [query] is empty.
 * @param layout Key arrangement. The selector updates an internal copy unless you also pass
 * [onLayoutChange] and keep passing the new value back in.
 * @param onLayoutChange Notified when the viewer picks another layout.
 * @param onVoiceSearch When non-null, a voice button is shown and this is invoked on press.
 * @param voiceSearchLabel Accessibility label for the voice button.
 * @param searchLabel Label for the primary search key.
 * @param spaceLabel Label for the space key.
 * @param deleteLabel Label for the delete key.
 * @param clearLabel Label for the clear key and the control inside the query field.
 * @param shiftLabel Label for the shift key. Shift stays on until it is pressed again.
 * @param symbolsLabel Label for the key that opens the digits and punctuation page.
 * @param lettersLabel Label for the same key while that page is open.
 * @param layoutLabels English labels for the layout switcher.
 * @param showLayoutSelector When false, [layout] is fixed and the switcher is hidden.
 * @param suggestions Optional content for the column to the right of the keyboard.
 * @param colors Key, field, and accent colors. Defaults suit a dark television UI.
 * @param shapes Corner shapes for keys, the field, and the search key.
 * @param requestInitialFocus When true, focus starts on the first letter key.
 * @param acceptHardwareKeyboard When true, printable keys, Backspace, and Enter from a physical
 * keyboard or remote act on the query while focus is inside the keyboard.
 * @param layouts Layouts offered by the switcher, in order. The switcher is hidden when fewer than
 * two are given.
 */
@Composable
public fun TvSearchKeyboard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    layout: TvSearchKeyboardLayout = TvSearchKeyboardLayout.Alphabetical,
    onLayoutChange: ((TvSearchKeyboardLayout) -> Unit)? = null,
    onVoiceSearch: (() -> Unit)? = null,
    voiceSearchLabel: String = "Voice search",
    searchLabel: String = "Search",
    spaceLabel: String = "Space",
    deleteLabel: String = "Delete",
    clearLabel: String = "Clear",
    shiftLabel: String = "Shift",
    symbolsLabel: String = "&123",
    lettersLabel: String = "ABC",
    layoutLabels: TvSearchKeyboardLayoutLabels = TvSearchKeyboardLayoutLabels(),
    showLayoutSelector: Boolean = true,
    suggestions: (@Composable () -> Unit)? = null,
    colors: TvSearchKeyboardColors = TvSearchKeyboardDefaults.colors(),
    shapes: TvSearchKeyboardShapes = TvSearchKeyboardDefaults.shapes(),
    requestInitialFocus: Boolean = true,
    acceptHardwareKeyboard: Boolean = true,
    layouts: List<TvSearchKeyboardLayout> = TvSearchKeyboardLayout.entries,
) {
    var currentLayout by rememberSaveable(layout) { mutableStateOf(layout) }
    var shifted by rememberSaveable { mutableStateOf(false) }
    var showSymbols by rememberSaveable { mutableStateOf(false) }
    val showLayouts = showLayoutSelector && layouts.size > 1
    val letterRows = rowsFor(currentLayout)
    val keyRows = if (showSymbols) symbolRowsFor(letterRows.columns) else letterRows
    val firstKey = remember { FocusRequester() }

    // Key events can arrive faster than the caller recomposes with the new query, for example
    // when a hardware keyboard repeats. Edits start from the last text sent out, not from a
    // [query] that may be one keystroke behind.
    val buffer = remember { QueryBuffer(query) }
    SideEffect { buffer.sync(query) }
    var clearHasFocus by remember { mutableStateOf(false) }
    val edit: ((String) -> String) -> Unit = { transform ->
        val next = transform(buffer.text)
        if (next != buffer.text) {
            buffer.text = next
            // The clear button leaves with the last character. Without a new home, focus would
            // drop out of the window and the next D-pad press would do nothing useful.
            if (next.isEmpty() && clearHasFocus) firstKey.requestFocus()
            onQueryChange(next)
        }
    }
    val hardwareTyping = remember { HardwareTyping() }

    Row(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (!acceptHardwareKeyboard) return@onPreviewKeyEvent false
                if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                    return@onPreviewKeyEvent hardwareTyping.onEnter(event) { onSearch(buffer.text) }
                }
                if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed) {
                    return@onPreviewKeyEvent false
                }
                val codePoint = event.utf16CodePoint
                when {
                    event.key == Key.Backspace -> edit(::deleteLastCodePoint)
                    appendTyped("", codePoint) != null || Character.isSpaceChar(codePoint) ->
                        edit { appendTyped(it, codePoint) ?: it }

                    else -> {
                        hardwareTyping.onOtherKey(event.key)
                        return@onPreviewKeyEvent false
                    }
                }
                hardwareTyping.onTyped()
                true
            },
    ) {
        // Only the keys use the library theme. Suggestions belong to the caller and keep theirs.
        MaterialTheme(
            colorScheme = darkColorScheme(
                surface = Color(0xFF0F0F0F),
                onSurface = colors.keyContent,
                inverseSurface = colors.keyFocusedContainer,
                inverseOnSurface = colors.keyFocusedContent,
                border = colors.actionBorder,
            ),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val metrics = keyboardMetrics(
                    columnHeight = maxHeight,
                    glyphRows = letterRows.rows.size,
                    showLayouts = showLayouts,
                )
                Column(Modifier.fillMaxSize()) {
                    QueryRow(
                        query = query,
                        placeholder = placeholder,
                        onClear = { edit { "" } },
                        onClearFocusChanged = { clearHasFocus = it },
                        onSearch = { onSearch(buffer.text) },
                        onVoiceSearch = onVoiceSearch,
                        voiceSearchLabel = voiceSearchLabel,
                        searchLabel = searchLabel,
                        clearLabel = clearLabel,
                        colors = colors,
                        shapes = shapes,
                    )
                    Spacer(Modifier.height(SectionGap))
                    if (showLayouts) {
                        LayoutSelector(
                            layouts = layouts,
                            current = currentLayout,
                            labels = layoutLabels,
                            colors = colors,
                            shapes = shapes,
                            onSelect = { next ->
                                currentLayout = next
                                showSymbols = false
                                onLayoutChange?.invoke(next)
                            },
                        )
                        Spacer(Modifier.height(SectionGap))
                    }
                    GlyphGrid(
                        keyRows = keyRows,
                        // The symbol page has fewer rows. Keeping the letter height stops the
                        // action row from jumping when the viewer toggles between pages.
                        height = metrics.gridHeight(letterRows.rows.size),
                        shifted = shifted && !showSymbols,
                        metrics = metrics,
                        firstKey = firstKey,
                        requestInitialFocus = requestInitialFocus,
                        colors = colors,
                        shapes = shapes,
                        onGlyph = { glyph ->
                            val text = glyph.rendered(shifted && !showSymbols)
                            edit { it + text }
                        },
                    )
                    Spacer(Modifier.height(SectionGap))
                    ActionRow(
                        height = metrics.keyHeight,
                        shifted = shifted,
                        onShift = { shifted = !shifted },
                        showSymbols = showSymbols,
                        onToggleSymbols = { showSymbols = !showSymbols },
                        onSpace = { edit(::appendSpace) },
                        onDelete = { edit(::deleteLastCodePoint) },
                        onClear = { edit { "" } },
                        shiftLabel = shiftLabel,
                        symbolsLabel = symbolsLabel,
                        lettersLabel = lettersLabel,
                        spaceLabel = spaceLabel,
                        deleteLabel = deleteLabel,
                        clearLabel = clearLabel,
                        colors = colors,
                        shapes = shapes,
                    )
                }
            }
        }
        if (suggestions != null) {
            Spacer(Modifier.width(32.dp))
            Box(
                modifier = Modifier
                    .weight(1.22f)
                    .fillMaxHeight(),
            ) {
                suggestions()
            }
        }
    }
}

@Composable
private fun QueryRow(
    query: String,
    placeholder: String,
    onClear: () -> Unit,
    onClearFocusChanged: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onVoiceSearch: (() -> Unit)?,
    voiceSearchLabel: String,
    searchLabel: String,
    clearLabel: String,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(QueryHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onVoiceSearch != null) {
            IconKey(
                icon = KeyboardIcons.Mic,
                contentDescription = voiceSearchLabel,
                onClick = onVoiceSearch,
                modifier = Modifier.size(QueryHeight),
                containerColor = colors.actionContainer,
                contentColor = colors.actionContent,
                colors = colors,
                shape = shapes.field,
            )
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = shapes.field,
            colors = SurfaceDefaults.colors(
                containerColor = colors.fieldContainer,
                contentColor = colors.fieldContent,
            ),
            border = Border(
                border = BorderStroke(1.dp, colors.fieldBorder),
                shape = shapes.field,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = KeyboardIcons.Search,
                    contentDescription = null,
                    tint = colors.fieldPlaceholder,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                QueryText(
                    query = query,
                    placeholder = placeholder,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                )
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    IconKey(
                        icon = KeyboardIcons.Close,
                        contentDescription = clearLabel,
                        onClick = onClear,
                        modifier = Modifier
                            .onFocusChanged { onClearFocusChanged(it.hasFocus) }
                            .size(36.dp),
                        containerColor = colors.keyContainer,
                        contentColor = colors.fieldContent,
                        colors = colors,
                        shape = CircleShape,
                        iconSize = 18.dp,
                    )
                }
            }
        }
        IconKey(
            icon = KeyboardIcons.Search,
            contentDescription = searchLabel,
            onClick = onSearch,
            modifier = Modifier.size(QueryHeight),
            containerColor = colors.primaryContainer,
            contentColor = colors.primaryContent,
            colors = colors,
            shape = shapes.primary,
            focusedContainerColor = colors.primaryFocusedContainer,
            focusedContentColor = colors.keyFocusedContent,
            iconSize = 28.dp,
        )
    }
}

@Composable
private fun QueryText(
    query: String,
    placeholder: String,
    colors: TvSearchKeyboardColors,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(query) {
        scroll.scrollTo(scroll.maxValue)
    }
    Box(modifier = modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
            Text(
                text = placeholder,
                color = colors.fieldPlaceholder,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = FontFamily.SansSerif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (query.isNotEmpty()) {
                Text(
                    text = query,
                    color = colors.fieldContent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                )
            }
            Caret(color = colors.caret)
        }
    }
}

@Composable
private fun Caret(color: Color) {
    val transition = rememberInfiniteTransition(label = "caret")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "caretAlpha",
    )
    Canvas(
        modifier = Modifier
            .padding(start = 2.dp)
            .size(width = 2.dp, height = 28.dp),
    ) {
        drawRect(color = color.copy(alpha = alpha))
    }
}

@Composable
private fun LayoutSelector(
    layouts: List<TvSearchKeyboardLayout>,
    current: TvSearchKeyboardLayout,
    labels: TvSearchKeyboardLayoutLabels,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
    onSelect: (TvSearchKeyboardLayout) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChipHeight)
            .background(colors.actionContainer, shapes.chip)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        layouts.forEach { option ->
            val selected = option == current
            Surface(
                selected = selected,
                onClick = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = SelectableSurfaceDefaults.shape(shape = shapes.chip),
                colors = SelectableSurfaceDefaults.colors(
                    containerColor = colors.chipContainer,
                    contentColor = colors.chipContent,
                    focusedContainerColor = colors.keyFocusedContainer,
                    focusedContentColor = colors.keyFocusedContent,
                    pressedContainerColor = colors.keyFocusedContainer,
                    pressedContentColor = colors.keyFocusedContent,
                    selectedContainerColor = colors.chipSelectedContainer,
                    selectedContentColor = colors.keyContent,
                    focusedSelectedContainerColor = colors.keyFocusedContainer,
                    focusedSelectedContentColor = colors.keyFocusedContent,
                    pressedSelectedContainerColor = colors.keyFocusedContainer,
                    pressedSelectedContentColor = colors.keyFocusedContent,
                ),
                scale = SelectableSurfaceDefaults.scale(
                    focusedScale = 1.04f,
                    focusedSelectedScale = 1.04f,
                    pressedScale = 1.02f,
                ),
                border = SelectableSurfaceDefaults.border(
                    border = Border.None,
                    focusedBorder = Border.None,
                    selectedBorder = Border(
                        border = BorderStroke(1.dp, colors.chipSelectedBorder),
                        shape = shapes.chip,
                    ),
                    focusedSelectedBorder = Border.None,
                ),
                glow = SelectableSurfaceDefaults.glow(
                    glow = Glow.None,
                    focusedGlow = Glow.None,
                    pressedGlow = Glow.None,
                    selectedGlow = Glow.None,
                    focusedSelectedGlow = Glow.None,
                    pressedSelectedGlow = Glow.None,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labels.labelFor(option),
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFamily = FontFamily.SansSerif,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlyphGrid(
    keyRows: KeyRows,
    height: Dp,
    shifted: Boolean,
    metrics: KeyboardMetrics,
    firstKey: FocusRequester,
    requestInitialFocus: Boolean,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
    onGlyph: (Glyph) -> Unit,
) {
    // Every layout is written left to right, also when the app runs in an RTL language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            val gap = 8.dp
            val keyWidth = (maxWidth - gap * (keyRows.columns - 1)) / keyRows.columns
            Column(verticalArrangement = Arrangement.spacedBy(metrics.rowGap)) {
                keyRows.rows.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    ) {
                        row.forEachIndexed { columnIndex, glyph ->
                            val focusModifier = if (rowIndex == 0 && columnIndex == 0) {
                                Modifier.focusRequester(firstKey)
                            } else {
                                Modifier
                            }
                            LetterKey(
                                label = glyph.rendered(shifted),
                                onClick = { onGlyph(glyph) },
                                modifier = focusModifier
                                    .width(keyWidth)
                                    .height(metrics.keyHeight),
                                colors = colors,
                                shapes = shapes,
                            )
                        }
                    }
                }
            }
            // Runs in here because BoxWithConstraints composes the keys during layout. An effect
            // further up can fire before the first key exists.
            if (requestInitialFocus) {
                LaunchedEffect(Unit) { firstKey.requestFocus() }
            }
        }
    }
}

@Composable
private fun ActionRow(
    height: Dp,
    shifted: Boolean,
    onShift: () -> Unit,
    showSymbols: Boolean,
    onToggleSymbols: () -> Unit,
    onSpace: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    shiftLabel: String,
    symbolsLabel: String,
    lettersLabel: String,
    spaceLabel: String,
    deleteLabel: String,
    clearLabel: String,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectableActionKey(
            label = shiftLabel,
            icon = if (shifted) KeyboardIcons.ShiftOn else KeyboardIcons.Shift,
            selected = shifted,
            onClick = onShift,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            colors = colors,
            shapes = shapes,
        )
        ActionKey(
            label = if (showSymbols) lettersLabel else symbolsLabel,
            onClick = onToggleSymbols,
            modifier = Modifier
                .weight(1.3f)
                .fillMaxHeight(),
            colors = colors,
            shapes = shapes,
        )
        ActionKey(
            label = spaceLabel,
            icon = KeyboardIcons.Space,
            onClick = onSpace,
            modifier = Modifier
                .weight(1.9f)
                .fillMaxHeight(),
            colors = colors,
            shapes = shapes,
        )
        ActionKey(
            label = deleteLabel,
            icon = KeyboardIcons.Backspace,
            onClick = onDelete,
            onLongClick = onClear,
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight(),
            colors = colors,
            shapes = shapes,
        )
        ActionKey(
            label = clearLabel,
            onClick = onClear,
            modifier = Modifier
                .weight(1.3f)
                .fillMaxHeight(),
            colors = colors,
            shapes = shapes,
        )
    }
}

@Composable
private fun LetterKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shapes.key),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.keyContainer,
            contentColor = colors.keyContent,
            focusedContainerColor = colors.keyFocusedContainer,
            focusedContentColor = colors.keyFocusedContent,
            pressedContainerColor = colors.keyFocusedContainer,
            pressedContentColor = colors.keyFocusedContent,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = FocusedScale,
            pressedScale = PressedScale,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border.None,
            pressedBorder = Border.None,
            disabledBorder = Border.None,
            focusedDisabledBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
            pressedGlow = Glow.None,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.SansSerif,
            )
        }
    }
}

@Composable
private fun ActionKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
    shape: Shape = shapes.key,
    icon: ImageVector? = null,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.semantics { contentDescription = label },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.actionContainer,
            contentColor = colors.actionContent,
            focusedContainerColor = colors.keyFocusedContainer,
            focusedContentColor = colors.keyFocusedContent,
            pressedContainerColor = colors.keyFocusedContainer,
            pressedContentColor = colors.keyFocusedContent,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = FocusedScale,
            pressedScale = PressedScale,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.actionBorder),
                shape = shape,
            ),
            focusedBorder = Border.None,
            pressedBorder = Border.None,
            disabledBorder = Border.None,
            focusedDisabledBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
            pressedGlow = Glow.None,
        ),
    ) {
        ActionKeyContent(label = label, icon = icon)
    }
}

@Composable
private fun SelectableActionKey(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    colors: TvSearchKeyboardColors,
    shapes: TvSearchKeyboardShapes,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
        shape = SelectableSurfaceDefaults.shape(shape = shapes.key),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = colors.actionContainer,
            contentColor = colors.actionContent,
            focusedContainerColor = colors.keyFocusedContainer,
            focusedContentColor = colors.keyFocusedContent,
            pressedContainerColor = colors.keyFocusedContainer,
            pressedContentColor = colors.keyFocusedContent,
            selectedContainerColor = colors.chipSelectedContainer,
            selectedContentColor = colors.keyContent,
            focusedSelectedContainerColor = colors.keyFocusedContainer,
            focusedSelectedContentColor = colors.keyFocusedContent,
            pressedSelectedContainerColor = colors.keyFocusedContainer,
            pressedSelectedContentColor = colors.keyFocusedContent,
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = FocusedScale,
            focusedSelectedScale = FocusedScale,
            pressedScale = PressedScale,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.actionBorder),
                shape = shapes.key,
            ),
            focusedBorder = Border.None,
            selectedBorder = Border(
                border = BorderStroke(1.5.dp, colors.chipSelectedBorder),
                shape = shapes.key,
            ),
            focusedSelectedBorder = Border.None,
        ),
        glow = SelectableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
            pressedGlow = Glow.None,
            selectedGlow = Glow.None,
            focusedSelectedGlow = Glow.None,
            pressedSelectedGlow = Glow.None,
        ),
    ) {
        ActionKeyContent(label = label, icon = icon)
    }
}

@Composable
private fun ActionKeyContent(label: String, icon: ImageVector?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
        } else {
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.SansSerif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Round or pill key that shows a single glyph. */
@Composable
private fun IconKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
    colors: TvSearchKeyboardColors,
    shape: Shape,
    focusedContainerColor: Color = colors.keyFocusedContainer,
    focusedContentColor: Color = colors.keyFocusedContent,
    iconSize: Dp = 24.dp,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
            focusedContainerColor = focusedContainerColor,
            focusedContentColor = focusedContentColor,
            pressedContainerColor = focusedContainerColor,
            pressedContentColor = focusedContentColor,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = FocusedScale,
            pressedScale = PressedScale,
        ),
        border = NoBorder,
        glow = NoGlow,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private val NoBorder
    @Composable get() = ClickableSurfaceDefaults.border(
        border = Border.None,
        focusedBorder = Border.None,
        pressedBorder = Border.None,
        disabledBorder = Border.None,
        focusedDisabledBorder = Border.None,
    )

private val NoGlow
    @Composable get() = ClickableSurfaceDefaults.glow(
        glow = Glow.None,
        focusedGlow = Glow.None,
        pressedGlow = Glow.None,
    )
