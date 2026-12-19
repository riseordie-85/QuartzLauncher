package com.tim.launcher

import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.foundation.Image
import androidx.compose.runtime.compositionLocalOf
import com.tim.launcher.settings.DockPosition
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tim.launcher.settings.DrawerScroll
import com.tim.launcher.settings.DrawerSort
import com.tim.launcher.settings.DockEdge
import com.tim.launcher.settings.DrawerView
import com.tim.launcher.settings.Route
import com.tim.launcher.settings.SettingsActivity
import com.tim.launcher.settings.TabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything about how the drawer looks and behaves, read from settings. */
data class DrawerLook(
    val view: DrawerView = DrawerView.ICONS,
    val scroll: DrawerScroll = DrawerScroll.VERTICAL,
    /** 0 means fit as many as the space allows. */
    val cols: Int = 0,
    val labels: Boolean = true,
    val iconScale: Float = 1f,
    val sort: DrawerSort = DrawerSort.ALPHA,
    val dividers: Boolean = false,
    val tabs: TabMode = TabMode.NONE,
    val searchSettings: Boolean = true,
    val searchContacts: Boolean = false,
    /** A strip of letters down the side to slide through (A to Z order, scrolling up and down). */
    val letters: Boolean = true,
    /** Open on the tab and spot you left. */
    val remember: Boolean = false,
)

/** How big drawer icons are (Settings › Icons and folders › Icon sizes). */
private val LocalDrawerIconScale = staticCompositionLocalOf { 1f }

/**
 * The app drawer: a card the size and place of the home card (see [CardDrawer]). Tabs (yours, or Android's
 * categories) and shortcuts run down a rail, search sits on top, and apps show as a grid, a list or swipeable
 * pages. Long-press an app and drag it out to put it on the home screen or dock.
 */
@Composable
fun AppDrawer(
    vm: HomeViewModel,
    drag: DragController,
    look: DrawerLook,
    startWithSearch: Boolean,
    onClose: () -> Unit,
    /** Always open beside the home card (unfolded): it never hides or closes. */
    pane: Boolean = false,
    /** Goes up each time the drawer should start typing (the search gesture, the top bar's search). */
    searchRequest: Int = 0,
    /** Goes up when the drawer beside the home card should clear its search (Home, Back). */
    reset: Int = 0,
) {
    val card = LocalCardStyle.current ?: return
    CardDrawer(card, vm, drag, look, startWithSearch, onClose, pane, searchRequest, reset)
}

// ---- The card look ----

/**
 * A part of the drawer card that comes in as it opens (and goes as it closes): fading in over its own stretch of the
 * opening, [start] to [start] + [length], while sliding [fromX] / [fromY] into place. Off the card, nothing.
 */
private fun Modifier.opening(
    progress: () -> Float,
    on: Boolean,
    start: Float,
    length: Float,
    fromX: Dp = 0.dp,
    fromY: Dp = 0.dp,
    closing: () -> Boolean = { false },
    /** Closing, stays where it is and only fades at the very end (the search bar's words, into the top bar's). */
    stays: Boolean = false,
): Modifier =
    if (!on) this else graphicsLayer {
        // Closing, everything leaves together first, then the card shrinks into the top bar
        val e = when {
            closing() && stays -> {
                alpha = phase(progress(), 0f, CLOSE_MELT)
                return@graphicsLayer
            }
            closing() -> phase(progress(), CLOSE_CONTENT_START, 1f - CLOSE_CONTENT_START)
            else -> phase(progress(), start, length)
        }
        alpha = e
        translationX = fromX.toPx() * (1f - e)
        translationY = fromY.toPx() * (1f - e)
    }

/** Closing: the drawer's contents fade out from here to the end (1 → this); the card then shrinks below it. */
private const val CLOSE_CONTENT_START = 0.72f

/** Closing: the last stretch (this → 0), where the black bar and its words melt into the home card's top bar. */
private const val CLOSE_MELT = 0.25f

/** The drawer card's color: black, like the top bar, so apps read well on any wallpaper. */
/** The drawer card (and Settings) is near black. */
internal val CardDrawerColor = Color(0xFF0B0B0F)

/** Set inside the drawer card: its search, tabs and letters take the card look's colors. */
private val LocalDrawerCard = staticCompositionLocalOf<CardStyle?> { null }

/**
 * The drawer as a card: the same size and place as the home card, so opening it swaps one card for the other. Search
 * across the top in the dock's color, your tabs and shortcuts down the left, apps in a grid or list, letters down the
 * right.
 */
@Composable
private fun CardDrawer(
    card: CardStyle,
    vm: HomeViewModel,
    drag: DragController,
    look: DrawerLook,
    startWithSearch: Boolean,
    onClose: () -> Unit,
    pane: Boolean,
    searchRequest: Int,
    reset: Int,
) {
    val ink = Color.White
    // Once an app is picked up, the drawer stays invisible until it closes (no flash on drop)
    var carried by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(CARD_RADIUS)
    val progress = LocalDrawerProgress.current
    val closing = LocalDrawerClosing.current
    val topBar = LocalCardTopBarRect.current
    var mine by remember { mutableStateOf(Rect.Zero) }
    CompositionLocalProvider(
        LocalLabelColor provides ink,
        LocalIconSlot provides IconSlot.DRAWER,
        LocalDrawerIconScale provides look.iconScale,
        LocalDrawerCard provides card,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // Beside the home card, it keeps to its own side (and everything below stays inside it)
                .padding(LocalCardRegion.current)
                // Carrying an app out hides the drawer until it closes; beside the home card it stays
                .graphicsLayer { alpha = if (!pane && (carried || drag.fromDrawer)) 0f else 1f }
                // A tap around the card closes it; nothing around it reaches the home screen underneath
                .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }, onLongPress = { }, onDoubleTap = { }) }
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 10.dp)
                .padding(top = 6.dp, bottom = 8.dp),
        ) {
            // Its shadow comes up with it (the home card's fades with the home card)
            if (card.shadow) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // (Closing, the home card's own shadow is already there underneath)
                            shadowElevation = if (closing()) 0f else 30.dp.toPx() * phase(progress(), 0f, 0.45f)
                            this.shape = shape
                            clip = false
                            ambientShadowColor = card.glow
                            spotShadowColor = card.glow
                        },
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { mine = it.boundsInRoot() }
                    .clip(shape)
                    .drawBehind {
                        val p = progress()
                        val bar = if (topBar != Rect.Zero && mine != Rect.Zero) topBar.translate(-mine.left, -mine.top) else null
                        if (closing() && bar != null) {
                            // Closing: the black card shrinks up into the home card's black top bar, and melts into it
                            val e = phase(p, 0f, CLOSE_CONTENT_START)
                            val r = androidx.compose.ui.geometry.lerp(bar, Rect(Offset.Zero, size), e)
                            val radius = 18.dp.toPx() + (CARD_RADIUS.toPx() - 18.dp.toPx()) * e
                            drawRoundRect(CardDrawerColor.copy(alpha = phase(p, 0f, CLOSE_MELT)), r.topLeft, r.size, CornerRadius(radius))
                        } else {
                            // Opening: turns black over the home card
                            drawRect(CardDrawerColor.copy(alpha = phase(p, 0f, 0.45f)))
                        }
                    }
                    // Taps inside don't close it, and long-presses don't reach the home screen underneath
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                DrawerBody(
                    vm, drag, look, ink, startWithSearch,
                    onPickUp = { if (!pane) carried = true }, onClose = onClose, searchRequest = searchRequest,
                    pane = pane, reset = reset,
                )
            }
        }
    }
}

/** The drawer card's search: a bar in the dock's color. Drag it down to close the drawer. */
@Composable
private fun CardSearchBar(
    query: String,
    card: CardStyle,
    focus: Boolean,
    searchRequest: Int,
    hint: String,
    modifier: Modifier,
    onClose: () -> Unit,
    onChange: (String) -> Unit,
) {
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Only a new request counts (not one from before the drawer last came back, say after folding)
    val seen = remember { searchRequest }
    LaunchedEffect(focus, searchRequest) {
        if (focus || searchRequest != seen) {
            runCatching { requester.requestFocus() }
            if (searchRequest != seen) keyboard?.show()
        }
    }
    val progress0 = LocalDrawerProgress.current
    val closing0 = LocalDrawerClosing.current
    // Closing, the words turn white like the top bar's as the bar turns black (only then is this read each frame)
    val ink = if (closing0()) {
        androidx.compose.ui.graphics.lerp(card.onDock, Color.White, 1f - phase(progress0(), CLOSE_CONTENT_START, 1f - CLOSE_CONTENT_START))
    } else {
        card.onDock
    }
    val font = labelFont()
    val style = TextStyle(color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = font)
    val progress = LocalDrawerProgress.current
    val closing = LocalDrawerClosing.current
    val dock = LocalCardDockRect.current
    var mine by remember { mutableStateOf(Rect.Zero) }
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .onGloballyPositioned { mine = it.boundsInRoot() }
            // The home card's dock lifts up and becomes this bar: its pill slides from where the dock is, reshaping
            // into the bar on the way, its border fading
            .drawBehind {
                val p = progress()
                if (closing()) {
                    // Closing: the bar stays where it is (right where the top bar is) and turns black like it, then
                    // melts into it at the end
                    val toBlack = 1f - phase(p, CLOSE_CONTENT_START, 1f - CLOSE_CONTENT_START)
                    val color = androidx.compose.ui.graphics.lerp(card.dock, CardDrawerColor, toBlack)
                    drawRoundRect(color.copy(alpha = phase(p, 0f, CLOSE_MELT)), cornerRadius = CornerRadius(BAR_RADIUS.toPx()))
                    return@drawBehind
                }
                val e = phase(p, 0f, 0.6f)
                val bar = Rect(Offset.Zero, size)
                val from = if (dock.width > 1f && dock.height > 1f && mine != Rect.Zero) dock.translate(-mine.left, -mine.top) else null
                val r = if (from != null) androidx.compose.ui.geometry.lerp(from, bar, e) else bar
                val startRadius = from?.let { minOf(it.width, it.height) / 2f } ?: BAR_RADIUS.toPx()
                val radius = startRadius + (BAR_RADIUS.toPx() - startRadius) * e
                val a = if (from != null) phase(p, 0f, 0.04f) else phase(p, 0f, 0.3f)
                drawRoundRect(card.dock.copy(alpha = a), topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(radius))
                card.dockBorder?.let {
                    val b = (1f - e) * a
                    if (b > 0.01f) {
                        // (Inside the edge, as the dock's border is)
                        val inset = r.deflate(1.dp.toPx())
                        drawRoundRect(it.copy(alpha = it.alpha * b), topLeft = inset.topLeft, size = inset.size, cornerRadius = CornerRadius((radius - 1.dp.toPx()).coerceAtLeast(0f)), style = Stroke(2.dp.toPx()))
                    }
                }
            }
            .pointerInput(Unit) {
                // Pulled down far enough, slow or fast: closes once
                var travel = 0f
                var closed = false
                detectVerticalDragGestures(
                    onDragStart = { travel = 0f; closed = false },
                    onVerticalDrag = { _, dy ->
                        travel += dy
                        if (!closed && travel > 40.dp.toPx()) {
                            closed = true
                            onClose()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    runCatching { requester.requestFocus() }
                    keyboard?.show()
                }
            }
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).opening(progress, true, 0.5f, 0.3f, fromX = (-12).dp, closing = closing, stays = true), contentAlignment = Alignment.CenterStart) {
            // (The hint is a little dim, except as it turns into the top bar's words)
            val hintAlpha = if (closing0()) 0.7f + 0.3f * (1f - phase(progress0(), CLOSE_CONTENT_START, 1f - CLOSE_CONTENT_START)) else 0.7f
            if (query.isEmpty()) Text(hint, style = style.copy(color = ink.copy(alpha = hintAlpha)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
            )
        }
        Icon(
            if (query.isEmpty()) Icons.Rounded.Search else Icons.Rounded.Close,
            contentDescription = if (query.isEmpty()) "Search" else "Clear",
            tint = ink,
            modifier = Modifier
                .opening(progress, true, 0.5f, 0.3f, closing = closing, stays = true)
                .size(48.dp)
                .clip(CircleShape)
                .clickable {
                    if (query.isEmpty()) {
                        runCatching { requester.requestFocus() }
                        keyboard?.show()
                    } else {
                        onChange("")
                    }
                }
                .padding(8.dp),
        )
    }
}

/** What one row of the drawer is: a heading or an app. */
private sealed interface Entry {
    /** [key] is unique even if the same heading were to show twice. */
    data class Heading(val text: String, val key: String) : Entry
    data class App(val app: AppEntry) : Entry
}

/**
 * Where the drawer was left: the tab, and how far each tab was scrolled (kept while Quartz runs). Used when
 * "Remember where you were" is on.
 */
private object DrawerMemory {
    var tab = "all"

    /** Tab, view and scroll direction → first item showing (or page) and how far into it. */
    val spots = HashMap<String, Pair<Int, Int>>()
}

@Composable
private fun DrawerBody(
    vm: HomeViewModel,
    drag: DragController,
    look: DrawerLook,
    ink: Color,
    startWithSearch: Boolean,
    onPickUp: () -> Unit,
    onClose: () -> Unit,
    searchRequest: Int = 0,
    pane: Boolean = false,
    reset: Int = 0,
) {
    val context = LocalContext.current
    // Read straight away (not after the first frame), so a remembered tab is there when the drawer opens
    remember { DrawerTabs.load(context); true }
    val all = vm.sortedApps
    val tabs: List<TabView> = remember(look.tabs, all, DrawerTabs.tabs.toList()) {
        val everything = TabView("all", "All apps", "all", all)
        when (look.tabs) {
            TabMode.NONE -> listOf(everything)
            TabMode.AUTO -> listOf(everything) + AppCategories.tabs(all)
            TabMode.CUSTOM -> listOf(everything) + DrawerTabs.tabs.map { t ->
                TabView(t.id, t.name, t.icon, t.apps.mapNotNull { vm.apps[it] })
            }
        }
    }
    var query by remember { mutableStateOf("") }
    var tabId by remember { mutableStateOf(if (look.remember) DrawerMemory.tab else "all") }
    val tab = tabs.firstOrNull { it.id == tabId } ?: tabs.first()
    val pick: (String) -> Unit = { id ->
        tabId = id
        DrawerMemory.tab = id
        query = ""
    }
    val card = LocalDrawerCard.current ?: return
    // Apps pinned down the side (ones since uninstalled just don't show), with or without tabs
    val shortcuts = DrawerTabs.shortcuts.mapNotNull { vm.apps[it] }

    // Search across the top, then the rail (tabs and shortcuts) beside the apps
    run {
        val progress = LocalDrawerProgress.current
        // Beside the home card the drawer stays open: opening an app (or Home, or Back) clears its search, its
        // keyboard and its cursor. (The drawer that closes keeps its words, which melt into the top bar.)
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val clearPane: () -> Unit = {
            query = ""
            focusManager.clearFocus()
            keyboard?.hide()
        }
        LaunchedEffect(reset) { if (pane && reset > 0) clearPane() }
        val close: () -> Unit = {
            if (pane) clearPane()
            onClose()
        }
        val closing = LocalDrawerClosing.current
        Column(Modifier.fillMaxSize()) {
            // The search says which tab you're in (the rail only shows icons)
            val hint = if (tab.id == "all") "Search" else "Search ${tab.name}"
            CardSearchBar(query, card, startWithSearch, searchRequest, hint, Modifier.padding(12.dp), onClose) { query = it }
            // The same gap at the bottom as around the search bar
            Row(Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp)) {
                if (look.tabs != TabMode.NONE || shortcuts.isNotEmpty()) {
                    TabRail(
                        if (look.tabs == TabMode.NONE) emptyList() else tabs,
                        tab.id, ink, look.tabs == TabMode.CUSTOM, shortcuts, { close(); vm.launch(it, null) }, close, pick,
                    )
                }
                // The apps rise in once the tabs are on their way (the letters, inside, have their own ripple)
                Box(Modifier.weight(1f).fillMaxHeight().opening(progress, true, 0.38f, 0.45f, fromY = 28.dp, closing = closing)) {
                    if (query.isNotBlank()) {
                        SearchResults(vm, drag, look, ink, query, onPickUp, close)
                    } else {
                        key(tab.id, look.view, look.scroll, look.sort, look.dividers) { AppsView(vm, drag, look, ink, tab, onPickUp, close) }
                    }
                }
            }
        }
    }
}

// ---- Tabs ----

private fun tabIcon(key: String): ImageVector =
    if (key == "all") Icons.Rounded.Apps else FolderBadges.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Apps

/**
 * The rail down the drawer card's side: your tabs as icons (the chosen one on the secondary color), a + to make a
 * new one with your own tabs, then your shortcuts. Each slides in from the left in turn as the drawer opens.
 */
@Composable
private fun TabRail(
    tabs: List<TabView>,
    selected: String,
    ink: Color,
    canAdd: Boolean,
    shortcuts: List<AppEntry>,
    onShortcut: (AppEntry) -> Unit,
    onClose: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val context = LocalContext.current
    val card = LocalDrawerCard.current ?: return
    val onSelected = Ink.on(kotlin.math.sqrt(card.secondary.luminance()))
    val progress = LocalDrawerProgress.current
    // (A long rail spreads its turns over the same time, so every item is in place when the drawer is open)
    val count = tabs.size + (if (canAdd) 1 else 0) + shortcuts.size
    val step = minOf(0.045f, 0.4f / count.coerceAtLeast(1))
    val closing = LocalDrawerClosing.current
    fun slideIn(i: Int) = Modifier.opening(progress, true, 0.26f + i * step, 0.3f, fromX = (-72).dp, closing = closing)
    Column(
        Modifier
            .fillMaxHeight()
            .width(68.dp)
            .verticalScroll(rememberScrollState())
            // The same gap from the card's edge as the search bar
            .padding(start = 12.dp, end = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEachIndexed { i, t ->
            val on = t.id == selected
            Box(
                slideIn(i)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CHIP_RADIUS))
                    .background(if (on) card.secondary else Color.Transparent)
                    .clickable { onSelect(t.id) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(tabIcon(t.icon), contentDescription = t.name, tint = if (on) onSelected else ink, modifier = Modifier.size(26.dp))
            }
        }
        if (canAdd) {
            Box(
                slideIn(tabs.size)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CHIP_RADIUS))
                    .clickable {
                        onClose()
                        SettingsActivity.open(context, route = Route.DRAWER)
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Make a tab", tint = ink, modifier = Modifier.size(26.dp))
            }
        }
        // Shortcuts: apps that open straight from here, whichever tab is showing (after a gap, no line)
        if (shortcuts.isNotEmpty()) {
            if (tabs.isNotEmpty() || canAdd) Spacer(Modifier.height(28.dp))
            shortcuts.forEachIndexed { k, app ->
                // Quartz Settings gives a spin as Settings slides in over the drawer
                val spin = remember { androidx.compose.animation.core.Animatable(0f) }
                val spinScope = rememberCoroutineScope()
                Box(
                    slideIn(tabs.size + 1 + k)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CHIP_RADIUS))
                        .clickable {
                            if (app.key == StarterApps.QUARTZ_SETTINGS) {
                                spinScope.launch {
                                    spin.snapTo(0f)
                                    spin.animateTo(1f, androidx.compose.animation.core.tween(PAGE_IN_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                                }
                            }
                            onShortcut(app)
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    StyledIcon(app, 36.dp, contentDescription = app.label, modifier = Modifier.graphicsLayer { rotationZ = spin.value * 180f })
                }
            }
        }
    }
}

// ---- Search ----

@Composable
private fun SearchResults(
    vm: HomeViewModel,
    drag: DragController,
    look: DrawerLook,
    ink: Color,
    query: String,
    onPickUp: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val apps = remember(query, vm.sortedApps) { SearchSources.apps(query, vm.sortedApps) }
    val settings = remember(query, look.searchSettings) { if (look.searchSettings) SearchSources.settings(query) else emptyList() }
    val contacts by produceState(emptyList<SearchSources.Contact>(), query, look.searchContacts) {
        value = if (look.searchContacts) withContext(Dispatchers.IO) { SearchSources.contacts(context, query) } else emptyList()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = columnsFor(look, maxWidth)
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            if (apps.isEmpty() && settings.isEmpty() && contacts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Nothing matches “$query”", color = ink.copy(alpha = 0.6f), fontSize = 15.sp, modifier = Modifier.padding(16.dp))
                }
            }
            if (apps.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Heading("Apps", ink) }
                items(apps.size, key = { "a" + apps[it].key }) { i ->
                    DrawerItem(apps[i], vm, drag, list = false, labels = look.labels, onPickUp = onPickUp, onClose = onClose)
                }
            }
            if (settings.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Heading("Settings", ink) }
                settings.forEach { s ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "s" + s.title) {
                        ResultRow(s.icon, s.title, ink) {
                            SearchSources.openSetting(context, s)
                            onClose()
                        }
                    }
                }
            }
            if (contacts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Heading("Contacts", ink) }
                contacts.forEach { c ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "c${c.id}") {
                        ResultRow(Icons.Rounded.Person, c.name, ink) {
                            SearchSources.openContact(context, c)
                            onClose()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(icon: ImageVector, title: String, ink: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CHIP_RADIUS))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(ink.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(title, color = ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Heading(text: String, ink: Color) {
    Text(
        text.uppercase(),
        color = ink.copy(alpha = 0.55f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 10.dp, top = 14.dp, bottom = 6.dp),
    )
}

// ---- Apps ----

/** Columns that fit: one per ~88dp, or your own number. */
private fun columnsFor(look: DrawerLook, width: Dp): Int =
    if (look.cols > 0) look.cols else (width / (88.dp * look.iconScale.coerceAtLeast(0.7f))).toInt().coerceIn(2, 12)

private val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())

/** The letter an app files under: its first letter, or # for numbers and symbols. */
private fun letterOf(label: String): String = label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() }?.toString() ?: "#"

/** Each letter in [list] and the row it starts at (its heading, when headings are on), in the list's order. */
private fun letterStarts(list: List<Entry>): List<Pair<String, Int>> {
    val out = LinkedHashMap<String, Int>()
    list.forEachIndexed { i, e ->
        val letter = when (e) {
            is Entry.Heading -> e.text
            is Entry.App -> letterOf(e.app.label)
        }
        if (letter !in out) out[letter] = i
    }
    return out.map { it.key to it.value }
}

/** The tab's apps in the chosen order, with headings between letters (A to Z) or months (newest first). */
private fun entries(apps: List<AppEntry>, look: DrawerLook): List<Entry> {
    val sorted = when (look.sort) {
        DrawerSort.INSTALLED -> apps.sortedByDescending { it.installed }
        // Numbers and symbols (#) all go first, so they're one group the letter strip can reach
        else -> apps.sortedWith(compareBy<AppEntry>({ letterOf(it.label) != "#" }, { it.label.lowercase() }))
    }
    if (!look.dividers) return sorted.map { Entry.App(it) }
    val out = ArrayList<Entry>()
    var last: String? = null
    sorted.forEach { app ->
        val head = when (look.sort) {
            DrawerSort.INSTALLED -> if (app.installed > 0) monthFormat.format(Date(app.installed)) else "Earlier"
            else -> letterOf(app.label)
        }
        if (head != last) {
            out += Entry.Heading(head, "h${out.size}:$head")
            last = head
        }
        out += Entry.App(app)
    }
    return out
}

@Composable
private fun AppsView(
    vm: HomeViewModel,
    drag: DragController,
    look: DrawerLook,
    ink: Color,
    tab: TabView,
    onPickUp: () -> Unit,
    onClose: () -> Unit,
) {
    val list = remember(tab, look.sort, look.dividers) { entries(tab.apps, look) }
    if (tab.apps.isEmpty()) {
        Text(
            if (tab.id == "all") "No apps yet" else "This tab is empty. Add apps to it in Settings › App drawer.",
            color = ink.copy(alpha = 0.6f),
            fontSize = 15.sp,
            modifier = Modifier.padding(20.dp),
        )
        return
    }
    // Where this tab was left (the caller keys this view by tab and view, so each starts from its own spot)
    val spotKey = "${tab.id}|${look.view}|${look.scroll}|${look.sort}|${look.dividers}"
    val start = remember { if (look.remember) DrawerMemory.spots[spotKey] else null }
    val listState = remember { LazyListState(start?.first ?: 0, start?.second ?: 0) }
    val gridState = remember { LazyGridState(start?.first ?: 0, start?.second ?: 0) }
    val pager = remember { arrayOfNulls<PagerState>(1) }
    DisposableEffect(Unit) {
        onDispose {
            DrawerMemory.spots[spotKey] = when {
                look.view == DrawerView.LIST -> listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                look.scroll == DrawerScroll.HORIZONTAL -> (pager[0]?.currentPage ?: 0) to 0
                else -> gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
            }
        }
    }
    val scope = rememberCoroutineScope()
    val under = 0.dp
    // Letters to slide through: only in A to Z order, scrolling up and down
    val starts = remember(list) { letterStarts(list) }
    val vertical = look.view == DrawerView.LIST || look.scroll != DrawerScroll.HORIZONTAL
    val showLetters = look.letters && vertical && look.sort != DrawerSort.INSTALLED && starts.size > 1
    var scrub by remember { mutableStateOf<Pair<String, Float>?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = columnsFor(look, maxWidth - if (showLetters) LetterStripWidth else 0.dp)
        // Read here: inside the Row and Box below, BoxWithConstraints' maxHeight can't be reached without its scope
        val fullHeight = maxHeight
        val letterStrip: @Composable () -> Unit = {
            Box(Modifier.fillMaxHeight().padding(end = 4.dp)) { LetterStrip(starts.map { it.first }, ink, onPick = { i, y ->
                scrub = starts[i].first to y
                val row = starts[i].second
                scope.launch {
                    if (look.view == DrawerView.LIST) listState.scrollToItem(row) else gridState.scrollToItem(row)
                }
            }, onDone = { scrub = null }) }
        }
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    look.view == DrawerView.LIST -> LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp + under)) {
                        items(list, key = { e -> if (e is Entry.App) e.app.key else (e as Entry.Heading).key }) { e ->
                            when (e) {
                                is Entry.Heading -> Heading(e.text, ink)
                                is Entry.App -> DrawerItem(e.app, vm, drag, list = true, labels = true, onPickUp = onPickUp, onClose = onClose)
                            }
                        }
                    }
                    look.scroll == DrawerScroll.HORIZONTAL -> {
                        // Pages of apps you swipe through sideways; headings don't apply here
                        // A row is the icon plus its padding and label (104dp at normal size); only the icon part scales
                        val rows = (fullHeight / (52.dp + 52.dp * look.iconScale)).toInt().coerceAtLeast(1)
                        val perPage = (rows * cols).coerceAtLeast(1)
                        val apps = list.filterIsInstance<Entry.App>().map { it.app }
                        val pageCount = (apps.size + perPage - 1) / perPage
                        val pagerState = rememberPagerState(initialPage = (start?.first ?: 0).coerceIn(0, (pageCount - 1).coerceAtLeast(0))) {
                            pageCount.coerceAtLeast(1)
                        }
                        pager[0] = pagerState
                        Column(Modifier.fillMaxSize().padding(bottom = under)) {
                            HorizontalPager(pagerState, Modifier.weight(1f).fillMaxWidth()) { page ->
                                Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                                    apps.drop(page * perPage).take(perPage).chunked(cols).forEach { row ->
                                        Row(Modifier.fillMaxWidth()) {
                                            row.forEach { app ->
                                                Box(Modifier.weight(1f)) {
                                                    DrawerItem(app, vm, drag, list = false, labels = look.labels, onPickUp = onPickUp, onClose = onClose)
                                                }
                                            }
                                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                            if (pageCount > 1) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
                                    repeat(pageCount) { i ->
                                        Box(
                                            Modifier
                                                .padding(horizontal = 4.dp)
                                                .size(if (i == pagerState.currentPage) 8.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(ink.copy(alpha = if (i == pagerState.currentPage) 0.9f else 0.4f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize(),
                        state = gridState,
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp + under),
                    ) {
                        list.forEach { e ->
                            when (e) {
                                is Entry.Heading -> item(span = { GridItemSpan(maxLineSpan) }, key = e.key) { Heading(e.text, ink) }
                                is Entry.App -> item(key = e.app.key) {
                                    DrawerItem(e.app, vm, drag, list = false, labels = look.labels, onPickUp = onPickUp, onClose = onClose)
                                }
                            }
                        }
                    }
                }
                // The letter you're on, big, beside your finger
                scrub?.let { (letter, y) ->
                    val density = LocalDensity.current
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset { IntOffset(0, (y - with(density) { 32.dp.toPx() }).roundToInt().coerceAtLeast(0)) }
                            .padding(horizontal = 14.dp)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ink.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(letter, color = if (ink.luminance() > 0.5f) Color(0xFF1E1D24) else Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (showLetters) letterStrip()
        }
    }
}

private val LetterStripWidth = 26.dp

/**
 * A firm click for each new letter as you slide along the strip: stronger than Android's text-handle tick, which
 * was hard to feel. Played as touch feedback, so it follows your phone's touch vibration setting.
 */
@Composable
private fun rememberLetterTick(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = runCatching { context.getSystemService(VibratorManager::class.java)?.defaultVibrator }.getOrNull()
            ?.takeIf { it.hasVibrator() }
        val effect = vibrator?.let { v ->
            if (v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f).compose()
            } else {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            }
        }
        val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
        val play: () -> Unit = { if (vibrator != null && effect != null) runCatching { vibrator.vibrate(effect, touch) } }
        play
    }
}

/**
 * The letters down the side of the drawer. Touch one, or slide along them, to jump to the apps starting with that
 * letter. [onPick] gets the letter and how far down the strip your finger is; [onDone] when you let go.
 */
@Composable
private fun LetterStrip(letters: List<String>, ink: Color, onPick: (Int, Float) -> Unit, onDone: () -> Unit) {
    val tick = rememberLetterTick()
    // On the drawer card the letters are bold and bright
    val bold = LocalDrawerCard.current != null
    val progress = LocalDrawerProgress.current
    val closing = LocalDrawerClosing.current
    // ...and the one under your finger takes the secondary color
    val accent = LocalDrawerCard.current?.secondary
    var active by remember { mutableStateOf<Int?>(null) }
    val pick by rememberUpdatedState(onPick)
    val done by rememberUpdatedState(onDone)
    BoxWithConstraints(
        Modifier
            .fillMaxHeight()
            .width(LetterStripWidth)
            // Keep Android's back swipe from taking a slide along the letters at the screen edge
            .systemGestureExclusion()
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun at(y: Float) = ((y / size.height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                    fun touch(y: Float) {
                        val i = at(y)
                        if (i != active) {
                            active = i
                            tick()
                        }
                        pick(i, y.coerceIn(0f, size.height.toFloat()))
                    }
                    try {
                        touch(down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            touch(change.position.y)
                        }
                    } finally {
                        // Also when the slide is cut short, so the big letter never stays up
                        active = null
                        done()
                    }
                }
            },
    ) {
        // Letters shrink to fit a short drawer
        val each = maxHeight / letters.size.coerceAtLeast(1)
        val font = with(LocalDensity.current) { (each * 0.62f).coerceIn(7.dp, 12.dp).toSp() }
        // Each letter gets an equal band, the same bands touches are matched to
        Column(Modifier.fillMaxSize()) {
            letters.forEachIndexed { i, letter ->
                val on = i == active
                // On the card the letters ripple in from the right, top to bottom
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .opening(progress, bold, 0.42f + i * (0.3f / letters.size.coerceAtLeast(1)), 0.22f, fromX = 36.dp, closing = closing),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        letter,
                        color = if (on && accent != null) accent else ink.copy(alpha = if (on || bold) 1f else 0.6f),
                        fontSize = font,
                        lineHeight = font,
                        fontWeight = if (on || bold) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * One app in the drawer: tap to open, long-press and move your finger to carry it to the home screen or dock.
 * Long-press and let go without carrying it off for its menu (app info, uninstall, add to home).
 */
@Composable
private fun DrawerItem(
    app: AppEntry,
    vm: HomeViewModel,
    drag: DragController,
    list: Boolean,
    labels: Boolean,
    onPickUp: () -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Where the item is, worked out only when it's needed (tap, pick up) rather than on every frame of a scroll
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    fun bounds(): Rect = placed[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
    var lifted by remember { mutableStateOf(false) }
    val gestures = Modifier
        .onGloballyPositioned { placed[0] = it }
        .clip(RoundedCornerShape(16.dp))
        // A mouse's right click opens the app's menu at once
        .onRightClick { drag.appMenu = app.key to null }
        .pointerInput(app.key) {
            detectTapGestures(
                onTap = {
                    vm.launch(app, bounds().toAndroidRect())
                    onClose()
                },
                onLongPress = { }, // long press picks the app up instead
            )
        }
        .pointerInput(app.key) {
            val carryAfter = 24.dp.toPx()
            var startAt = Offset.Zero
            var travel = Offset.Zero
            var carrying = false
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    lifted = true
                    startAt = bounds().topLeft + local
                    travel = Offset.Zero
                    carrying = false
                },
                onDrag = { change, amount ->
                    change.consume()
                    travel += amount
                    if (carrying) {
                        drag.moveBy(amount)
                    } else if (travel.getDistance() > carryAfter) {
                        carrying = true
                        onPickUp()
                        drag.startFromDrawer(app.key, startAt + travel)
                    }
                },
                onDragEnd = {
                    lifted = false
                    if (carrying) {
                        drag.drop(vm)
                        onClose()
                    } else {
                        // Held and let go without carrying it off: its menu (app info, uninstall, add to home)
                        drag.appMenu = app.key to null
                    }
                },
                onDragCancel = {
                    lifted = false
                    if (carrying) {
                        drag.cancel()
                        onClose()
                    }
                },
            )
        }
        .graphicsLayer {
            val scale = if (lifted) 1.06f else 1f
            scaleX = scale
            scaleY = scale
        }
    if (list) {
        Row(
            gestures.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StyledIcon(app, 40.dp)
            Spacer(Modifier.width(14.dp))
            Text(app.label, color = LocalLabelColor.current, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = labelFont())
        }
    } else {
        Box(gestures.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            AppIcon(app = app, size = 52.dp * LocalDrawerIconScale.current, showLabel = labels)
        }
    }
}
