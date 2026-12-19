@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.tim.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.launch
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import com.tim.launcher.settings.TopBar
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tim.launcher.settings.ButtonEnd
import com.tim.launcher.settings.ButtonIcon
import com.tim.launcher.settings.DockAlign
import com.tim.launcher.settings.DockPosition
import com.tim.launcher.ui.Q
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import kotlinx.coroutines.flow.drop

/*
 * The layout engine. Every screen is the same frame: your pages, the page dots, and the dock on whichever edge
 * you chose. What changes per screen is how pages are shown:
 *  - phone, cover screen, tablet: one page at a time, the same columns and rows whichever way it's held (the
 *    cells just change shape), so everything stays where you put it and can be moved as usual.
 *  - unfolded: your pages as one strip, two neighbors at a time, split at the hinge.
 *  - unfolded and turned upright: one page at a time, with the same columns and rows as each page of the strip.
 */

private const val HINGE_GAP_DP = 24
private val REFLOW_CELL = 92.dp

@Composable
fun HomeLayout(screen: ScreenState, vm: HomeViewModel, drag: DragController, showHint: Boolean, split: Boolean = false) {
    val look = LocalHomeLook.current
    // Beside the drawer card, the home card is the cover screen's home screen: same pages, grid and dock
    val unfolded = screen.posture == Posture.UNFOLDED && !split
    val tall = screen.heightDp > screen.widthDp
    // The unfolded screen's own layout (the cover doesn't carry over): its own pages, apps, dock and widgets
    val own = unfolded && vm.board == Board.INNER
    val dock = if (unfolded && !own) unfoldedDock(vm) else coverDock(vm)
    // On the card, the dock shows which page you're on while the pages move (no dots)
    val motion = remember { PageMotion() }
    val bubbleDock = LocalCardStyle.current != null && look.dockPosition != DockPosition.NONE &&
        (dock.any { vm.keyAt(it) != null } || look.button != null)

    CompositionLocalProvider(LocalPageMotion provides motion) {
    HomeFrame(dock, vm, drag) {
        if (showHint) HintLine()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                // One page at a time in its own grid, which stays as you set it whichever way you hold it
                own -> SinglePages(screen, vm, drag, allowFlip = false)
                unfolded && !tall -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // A side dock takes room from one half, so then the two pages split what's left evenly;
                    // otherwise they split exactly at the hinge
                    val sideDock = look.dockPosition.let { it == DockPosition.LEFT || it == DockPosition.RIGHT }
                    val half = if (sideDock) (maxWidth - HINGE_GAP_DP.dp) / 2 else halfWidth(screen, maxWidth)
                    StripPages(screen, vm, drag, half)
                }
                // Turned upright: one page at a time, same grid
                else -> SinglePages(screen, vm, drag)
            }
        }
        if (!bubbleDock) PageDots(vm.pages, vm.currentPage)
    }
    }
}

// ---- Frame and dock ----

/** The home card (see [CardFrame]); nothing without one. */
@Composable
private fun HomeFrame(dock: List<SlotRef>, vm: HomeViewModel, drag: DragController, content: @Composable ColumnScope.() -> Unit) {
    val card = LocalCardStyle.current ?: return
    CardFrame(card, dock, vm, drag, content)
}

/**
 * The card look: one rounded card inside the screen's bars, the wallpaper showing around it. In it: the top bar (if
 * on), your pages, and the dock on the bottom, left or right (a top dock sits at the bottom here).
 */
@Composable
private fun CardFrame(card: CardStyle, dock: List<SlotRef>, vm: HomeViewModel, drag: DragController, content: @Composable ColumnScope.() -> Unit) {
    val look = LocalHomeLook.current
    val shape = RoundedCornerShape(CARD_RADIUS)
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            // (its own side of the screen when the drawer card is beside it)
            .padding(LocalCardRegion.current)
            .padding(horizontal = 10.dp)
            .padding(top = 6.dp, bottom = 8.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // (a little pulse when the card's look changes in Settings beside it)
                .pulse(PulsePart.CARD, 0.015f)
                .then(if (card.shadow) Modifier.shadow(30.dp, shape, clip = false, ambientColor = card.glow, spotColor = card.glow) else Modifier)
                .clip(shape)
                .cardFill(card)
                .cardOverlay(card),
        ) {
            // Frosted icons and folders on the card show the card, not holes through to the wallpaper
            CompositionLocalProvider(LocalLabelColor provides card.onCard) {
                Column(Modifier.fillMaxSize()) {
                    CardTopBar(card.topBar, look.openSearch, look.onTopBarBounds, card.searchBeside)
                    // The pages keep the card's gap from its edge and from the top bar: widgets (each inset by its
                    // own pad) line up with the top bar, and icons sit in their cells inside the same edges
                    val pad = GAP - WIDGET_PAD
                    when (look.dockPosition) {
                        DockPosition.LEFT -> Row(Modifier.weight(1f).fillMaxWidth()) {
                            DockBar(dock, vertical = true, vm, drag, DockPosition.LEFT, outer = Modifier.padding(start = 12.dp).padding(vertical = 14.dp), inner = Modifier)
                            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = pad).padding(top = pad), content = content)
                        }
                        DockPosition.RIGHT -> Row(Modifier.weight(1f).fillMaxWidth()) {
                            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = pad).padding(top = pad), content = content)
                            DockBar(dock, vertical = true, vm, drag, DockPosition.RIGHT, outer = Modifier.padding(end = 12.dp).padding(vertical = 14.dp), inner = Modifier)
                        }
                        DockPosition.NONE -> Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = pad).padding(top = pad)) {
                            Column(Modifier.weight(1f).fillMaxWidth(), content = content)
                            if (look.button != null) {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    contentAlignment = if (look.button == ButtonEnd.START) Alignment.CenterStart else Alignment.CenterEnd,
                                ) { DrawerButton() }
                            }
                        }
                        else -> {
                            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = pad).padding(top = pad), content = content)
                            DockBar(
                                dock, vertical = false, vm, drag, DockPosition.BOTTOM,
                                outer = Modifier.padding(horizontal = 8.dp).padding(top = 4.dp, bottom = GAP),
                                inner = Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun coverDock(vm: HomeViewModel): List<SlotRef> = vm.dockCover.indices.map { SlotRef(Area.DOCK_COVER, it) }

/** The unfolded dock: your folded dock icons first, then the extra unfolded slots after them. */
private fun unfoldedDock(vm: HomeViewModel): List<SlotRef> =
    coverDock(vm) + vm.dockExtra.indices.map { SlotRef(Area.DOCK_EXTRA, it) }

/**
 * The dock: a solid pill in the card's dock color (with or without a border), only as long as its icons. While you
 * drag an icon, one empty spot appears at the end to drop into. If the icons don't fit, the dock scrolls. The apps
 * button sits at the chosen end. A side dock sits at the top, middle or bottom.
 */
@Composable
private fun DockBar(
    slots: List<SlotRef>,
    vertical: Boolean,
    vm: HomeViewModel,
    drag: DragController,
    edge: DockPosition,
    outer: Modifier,
    inner: Modifier,
) {
    val card = LocalCardStyle.current ?: return
    // The dock lifts off as the drawer opens (it becomes the drawer's search bar)
    val drawerP = LocalDrawerProgress.current
    val drawerClosing = LocalDrawerClosing.current
    // (closing, the drawer shrinks into the top bar instead, and the dock is simply there underneath)
    val modifier = outer.graphicsLayer { alpha = if (drawerClosing()) 1f else 1f - phase(drawerP(), 0f, 0.06f) }
        // (a pulse when the dock's look changes in Settings beside it)
        .pulse(PulsePart.DOCK, 0.06f)
    val look = LocalHomeLook.current
    val button = look.button
    SideEffect { drag.dockVertical = vertical }
    // While dragging, the icon being moved keeps its spot (so its drag carries on), and there's an empty spot at
    // the end to drop into unless the icons have already made room
    val filled = slots.filter { drag.shown(vm, it) != null || it == drag.source }
    val makingRoom = drag.plan?.let { p -> slots.any { it.area == p.area } } == true
    // (widgets don't go in the dock, so moving one doesn't open a spot there)
    val dropSpot = if (drag.active && !makingRoom && !isWidgetKey(drag.key)) slots.firstOrNull { drag.shown(vm, it) == null && it != drag.source } else null
    val refs = if (dropSpot != null) filled + dropSpot else filled
    val count = refs.size + if (button != null) 1 else 0
    // An empty dock still reports where it is, or an open drawer would leave room for the icons it used to have
    if (count == 0) { Spacer(modifier.then(inner).onGloballyPositioned { look.onDockBounds(it.boundsInRoot()) }); return }
    val padAcross = 6.dp
    val ends = 10.dp
    // Page bubbles: while the pages move, the dock's icons turn into a bubble per page. Each icon shrinks into a
    // bubble, and the bubbles spread out; the page you're on grows into its color as you swipe; when the pages stop,
    // the bubbles slide back and the icons pop out of them. (Not while an icon is being dragged: the dock is a place
    // to drop it.)
    val motion = LocalPageMotion.current
    val bubbles = remember { Animatable(0f) }
    val wantBubbles = motion != null && motion.count > 1 && motion.moving && !drag.active
    LaunchedEffect(wantBubbles) {
        if (wantBubbles) {
            bubbles.animateTo(1f, tween(((1f - bubbles.value) * BUBBLES_IN_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
        } else if (bubbles.value > 0f) {
            // Picking up an icon: the dock is back at once, ready to drop into
            if (drag.active) {
                bubbles.animateTo(0f, tween((bubbles.value * 160).toInt().coerceAtLeast(1), easing = LinearEasing))
            } else {
                delay(BUBBLES_LINGER_MS)
                bubbles.animateTo(0f, tween((bubbles.value * BUBBLES_OUT_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
            }
        }
    }
    val bubbleColors = remember(card) { card.pageBubbleColors() }
    fun bubbleLayer(vertical: Boolean, cell: Dp, icon: Dp): Modifier =
        if (motion == null) Modifier else Modifier.drawWithContent {
            drawContent()
            pageBubbles(
                vertical, motion, bubbles.value, count, cell.toPx(), icon.toPx(), ends.toPx(),
                bubbleColors.first, bubbleColors.second, card.dockBorder, 2.dp.toPx(),
            )
        }
    // The icons (and the drawer button) shrink into the bubbles, and pop back out of them after
    val iconFade: Modifier = Modifier.graphicsLayer {
        val (scale, fade) = iconToBubble(bubbles.value)
        alpha = fade
        scaleX = scale
        scaleY = scale
    }
    val pill = RoundedCornerShape(50)
    val surface = Modifier
        .clip(pill)
        .background(card.dock)
        .then(card.dockBorder?.let { Modifier.border(2.dp, it, pill) } ?: Modifier)
        .then(inner)

    CompositionLocalProvider(LocalLabelColor provides card.onDock, LocalIconSlot provides IconSlot.DOCK) {

    if (!vertical) {
        BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val iconSize = 56.dp * look.dockIconScale
            // The pill sits inside the card's margins: its cells are a little narrower, so five fit a phone
            val cellW = maxOf(60.dp, iconSize + 8.dp)
            val cellH = iconSize + if (look.labelsDock) 36.dp else 20.dp
            val scrolls = cellW * count + ends * 2 > maxWidth
            Row(
                // (It reports the pill's own bounds, which the drawer's search bar grows out of)
                Modifier.onGloballyPositioned { look.onDockBounds(it.boundsInRoot()) }
                    .then(if (scrolls) Modifier.fillMaxWidth() else Modifier)
                    .then(surface)
                    .then(bubbleLayer(false, cellW, iconSize))
                    .then(if (scrolls) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = ends)
                    .padding(vertical = padAcross),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (button == ButtonEnd.START) Box(Modifier.width(cellW).then(iconFade), contentAlignment = Alignment.Center) { DrawerButton() }
                refs.forEach { ref ->
                    key(ref) {
                        Cell(ref, drag.shown(vm, ref), iconSize, look.labelsDock, vm, drag, Modifier.width(cellW).height(cellH).then(iconFade))
                    }
                }
                if (button == ButtonEnd.END) Box(Modifier.width(cellW).then(iconFade), contentAlignment = Alignment.Center) { DrawerButton() }
            }
        }
    } else {
        BoxWithConstraints(
            modifier.fillMaxHeight(),
            contentAlignment = when (look.dockAlign) {
                DockAlign.START -> Alignment.TopCenter
                DockAlign.CENTER -> Alignment.Center
                DockAlign.END -> Alignment.BottomCenter
            },
        ) {
            val iconSize = 52.dp * look.dockIconScale
            val cellH = maxOf(80.dp, iconSize + 28.dp)
            val cellW = maxOf(72.dp, iconSize + 20.dp)
            val scrolls = cellH * count + ends * 2 > maxHeight
            Column(
                Modifier.onGloballyPositioned { look.onDockBounds(it.boundsInRoot()) }
                    .then(if (scrolls) Modifier.fillMaxHeight() else Modifier)
                    .then(surface)
                    .then(bubbleLayer(true, cellH, iconSize))
                    .width(cellW + padAcross * 2)
                    .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(vertical = ends)
                    .padding(horizontal = padAcross),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (button == ButtonEnd.START) Box(Modifier.height(cellH).then(iconFade), contentAlignment = Alignment.Center) { DrawerButton() }
                refs.forEach { ref ->
                    key(ref) {
                        Cell(ref, drag.shown(vm, ref), iconSize, false, vm, drag, Modifier.width(cellW).height(cellH).then(iconFade))
                    }
                }
                if (button == ButtonEnd.END) Box(Modifier.height(cellH).then(iconFade), contentAlignment = Alignment.Center) { DrawerButton() }
            }
        }
    }
    }
}

@Composable
private fun DrawerButton() {
    val look = LocalHomeLook.current
    // On the card's dock (which is the accent's color) it's in the dock's own ink, with the dock's color on it
    val card = LocalCardStyle.current
    val fill = card?.onDock ?: Q.Accent
    val ink = card?.dock ?: Q.OnAccent
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable { look.openDrawer() },
        contentAlignment = Alignment.Center,
    ) {
        when (look.buttonIcon) {
            ButtonIcon.QUARTZ -> Text("Q", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            ButtonIcon.GRID -> Icon(Icons.Rounded.Apps, contentDescription = "Apps", tint = ink)
            ButtonIcon.DOTS -> Icon(Icons.Rounded.MoreHoriz, contentDescription = "Apps", tint = ink)
            ButtonIcon.CIRCLE -> Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = "Apps", tint = ink)
        }
    }
}

// ---- Pages ----

/**
 * One page at a time. When the screen's shape and the grid's shape disagree (a 7×5 tablet grid held upright, or a
 * 5×6 phone grid turned sideways), the grid flips to 5×7 or 6×5. Every slot keeps its place in reading order, so
 * nothing moves when you turn it back.
 */
@Composable
private fun SinglePages(screen: ScreenState, vm: HomeViewModel, drag: DragController, allowFlip: Boolean = false) {
    SideEffect { drag.reflow = false }
    val landscapeScreen = screen.widthDp > screen.heightDp
    val landscapeGrid = vm.cols > vm.rows
    val flip = allowFlip && vm.cols != vm.rows && landscapeScreen != landscapeGrid
    val cols = if (flip) vm.rows else vm.cols
    val rows = if (flip) vm.cols else vm.rows
    // A sideways grid can't keep a widget's block of cells, so pages flow instead (widgets on top, then icons)
    if (flip && vm.widgets.isNotEmpty()) {
        ReflowPages(screen, vm, drag, cols, rows)
        return
    }
    HomePager(
        count = vm.pages,
        page = vm.currentPage,
        onSettled = { vm.currentPage = it },
        screen = screen,
        drag = drag,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        GridArea(Area.COVER, page * vm.perPage, drag.shownList(vm, Area.COVER), cols, rows, vm, drag, Modifier.fillMaxSize())
    }
}

/**
 * Unfolded: your pages are one fixed row and the screen shows two neighbors at a time. The cover screen is the left
 * or right page of that pair. At the ends the view stops at the first or last pair.
 */
@Composable
private fun StripPages(screen: ScreenState, vm: HomeViewModel, drag: DragController, halfWidth: Dp) {
    SideEffect { drag.reflow = false }
    val lastFirst = maxOf(0, vm.pages - 2)
    HomePager(
        count = vm.pages,
        page = (if (vm.coverLeft) vm.currentPage else vm.currentPage - 1).coerceIn(0, lastFirst),
        onSettled = { first ->
            vm.currentPage = (if (vm.coverLeft) first else first + 1).coerceIn(0, vm.pages - 1)
        },
        screen = screen,
        drag = drag,
        modifier = Modifier.fillMaxSize(),
        pageSize = PageSize.Fixed(halfWidth),
        pageSpacing = HINGE_GAP_DP.dp,
        maxPage = lastFirst,
        span = 2,
    ) { page ->
        GridArea(Area.COVER, page * vm.perPage, drag.shownList(vm, Area.COVER), vm.cols, vm.rows, vm, drag, Modifier.fillMaxSize())
    }
}

/**
 * One page at a time with your apps, in order, flowed into a different grid: one sized for the tall screen when
 * the unfolded phone is turned upright, or the unfolded screen's own grid when the cover doesn't carry over.
 */
@Composable
private fun ReflowPages(screen: ScreenState, vm: HomeViewModel, drag: DragController, gridCols: Int? = null, gridRows: Int? = null) {
    SideEffect { drag.reflow = true }
    HomePager(
        count = vm.pages,
        page = vm.currentPage,
        onSettled = { vm.currentPage = it },
        screen = screen,
        drag = drag,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val base = page * vm.perPage
            // Reflowed pages don't slide icons over while dragging (they'd reshuffle under your finger); the drop does
            val refs = (0 until vm.perPage).map { SlotRef(Area.COVER, base + it) }
                .filter { (vm.keyAt(it) != null && !isWidgetKey(vm.keyAt(it))) || it == drag.source }
            val cols = (gridCols ?: maxOf(vm.cols, (maxWidth / REFLOW_CELL).toInt())).coerceAtLeast(1)
            val rows = (gridRows ?: maxOf((vm.perPage + cols - 1) / cols, maxOf(1, (maxHeight / REFLOW_CELL).toInt()))).coerceAtLeast(1)
            // Widgets go first, across the top, then the icons flow under them
            val widgets = vm.widgetsOn(page).map { it.first }
            val cellW = maxWidth / cols
            val cellH = maxHeight / rows
            // Widgets stacked taller than the page (a sideways grid has fewer rows) shrink to leave the icons a row
            val tall = widgets.sumOf { minOf(it.h, rows) }
            val room = maxOf(1, rows - 1)
            val squeeze = if (tall > room) room.toFloat() / tall else 1f
            val used = if (tall > room) room else tall
            Column(Modifier.fillMaxSize()) {
                widgets.forEach { w ->
                    key(w.id) {
                        WidgetOnFlow(w, cellW * minOf(w.w, cols), cellH * (minOf(w.h, rows) * squeeze), drag)
                    }
                }
                // Every icon gets a cell, even if the widgets leave fewer rows than it takes (the cells get shorter)
                val iconRows = maxOf(1, rows - used, (refs.size + cols - 1) / cols)
                RefGrid(refs, cols, iconRows, vm, drag, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun RefGrid(refs: List<SlotRef>, cols: Int, rows: Int, vm: HomeViewModel, drag: DragController, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val look = LocalHomeLook.current
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        val iconSize = minOf(cellW * 0.62f * look.iconScale, cellH * 0.55f, 80.dp)
        Column {
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until cols) {
                        val ref = refs.getOrNull(r * cols + c)
                        if (ref != null) {
                            Cell(ref, vm.keyAt(ref), iconSize, look.labelsHome, vm, drag, Modifier.width(cellW).height(cellH))
                        } else {
                            Spacer(Modifier.width(cellW).height(cellH))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridArea(
    area: Area,
    base: Int,
    items: List<String?>,
    cols: Int,
    rows: Int,
    vm: HomeViewModel,
    drag: DragController,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val look = LocalHomeLook.current
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        val iconSize = minOf(cellW * 0.62f * look.iconScale, cellH * 0.55f, 80.dp)
        Column {
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until cols) {
                        val index = base + r * cols + c
                        Cell(SlotRef(area, index), items.getOrNull(index), iconSize, look.labelsHome, vm, drag, Modifier.width(cellW).height(cellH))
                    }
                }
            }
        }
        // Widgets on top of the cells they cover
        WidgetLayer(base, items, cols, cellW, cellH, vm, drag)
        SideEffect { drag.cellSize = DpSize(cellW, cellH) }
    }
}

/**
 * A horizontal pager for home pages. While an icon is dragged near the left or right edge of the screen, it
 * flips to the neighboring page. All pages stay composed so a drag survives its page sliding away.
 */
@Composable
private fun HomePager(
    count: Int,
    page: Int,
    onSettled: (Int) -> Unit,
    screen: ScreenState,
    drag: DragController,
    modifier: Modifier,
    pageSize: PageSize = PageSize.Fill,
    pageSpacing: Dp = 0.dp,
    maxPage: Int = count - 1,
    /** How many pages show at once (two side by side unfolded). */
    span: Int = 1,
    content: @Composable (Int) -> Unit,
) {
    val last = maxPage.coerceIn(0, maxOf(0, count - 1))
    val state = rememberPagerState(initialPage = page.coerceIn(0, last)) { count }
    // Where the pages are, as they move, for the dock's page bubbles
    val motion = LocalPageMotion.current
    if (motion != null) {
        SideEffect {
            motion.count = count
            motion.span = span
        }
        LaunchedEffect(state, motion) {
            try {
                launch { snapshotFlow { state.currentPage + state.currentPageOffsetFraction }.collect { motion.position = it } }
                snapshotFlow { state.isScrollInProgress }.collect { motion.moving = it }
            } finally {
                motion.moving = false
            }
        }
    }
    // Report pages you swipe to (not the one we opened on, so unfolding at an edge doesn't change your page)
    LaunchedEffect(state) {
        snapshotFlow { state.settledPage }.drop(1).collect { onSettled(it.coerceAtMost(last)) }
    }
    // Follow the page from outside: Home, switching cover side, or folding
    LaunchedEffect(page, last) {
        val target = page.coerceIn(0, last)
        if (!state.isScrollInProgress && state.currentPage != target) state.animateScrollToPage(target)
    }

    val density = LocalDensity.current
    val edgePx = with(density) { 36.dp.toPx() }
    // The home card's own edges (beside the drawer card it has only part of the screen)
    val region = LocalCardRegion.current
    val leftPx = with(density) { region.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr).toPx() }
    val rightPx = screen.widthPx - with(density) { region.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr).toPx() }
    val edge by remember(edgePx, leftPx, rightPx) {
        derivedStateOf {
            val x = drag.pointer.x
            when {
                !drag.active || x < leftPx || x > rightPx -> 0
                x < leftPx + edgePx -> -1
                x > rightPx - edgePx -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(edge) {
        if (edge == 0) return@LaunchedEffect
        delay(450)
        while (true) {
            val target = (state.currentPage + edge).coerceIn(0, last)
            if (target == state.currentPage) break
            state.animateScrollToPage(target)
            delay(650)
        }
    }

    // Swiping past the first or last page triggers its gesture (see Settings › Gestures)
    val onSwipePast = LocalHomeLook.current.onSwipePast
    val pastModifier = Modifier.pointerInput(count, last) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startPage = state.currentPage
            var dx = 0f
            var multi = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) multi = true
                event.changes.firstOrNull { it.id == down.id }?.let { dx += it.positionChangeIgnoreConsumed().x }
            } while (event.changes.any { it.pressed })
            val threshold = 90.dp.toPx()
            // Not while dragging an icon or a widget's resize handle either
            if (!multi && !drag.active && drag.resizing == null && state.currentPage == startPage) {
                if (dx > threshold && startPage == 0) onSwipePast(true)
                if (dx < -threshold && startPage >= last) onSwipePast(false)
            }
        }
    }

    HorizontalPager(
        state = state,
        modifier = modifier.then(pastModifier),
        pageSize = pageSize,
        pageSpacing = pageSpacing,
        beyondViewportPageCount = count,
    ) { index -> content(index) }
}

/** Where the home pages are while they move: the card's dock shows a bubble per page then. */
@Stable
class PageMotion {
    /** The first page showing, with how far it's moved toward the next (2.4: page 3, 40% of the way to page 4). */
    var position by mutableFloatStateOf(0f)
    var moving by mutableStateOf(false)
    var count by mutableIntStateOf(1)
    /** Pages showing at once (two side by side unfolded): all of them count as the page you're on. */
    var span by mutableIntStateOf(1)
}

val LocalPageMotion = staticCompositionLocalOf<PageMotion?> { null }

/** How long the icons take to turn into bubbles and spread out; how long they linger once the pages stop; and back. */
private const val BUBBLES_IN_MS = 440
private const val BUBBLES_LINGER_MS = 450L
private const val BUBBLES_OUT_MS = 480

/** The part of the change where each icon shrinks into its bubble (the bubbles then spread out over the rest). */
private const val BUBBLES_SWAP = 0.4f

/** Eases 0 to 1 with a little overshoot past 1 near the end, for a pop. */
private fun pop(k: Float): Float = k + 0.5f * sin(PI.toFloat() * k)

/** An icon in the dock while it turns into a bubble: it shrinks toward bubble size, then fades into the bubble. */
private fun iconToBubble(t: Float): Pair<Float, Float> {
    if (t <= 0f) return 1f to 1f
    val v = 1f - phase(t, 0f, BUBBLES_SWAP)
    val scale = 0.3f + 0.7f * pop(v)
    val alpha = (v / 0.45f).coerceIn(0f, 1f)
    return scale to alpha
}

/**
 * The page bubbles, across the dock (down it, on a side dock). Each icon shrinks into a bubble where it sits, then
 * the bubbles slide out to one per page, spaced like the icons (closer if there are more pages than room). With more
 * pages than icons, bubbles split off the nearest icons; with fewer, the extra icons just shrink away. The page
 * you're on is big and in the selected color, the rest small in the other; as you swipe, one grows and takes the
 * color while the other shrinks and gives it up. Going back, it all runs in reverse and the icons pop out of their
 * bubbles. With a dock border, so do the bubbles.
 */
private fun DrawScope.pageBubbles(
    vertical: Boolean,
    motion: PageMotion,
    t: Float,
    slots: Int,
    cell: Float,
    icon: Float,
    ends: Float,
    selected: Color,
    other: Color,
    border: Color?,
    borderW: Float,
) {
    if (t <= 0f) return
    val n = motion.count
    if (n < 2 || slots < 1) return
    val length = if (vertical) size.height else size.width
    val across = if (vertical) size.width else size.height
    val step = minOf(cell, (length - 2f * ends) / n)
    val first = (length - step * n) / 2f + step / 2f
    val big = minOf(icon * 0.86f, step * 0.92f, across - 8f)
    val small = big * 0.56f
    val pos = motion.position
    val lastShown = pos + motion.span - 1
    // Where the icons sit (the dock is just long enough for them, so they run on from its end padding)
    val slotStart = (length - cell * slots) / 2f + cell / 2f
    // Each bubble grows out of an icon while that icon shrinks into it...
    val grow = phase(t, BUBBLES_SWAP * 0.35f, BUBBLES_SWAP * 0.75f)
    for (i in 0 until n) {
        // ...then slides to its place, each a moment after the one before (going back, the last ones first)
        val delayed = 0.22f * i / n
        val slide = phase(t, BUBBLES_SWAP + delayed * (1f - BUBBLES_SWAP), (1f - BUBBLES_SWAP) * 0.78f)
        val slot = if (n == 1) 0 else ((i.toFloat() * (slots - 1) / (n - 1)) + 0.5f).toInt().coerceIn(0, slots - 1)
        val from = slotStart + slot * cell
        val to = first + i * step
        val along = from + (to - from) * slide
        val away = when {
            i < pos -> pos - i
            i > lastShown -> i - lastShown
            else -> 0f
        }
        val on = FastOutSlowInEasing.transform((1f - away).coerceIn(0f, 1f))
        // Out of the icon it's small; it reaches its own size (big for the page you're on) as it settles
        val settled = small + (big - small) * on
        val d = (small * pop(grow) * (1f - slide) + settled * slide).coerceAtLeast(0f)
        if (d <= 0.5f) continue
        val r = d / 2f
        val at = if (vertical) Offset(across / 2f, along) else Offset(along, across / 2f)
        drawCircle(lerp(other, selected, on * slide), r, at)
        if (border != null && r > borderW) drawCircle(border, r - borderW / 2f, at, style = Stroke(borderW))
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    if (count <= 1) return
    val dots = LocalLabelColor.current
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 8.dp else 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(dots.copy(alpha = if (i == current) 0.95f else 0.45f)),
            )
        }
    }
}

/** Width of one half of the unfolded screen, split around the hinge (or the middle if none is reported). */
@Composable
private fun halfWidth(screen: ScreenState, available: Dp): Dp {
    val density = LocalDensity.current
    val gap = HINGE_GAP_DP.dp
    // Where the pages start: the screen edge's padding, or the card's margin and its own padding
    val start = 20.dp
    val hingeLocal = screen.hingeCenterPx
        ?.let { with(density) { it.toDp() } - start }
        ?: (available / 2)
    return (hingeLocal - gap / 2).coerceIn(0.dp, available)
}
