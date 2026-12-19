@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.tim.launcher

import android.app.Activity
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.hypot
import kotlinx.coroutines.Job
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.RectangleShape
import com.tim.launcher.wallpaper.WallCache
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import android.content.pm.ActivityInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tim.launcher.settings.IconBackground
import com.tim.launcher.settings.DockAlign
import com.tim.launcher.settings.DockPosition
import kotlinx.coroutines.flow.drop
import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import com.tim.launcher.settings.ButtonEnd
import com.tim.launcher.settings.ButtonIcon
import com.tim.launcher.settings.CoverSide
import com.tim.launcher.settings.dockPositionOn
import com.tim.launcher.settings.DrawerOpen
import com.tim.launcher.settings.GestureAction
import com.tim.launcher.settings.GestureSlot
import com.tim.launcher.settings.S
import com.tim.launcher.settings.Scope
import com.tim.launcher.settings.SettingsActivity
import com.tim.launcher.settings.SettingsStore
import com.tim.launcher.settings.DeviceType
import com.tim.launcher.settings.dockCounts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.tim.launcher.ui.Q
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.tim.launcher.settings.FolderIcon
import com.tim.launcher.settings.Route
import com.tim.launcher.weather.Weather
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch


/** Where the dragged icon is over another one: its middle (to make a folder), or the side before or after it. */
enum class DropZone { CENTER, BEFORE, AFTER }

/**
 * Tracks the app or folder being dragged (from a home slot, the drawer, or out of a folder) and where every slot
 * sits on screen. Holding it over the middle of another icon for a moment arms [folderTarget]: dropping then makes
 * a folder. Pausing anywhere else shows [plan]: the icons slide over to make room, and dropping keeps them there.
 */
class DragController {
    var source by mutableStateOf<SlotRef?>(null)
        private set
    /** The app or folder key being carried. */
    var key by mutableStateOf<String?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set

    /** True while an app picked up from the drawer is being placed on the home screen. */
    var fromDrawer by mutableStateOf(false)
        private set

    /** The folder an app is being dragged out of. */
    var fromFolder by mutableStateOf<String?>(null)
        private set

    /** The icon held over long enough that dropping makes (or adds to) a folder. */
    var folderTarget by mutableStateOf<SlotRef?>(null)

    /** The icons slid over to make room where the dragged icon would land (shown live while dragging). */
    var plan by mutableStateOf<DropPlan?>(null)

    /** True while the pages are shown reflowed (unfolded upright). Icons don't slide there; the drop still works. */
    var reflow = false

    /** True when the dock runs down the side of the screen, so "before" and "after" are above and below. */
    var dockVertical = false

    /** The slot each icon was last drawn in, so an icon that moves to a new slot can glide over from there. */
    val lastSlot = HashMap<String, SlotRef>()

    /** For a widget being carried: where it was grabbed (from its top-left corner) and its size, in px. */
    var widgetGrab = Offset.Zero
        private set
    var widgetSize = Size.Zero
        private set

    /** How wide the screen is (px), so a carried widget only lands on a page you can see. */
    var screenWidth = 0f

    /** Where the drawer card beside the home card is (px), or null: letting go over it puts nothing down. */
    var paneRect: Rect? = null

    /** The widget being resized (handles on its edges), and the widget whose menu is open. */
    var resizing by mutableStateOf<String?>(null)
    var widgetMenu by mutableStateOf<String?>(null)

    /** When the last drag ended; icons still glide for a moment after (dropping, or springing back). */
    var endedAt = 0L
        private set

    /** What that drag carried. */
    var lastKey: String? = null
        private set

    /** What a slot shows right now: the slid-over contents while a plan is showing, otherwise the saved layout. */
    fun shown(vm: HomeViewModel, ref: SlotRef): String? {
        val p = plan
        return if (p != null && !reflow && p.area == ref.area && ref.index in p.items.indices) p.items[ref.index] else vm.keyAt(ref)
    }

    /** The whole page or dock list as it shows right now. */
    fun shownList(vm: HomeViewModel, area: Area): List<String?> {
        val p = plan
        return if (p != null && !reflow && p.area == area) p.items else vm.list(area)
    }

    /** The slot where the dragged icon would land; it's drawn empty. */
    fun isGap(ref: SlotRef): Boolean = plan?.let { !reflow && it.area == ref.area && it.at == ref.index } == true

    fun zone(ref: SlotRef): DropZone {
        val b = bounds[ref] ?: return DropZone.CENTER
        if (b.width <= 0f || b.height <= 0f) return DropZone.CENTER
        val fx = (pointer.x - b.left) / b.width
        val fy = (pointer.y - b.top) / b.height
        val dock = ref.area == Area.DOCK_COVER || ref.area == Area.DOCK_EXTRA
        val along = if (dock && dockVertical) fy else fx
        val across = if (dock && dockVertical) fx else fy
        return when {
            along in 0.28f..0.72f && across in 0.15f..0.8f -> DropZone.CENTER
            along < 0.5f -> DropZone.BEFORE
            else -> DropZone.AFTER
        }
    }

    /** What dropping on [ref] would do. Null when nothing should happen (an app back onto its own folder). */
    fun planFor(vm: HomeViewModel, ref: SlotRef, zone: DropZone): DropPlan? {
        val carried = key ?: return null
        val folder = fromFolder
        if (folder != null && shown(vm, ref) == FOLDER_PREFIX + folder) return null
        if (ref.area != Area.DOCK_COVER && ref.area != Area.DOCK_EXTRA) return vm.planGrid(carried, source, ref)
        // The dock is packed, so count the icons drawn before the drop point (not the gap or the icon being moved)
        val drawn = bounds.keys.filter { it.area == ref.area }.sortedBy { it.index }
        val gap = plan?.takeIf { !reflow && it.area == ref.area }?.at
        val from = source
        val skip: (SlotRef) -> Boolean = { r -> if (gap != null) r.index == gap else r == from }
        val idx = drawn.indexOf(ref).coerceAtLeast(0)
        val dropPoint = idx + if (zone == DropZone.AFTER) 1 else 0
        val position = drawn.take(dropPoint).count { !skip(it) && shown(vm, it) != null }
        return vm.planDock(carried, source, ref.area, position)
    }

    val bounds = HashMap<SlotRef, Rect>()

    /** Where the "Remove from home" and "Uninstall" targets sit while they're showing. */
    var removeZone: Rect = Rect.Zero
    var uninstallZone: Rect = Rect.Zero

    /** An app held and let go without moving: its menu (and the slot it's in, or null from the drawer). */
    var appMenu by mutableStateOf<Pair<String, SlotRef?>?>(null)

    val active: Boolean get() = key != null

    val overRemove: Boolean
        get() = active && removeZone != Rect.Zero && removeZone.inflate(24f).contains(pointer)

    val overUninstall: Boolean
        get() = active && uninstallZone != Rect.Zero && uninstallZone.inflate(24f).contains(pointer)

    val hover: SlotRef?
        get() = if (!active || overRemove || overUninstall) null else bounds.entries.firstOrNull { it.value.contains(pointer) }?.key

    fun start(ref: SlotRef, key: String, at: Offset) {
        begin(key, at)
        source = ref
    }

    fun startWidget(ref: SlotRef, key: String, at: Offset, grab: Offset, size: Size, snapshot: ImageBitmap? = null) {
        begin(key, at)
        source = ref
        widgetGrab = grab
        widgetSize = size
        widgetSnapshot = snapshot
    }

    /** A picture of an app's widget being carried (the live widget can only be shown in one place). */
    var widgetSnapshot: ImageBitmap? = null
        private set

    /** The size of a home screen cell, for working out how many cells an app's widget needs. */
    var cellSize = DpSize(80.dp, 100.dp)

    /**
     * For a carried widget: the slot its top-left cell would land on (the cell under its top-left corner, pulled in
     * so the whole widget stays on the page).
     */
    fun widgetDrop(vm: HomeViewModel): Int? {
        val id = key?.takeIf { isWidgetKey(it) }?.removePrefix(WIDGET_PREFIX) ?: return null
        val perPage = vm.perPage
        if (perPage <= 0) return null
        // Only cells on screen: every page stays composed, so the pages off to the sides have cells too
        val wide = screenWidth
        val cells = bounds.entries.filter {
            it.key.area == Area.COVER && it.value.width > 0f && (wide <= 0f || it.value.center.x in 0f..wide)
        }
        // The page under your finger is where it lands. Going by the top-left corner alone, a widget held by its
        // right side near the screen's left edge would land on the page off screen.
        val under = cells.minByOrNull { (it.value.center - pointer).getDistanceSquared() } ?: return null
        val page = under.key.index / perPage
        val onPage = cells.filter { it.key.index / perPage == page }
        val first = onPage.first().value
        val corner = pointer - widgetGrab + Offset(first.width / 2f, first.height / 2f)
        val nearest = onPage.minByOrNull { (it.value.center - corner).getDistanceSquared() }?.key ?: return null
        return vm.clampWidgetSpot(id, nearest.index)
    }

    fun startFromDrawer(key: String, at: Offset) {
        begin(key, at)
        fromDrawer = true
    }

    fun startFromFolder(folderId: String, key: String, at: Offset) {
        begin(key, at)
        fromFolder = folderId
    }

    private fun begin(key: String, at: Offset) {
        clear()
        this.key = key
        pointer = at
    }

    fun moveBy(delta: Offset) {
        pointer += delta
    }

    fun drop(vm: HomeViewModel) {
        // Let go back over the drawer beside the home card: nothing moves
        if (paneRect?.contains(pointer) == true) {
            clear()
            return
        }
        val carried = key
        if (carried != null && isWidgetKey(carried)) {
            val id = carried.removePrefix(WIDGET_PREFIX)
            if (overRemove) vm.removeWidget(id) else widgetDrop(vm)?.let { vm.moveWidget(id, it) }
            clear()
            return
        }
        val from = source
        val to = hover
        val folder = fromFolder
        val armed = folderTarget
        val showing = plan?.takeIf { !reflow }
        // The dropped icon appears where you let go, so it shouldn't glide over from the slot it was picked up from
        if (carried != null) lastSlot.remove(carried)
        when {
            carried == null -> Unit
            // Dropped on Uninstall: Android asks to confirm; the icon stays put meanwhile
            overUninstall -> vm.uninstall(carried)
            overRemove -> when {
                from != null -> vm.remove(from)
                folder != null -> vm.takeOutOfFolder(folder, carried)
                else -> Unit
            }
            armed != null && to != null && armed == to ->
                if (showing != null) vm.folderAfterPlan(showing, to, carried, from, folder)
                else vm.makeFolder(to, carried, from, folder)
            to != null -> planFor(vm, to, zone(to))?.let { vm.dropInto(it, carried, from, folder) }
            // Let go just off the icons (between cells, past the dock's end): keep what's showing
            showing != null -> vm.dropInto(showing, carried, from, folder)
        }
        clear()
    }

    fun cancel() = clear()

    private fun clear() {
        if (key != null) {
            endedAt = SystemClock.uptimeMillis()
            lastKey = key
        }
        plan = null
        source = null
        key = null
        fromDrawer = false
        fromFolder = null
        folderTarget = null
        widgetSnapshot = null
    }
}

@Composable
fun HomeScreen(activity: Activity, homeTick: Int, vm: HomeViewModel = viewModel()) {
    val screen = rememberScreenState(activity)
    val prefs = remember { Prefs.get(activity) }
    val drag = remember { DragController() }
    SideEffect { drag.screenWidth = screen.widthPx.toFloat() }
    val store = remember { SettingsStore.get(activity) }
    // Changes made to a widget on its settings page
    val widgetChanges = WidgetBus.changes.size
    LaunchedEffect(widgetChanges) {
        if (WidgetBus.changes.isEmpty()) return@LaunchedEffect
        val pending = WidgetBus.changes.toList()
        WidgetBus.changes.clear()
        pending.forEach { (id, change) -> vm.updateWidget(id, change) }
    }
    var drawerOpen by remember { mutableStateOf(false) }
    // Opened by the Search gesture: the drawer starts with the keyboard up
    var drawerSearch by remember { mutableStateOf(false) }
    // With the drawer card open beside the home card, "open the drawer" means start typing in it
    var searchRequest by remember { mutableStateOf(0) }
    // Home or Back clears the drawer beside the home card (its search and keyboard)
    var paneReset by remember { mutableStateOf(0) }
    // Where the dock is on screen, so an open drawer can leave it visible
    var dockRect by remember { mutableStateOf(Rect.Zero) }
    // And where the card's top bar is, which the drawer card shrinks into as it closes
    var topBarRect by remember { mutableStateOf(Rect.Zero) }
    var panelOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var openFolder by remember { mutableStateOf<Pair<String, SlotRef>?>(null) }
    var lockPrompt by remember { mutableStateOf(false) }
    var overviewOpen by remember { mutableStateOf(false) }
    var widgetPicker by remember { mutableStateOf(false) }
    // Set while two fingers are down, so a two-finger gesture doesn't also count as a one-finger swipe
    var multiTouchUntil by remember { mutableStateOf(0L) }

    // ---- Settings → home ----
    // Which layout shows: the unfolded screen has its own when the cover screen doesn't carry over
    val carryOver = store[S.carryOver]
    // The drawer card beside the home card: unfolded (unless turned off) or a tablet set to, held sideways. The home
    // card is then the cover screen's home screen, on the side you chose for it.
    val twoCards = screen.widthDp > screen.heightDp && when (screen.posture) {
        Posture.UNFOLDED -> store[S.cardSplitUnfolded]
        Posture.TABLET -> store[S.cardSplitTablet]
        else -> false
    }
    // Read live by gestures: the home screen's swipe handlers start once and keep the first `run` they were given,
    // so a plain value would stay whatever it was then (side by side, even after folding to the cover screen)
    val twoCardsNow by rememberUpdatedState(twoCards)
    val board = if (screen.posture == Posture.UNFOLDED && !carryOver && !twoCards) Board.INNER else Board.MAIN
    val innerPagesSetting = store[S.innerPages]
    // Switched before anything below reads the layout, so the first frame already shows the right one
    remember(board) {
        vm.useBoard(board, store[S.gridCols, Scope.INNER], store[S.gridRows, Scope.INNER], innerPagesSetting.takeIf { it > 0 } ?: store[S.pages])
        true
    }
    // The unfolded layout's own page count, once it exists: never following the cover's (that would cut its pages)
    val innerPages = innerPagesSetting.takeIf { it > 0 } ?: if (board == Board.INNER) vm.pages else store[S.pages]
    LaunchedEffect(board) {
        if (board == Board.INNER && store[S.innerPages] == 0) store.set(S.innerPages, value = vm.pages)
    }
    val scope = when (screen.posture) {
        Posture.PHONE -> Scope.PHONE
        Posture.COVER -> Scope.COVER
        // (Beside the drawer card, the home card is the cover screen's home screen, its look too)
        Posture.UNFOLDED -> if (twoCards) Scope.COVER else Scope.INNER
        Posture.TABLET -> Scope.TABLET
    }
    val gridScope = when {
        screen.posture == Posture.PHONE -> Scope.PHONE
        screen.posture == Posture.TABLET -> Scope.TABLET
        board == Board.INNER -> Scope.INNER
        else -> Scope.COVER
    }
    // First run after settings arrived: keep the layout you already had instead of resetting it to defaults
    remember(gridScope) {
        if (board == Board.MAIN && store.owner(S.gridCols, gridScope) == null) {
            store.set(S.gridCols, gridScope, vm.cols)
            store.set(S.gridRows, gridScope, vm.rows)
        }
        if (board == Board.MAIN && store.owner(S.pages, Scope.GLOBAL) == null) store.set(S.pages, value = vm.pages)
        if (store.owner(S.coverSide, Scope.GLOBAL) == null) {
            store.set(S.coverSide, value = if (vm.coverLeft) CoverSide.LEFT else CoverSide.RIGHT)
        }
        true
    }
    val settingCols = store[S.gridCols, gridScope]
    val settingRows = store[S.gridRows, gridScope]
    LaunchedEffect(settingCols, settingRows, gridScope) {
        vm.setGrid(settingCols, settingRows)
    }
    val settingSide = store[S.coverSide]
    LaunchedEffect(settingSide) {
        val left = settingSide == CoverSide.LEFT
        if (vm.coverLeft != left) vm.setCoverSide(left)
    }
    val settingPages = if (board == Board.INNER) innerPages else store[S.pages]
    LaunchedEffect(settingPages, board) { vm.setPageCount(settingPages) }

    // Phones and the cover screen stay upright unless you allow rotation. The unfolded screen and tablets always
    // follow the device (Android requires it on large screens), and their grids reflow instead.
    val rotate = store[S.rotateHome]
    LaunchedEffect(screen.posture, rotate) {
        val upright = !rotate && (screen.posture == Posture.PHONE || screen.posture == Posture.COVER)
        activity.requestedOrientation =
            if (upright) ActivityInfo.SCREEN_ORIENTATION_NOSENSOR else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    // Pick up a layout imported from another device while Settings was open (from a file picker, say)
    // (then re-apply this screen's grid setting, in case the file's grid differs and the setting itself didn't change)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.reloadIfChanged()
        vm.setGrid(store[S.gridCols, gridScope], store[S.gridRows, gridScope])
        vm.addPendingWidgets()
    }
    // ...and as Settings or setup closes (they're inside the launcher, so there's no coming back to it)
    val pagesOpen = Pages.stack.size
    LaunchedEffect(pagesOpen) {
        if (pagesOpen > 0) return@LaunchedEffect
        vm.reloadIfChanged()
        vm.setGrid(store[S.gridCols, gridScope], store[S.gridRows, gridScope])
        vm.addPendingWidgets()
    }

    // Weather for weather widgets: only while one is on your pages and the home screen is showing, every half hour
    val needsWeather = vm.widgets.values.any { it.kind.weather } || store[S.topBar].weather
    val weatherScope = rememberCoroutineScope()
    LifecycleResumeEffect(needsWeather) {
        val job = if (needsWeather) {
            weatherScope.launch {
                while (true) {
                    Weather.refresh(activity)
                    // And every other place a weather widget shows
                    vm.widgets.values.filter { it.kind.weather }.flatMap { listOf(it.place, it.place2) }
                        .filter { it.isNotEmpty() }.distinct().forEach { Weather.refreshPlace(activity, it) }
                    delay(30 * 60_000L)
                }
            }
        } else {
            null
        }
        onPauseOrDispose { job?.cancel() }
    }

    // Declared before `look`, whose onSwipePast calls it (local functions aren't visible before their declaration)
    fun run(action: GestureAction) {
        // (A page over the home card has the screen: its gestures are its own)
        if (Pages.shown != null && !twoCardsNow) return
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.APP_DRAWER, GestureAction.SEARCH -> when {
                twoCardsNow -> {
                    // A page in the drawer's half makes way for the drawer
                    Pages.closeAll()
                    searchRequest++
                }
                else -> {
                    drawerSearch = action == GestureAction.SEARCH
                    drawerOpen = true
                }
            }
            GestureAction.NOTIFICATIONS -> expandNotifications(activity)
            GestureAction.SETTINGS -> SettingsActivity.open(activity)
            GestureAction.LOCK -> if (!LockService.lock()) lockPrompt = true
            GestureAction.SWAP_DOCK -> store.set(S.dockSwapped, value = !store[S.dockSwapped])
            GestureAction.OVERVIEW -> overviewOpen = true
        }
    }

    // The wallpaper behind everything: blurred for glass, and how bright it is so text stays readable
    var quartzWallpaper by remember { mutableStateOf(WallCache.isActive(activity)) }
    LifecycleResumeEffect(Unit) {
        quartzWallpaper = WallCache.isActive(activity)
        onPauseOrDispose { }
    }
    val wallGen = WallCache.generation
    // ---- The card look (version 2) ----
    // The wallpaper around the card, blurred as much as you chose; its colors give the card's own
    val cardBlur = store[S.cardBlur].amount
    val cardGlass = remember(wallGen, quartzWallpaper, screen.widthPx, screen.heightPx, cardBlur, vm.coverLeft) {
        if (quartzWallpaper) WallCache.glass(activity, screen.widthPx, screen.heightPx, cardBlur) else null
    }
    // Colors come from an unblurred copy, so changing the blur doesn't change them. Another app's wallpaper is
    // read again each time the home screen comes back, in case it changed.
    val sharp = remember(wallGen, quartzWallpaper, screen.widthPx, screen.heightPx, vm.coverLeft) {
        if (quartzWallpaper) WallCache.glass(activity, screen.widthPx, screen.heightPx, 0f)?.takeIf { !it.blurred } else null
    }
    val sharpBitmap = sharp?.bitmap
    // How bright the wallpaper is, so text on it stays readable
    val wallBrightness = sharp?.brightness ?: cardGlass?.brightness ?: 0.3f
    var resumes by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    val savedPalette = remember { WallPalette.saved(activity) }
    val palette by produceState(savedPalette, sharpBitmap, quartzWallpaper, if (quartzWallpaper) 0 else resumes) {
        val made = withContext(Dispatchers.Default) {
            runCatching { sharpBitmap?.let { WallPalette.of(it) } ?: if (!quartzWallpaper) WallPalette.ofSystem(activity) else null }.getOrNull()
        }
        if (made != null && made != value) {
            value = made
            WallPalette.save(activity, made)
        }
    }
    val cardTintColor = cardTint(store[S.cardTint], store[S.cardTintLevel].amount)
    // (The card's "As the phone" mode follows the phone's dark mode)
    val phoneNight = (LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    LaunchedEffect(phoneNight) { CardStyle.phoneDark = phoneNight }
    // The background overlay (Lore's): the wallpaper, blurred as much as you chose, showing through the card
    val overlayOn = store[S.cardOverlay]
    val overlayBlur = store[S.cardOverlayBlur].amount
    val overlayGlass = remember(wallGen, quartzWallpaper, overlayOn, screen.widthPx, screen.heightPx, overlayBlur, vm.coverLeft) {
        // (Only a copy at a blur like the one asked for: not the sharp one shown while the blurred one is made)
        // (With no blur it's shown sharp, so it's a full-size copy, not the usual quarter-size one)
        if (quartzWallpaper && overlayOn) WallCache.glass(activity, screen.widthPx, screen.heightPx, overlayBlur, full = overlayBlur == 0f)?.takeIf { it.blurred == (overlayBlur > 0f) } else null
    }
    val card = CardStyle.of(store, palette ?: emptyList()).copy(
        searchBeside = twoCards,
        overlay = overlayGlass,
        overlayAlpha = overlayAlpha(store[S.cardOverlayOpacity]),
    )
    // Quartz's accent (Settings, menus) is the card's secondary color
    SideEffect { Q.useAccent(card.secondary) }
    // What shows around the card: Quartz's blurred copy of the wallpaper (or the wallpaper itself, unblurred), tinted
    val backdrop = cardGlass?.takeIf { it.blurred && cardBlur > 0f }
    val aroundCard = Ink.brightness(cardTintColor, cardGlass?.brightness ?: wallBrightness)

    val homeLabels = if (quartzWallpaper && wallBrightness > 0.62f) Ink.Dark else Ink.Light
    val look = HomeLook(
        // Widgets sit on panels like the dock: its color, ink and border
        panel = card.dock,
        dockIconScale = store[S.dockIconSize],
        labelsHome = store[S.labelsHome, scope],
        labelsDock = store[S.labelsDock],
        labelsDrawer = store[S.labelsDrawer],
        iconScale = store[S.iconSize, scope],
        onPanel = card.onDock,
        onHome = homeLabels,
        button = if (store[S.drawerOpen] == DrawerOpen.SWIPE) null else store[S.drawerButtonEnd],
        buttonIcon = store[S.drawerButtonIcon],
        openDrawer = { run(GestureAction.APP_DRAWER) },
        openSearch = { run(GestureAction.SEARCH) },
        onDockBounds = { dockRect = it },
        onTopBarBounds = { topBarRect = it },
        carryOver = carryOver,
        innerCols = store[S.gridCols, Scope.INNER],
        innerRows = store[S.gridRows, Scope.INNER],
        // The card has no top dock: it sits at the bottom (and the drawer leaves room for it there)
        dockPosition = store.dockPositionOn(scope).let { if (it == DockPosition.TOP) DockPosition.BOTTOM else it },
        dockAlign = store[S.dockAlign, scope],
        folderIcon = store[S.folderIcon],
        openFolder = { id, ref -> openFolder = id to ref },
        onSwipePast = { first ->
            run(store[S.gesture(if (first) GestureSlot.SWIPE_PAST_LEFT else GestureSlot.SWIPE_PAST_RIGHT)])
        },
    )
    // Status and navigation bar icons follow what's behind them: dark on light glass or wallpaper
    val view = LocalView.current
    // (With the card look the bars are over the tinted wallpaper around the cards, drawer open or not)
    val darkBars = Ink.on(aroundCard) == Ink.Dark
    SideEffect {
        WindowCompat.getInsetsController(activity.window, view).apply {
            isAppearanceLightStatusBars = darkBars
            isAppearanceLightNavigationBars = darkBars
        }
    }

    val deviceType = when {
        screen.foldable -> DeviceType.FOLDABLE
        screen.posture == Posture.TABLET -> DeviceType.TABLET
        else -> DeviceType.PHONE
    }
    val (dockFolded, dockUnfolded) = store.dockCounts(deviceType)
    LaunchedEffect(dockFolded, dockUnfolded, board) {
        if (board == Board.INNER) {
            // The unfolded screen's own dock: just its own icons (the cover's extra slots stay with the cover layout)
            vm.setDockSizes(if (dockUnfolded == 0) HomeViewModel.UNLIMITED_DOCK else dockUnfolded, vm.dockExtra.size)
            return@LaunchedEffect
        }
        val folded = if (dockFolded == 0) HomeViewModel.UNLIMITED_DOCK else dockFolded
        val extra = when {
            // The unfolded screen has its own dock: the cover layout's extra slots aren't used, so leave them be
            deviceType == DeviceType.FOLDABLE && !carryOver -> vm.dockExtra.size
            deviceType != DeviceType.FOLDABLE || dockFolded == 0 -> 0
            dockUnfolded == 0 -> HomeViewModel.UNLIMITED_DOCK
            else -> dockUnfolded - dockFolded
        }
        vm.setDockSizes(folded, extra)
    }
    val drawerCols = store[S.drawerCols, scope].let {
        if (scope == Scope.INNER && store.isLinked(S.drawerCols, Scope.INNER)) it * 2 else it
    }

    /** The drawer's settings for this screen (the overlay adds where the dock is; the drawer beside the card doesn't). */
    fun drawerLookFor(paneLook: Boolean = false): DrawerLook = DrawerLook(
        view = store[S.drawerView],
        scroll = store[S.drawerScroll],
        // (Beside the home card the drawer has half the screen: its columns fit that)
        cols = if (store[S.drawerColsAuto] || paneLook) 0 else drawerCols.coerceAtLeast(1),
        labels = store[S.labelsDrawer],
        iconScale = store[S.drawerIconSize],
        sort = store[S.drawerSort],
        dividers = store[S.drawerDividers],
        tabs = store[S.drawerTabMode],
        searchSettings = store[S.searchSettings],
        searchContacts = store[S.searchContacts],
        letters = store[S.drawerLetters],
        remember = store[S.drawerRemember],
    )

    // Each card's side of the screen when they're side by side: split at the hinge (a tablet down the middle)
    val split = with(LocalDensity.current) { ((screen.hingeCenterPx ?: (screen.widthPx / 2)).toFloat()).toDp() }
    val fullWidth = screen.widthDp.dp
    val homeLeft = store[S.coverSide] == CoverSide.LEFT
    val homeRegion = when {
        !twoCards -> PaddingValues(0.dp)
        homeLeft -> PaddingValues(end = (fullWidth - split).coerceAtLeast(0.dp))
        else -> PaddingValues(start = split)
    }
    val drawerRegion = when {
        !twoCards -> PaddingValues(0.dp)
        homeLeft -> PaddingValues(start = split)
        else -> PaddingValues(end = (fullWidth - split).coerceAtLeast(0.dp))
    }
    // Side by side there's no drawer to open over the home card
    LaunchedEffect(twoCards) { if (twoCards) drawerOpen = false }
    // Where the drawer card's half is, in pixels: drops and home screen swipes there don't count
    val splitPx = (screen.hingeCenterPx ?: (screen.widthPx / 2)).toFloat()
    val paneRect = when {
        !twoCards -> null
        homeLeft -> Rect(splitPx, 0f, screen.widthPx.toFloat(), screen.heightPx.toFloat())
        else -> Rect(0f, 0f, splitPx, screen.heightPx.toFloat())
    }
    SideEffect { drag.paneRect = paneRect }
    val paneNow by rememberUpdatedState(paneRect)

    var hintSeen by remember { mutableStateOf(prefs.getBoolean(Prefs.HINT_SEEN, false)) }

    // A page (Settings, the weather) on its own card: it rises over the home card, or beside it in the drawer's half
    val pageRise = remember { Animatable(if (Pages.shown != null) 1f else 0f) }
    var lastPage by remember { mutableStateOf(Pages.shown) }
    val pageNow = Pages.shown
    // Where the first page came from: they all come out of there, and go back into it
    val bottomPage = Pages.stack.firstOrNull()
    var lastBottom by remember { mutableStateOf<Page?>(null) }
    if (bottomPage != null) SideEffect { lastBottom = bottomPage }
    val entry = (bottomPage ?: lastBottom)?.from
    LaunchedEffect(pageNow) {
        if (pageNow != null) {
            lastPage = pageNow
            // (Opened from the drawer, the drawer slides away under it and closes once it's covered)
            if (pageNow.from != PageFrom.Drawer || twoCardsNow) drawerOpen = false
            // The drawer beside the home card starts fresh under it (its search lets go of the keyboard)
            if (twoCardsNow) paneReset++
            // (Unrolling from the top bar takes longer, so you see the bar grow into the card)
            val slow = !twoCardsNow && Pages.stack.firstOrNull()?.from is PageFrom.TopBar
            pageRise.animateTo(1f, tween(if (slow) PAGE_UNROLL_MS else PAGE_IN_MS, easing = FastOutSlowInEasing))
            drawerOpen = false
        } else {
            val slow = !twoCardsNow && lastBottom?.from is PageFrom.TopBar
            pageRise.animateTo(0f, tween(if (slow) PAGE_ROLL_UP_MS else PAGE_OUT_MS, easing = FastOutSlowInEasing))
            lastPage = null
            Pages.back = 0f
        }
    }
    // Fully over the home card: the home card underneath needn't draw, and its widgets hold still
    val pageCovers by remember { derivedStateOf { pageRise.value >= 1f } }

    LaunchedEffect(homeTick) {
        // Home closes the pages (and anything open beside them) before it goes to your home page
        val hadPage = homeTick > 0 && Pages.shown != null
        if (hadPage) Pages.closeAll()
        // Pressing Home while already home, with nothing open, returns to your home page
        if (homeTick > 0 && !hadPage && !drawerOpen && !panelOpen && !menuOpen && !overviewOpen && !widgetPicker && drag.widgetMenu == null && drag.resizing == null) vm.goHome()
        if (homeTick > 0) paneReset++
        drawerOpen = false
        panelOpen = false
        menuOpen = false
        openFolder = null
        overviewOpen = false
        widgetPicker = false
        drag.widgetMenu = null
        drag.appMenu = null
        drag.resizing = null
    }
    BackHandler {
        paneReset++
        drawerOpen = false
        panelOpen = false
        menuOpen = false
        openFolder = null
        overviewOpen = false
        widgetPicker = false
        drag.widgetMenu = null
        drag.appMenu = null
        drag.resizing = null
    }
    // Something open on the home card (beside a page, unfolded): back closes that first, not the page
    val homeBusy = drawerOpen || panelOpen || menuOpen || openFolder != null || overviewOpen || widgetPicker ||
        drag.widgetMenu != null || drag.appMenu != null || drag.resizing != null
    SideEffect { Pages.homeBusy = homeBusy }
    // Back closes a page (its own screens go back first: their handlers come after this one). It follows your
    // finger: the page shrinks away from the edge as you swipe, and lets go if you change your mind.
    val backScope = rememberCoroutineScope()
    var settling by remember { mutableStateOf<Job?>(null) }
    PredictiveBackHandler(enabled = pageNow != null && !homeBusy) { events ->
        // (A swipe straight after another: the last one's settling stops here)
        settling?.cancel()
        try {
            events.collect { e ->
                Pages.backEdge = e.swipeEdge
                Pages.back = e.progress
            }
            val last = Pages.stack.size <= 1
            Pages.close()
            // (The last page goes away from where your finger left it; one underneath comes back full size)
            if (!last) settling = backScope.launch { animate(Pages.back, 0f, animationSpec = tween(300)) { v, _ -> Pages.back = v } }
        } catch (e: CancellationException) {
            settling = backScope.launch { animate(Pages.back, 0f, animationSpec = tween(220)) { v, _ -> Pages.back = v } }
            throw e
        }
    }

    // Live preview: unfolded, with Settings beside the home card, the part you just changed gives a little pulse
    val settingsBeside by rememberUpdatedState(twoCards && pageNow is Page.Settings)
    val changes = store.changes
    val changesAtStart = remember { changes }
    LaunchedEffect(changes) {
        try {
            // (Nothing changed yet, or not beside Settings: no pulse)
            if (changes == changesAtStart || !settingsBeside) return@LaunchedEffect
            val part = store.lastChanged?.let { HomePulse.partFor(it) } ?: return@LaunchedEffect
            // (a slider being dragged: once it settles)
            delay(140)
            HomePulse.part = part
            animate(HomePulse.amount, 1f, animationSpec = tween(150, easing = FastOutSlowInEasing)) { v, _ -> HomePulse.amount = v }
            animate(1f, 0f, animationSpec = tween(340, easing = FastOutSlowInEasing)) { v, _ -> HomePulse.amount = v }
        } finally {
            // (cut short by the next change, or nothing to pulse: back to normal size either way)
            if (HomePulse.amount != 0f) HomePulse.amount = 0f
        }
    }

    // Hold a dragged icon over the middle of another for a moment to make a folder. Pause anywhere else and the
    // icons slide over to make room for it.
    val haptics = LocalHapticFeedback.current
    val hoverAt by remember { derivedStateOf { drag.hover?.let { it to drag.zone(it) } } }
    val overRemove by remember { derivedStateOf { drag.overRemove || drag.overUninstall } }
    LaunchedEffect(hoverAt, drag.key, overRemove) {
        drag.folderTarget = null
        val carried = drag.key ?: return@LaunchedEffect
        if (overRemove) {
            drag.plan = null
            return@LaunchedEffect
        }
        // A widget being moved doesn't make folders; what it pushes aside is worked out below
        if (isWidgetKey(carried)) return@LaunchedEffect
        val (target, zone) = hoverAt ?: return@LaunchedEffect
        val existing = drag.shown(vm, target)
        val canFolder = existing != null && existing != carried && !isFolderKey(carried) && !isWidgetKey(existing) &&
            !drag.isGap(target) && !(drag.fromFolder != null && vm.folderFor(existing)?.id == drag.fromFolder)
        if (zone == DropZone.CENTER && canFolder) {
            delay(550)
            drag.folderTarget = target
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (!drag.reflow) {
            delay(180)
            drag.plan = drag.planFor(vm, target, zone)
        }
    }

    // Carrying a widget: pause over a spot and everything in the way (icons, other widgets) moves aside to show
    // where it would all go; dropping keeps it like that
    val widgetSpot by remember { derivedStateOf { if (isWidgetKey(drag.key) && !drag.overRemove) drag.widgetDrop(vm) else null } }
    LaunchedEffect(widgetSpot, drag.key) {
        val carried = drag.key?.takeIf { isWidgetKey(it) } ?: return@LaunchedEffect
        val spot = widgetSpot
        if (spot == null) {
            drag.plan = null
            return@LaunchedEffect
        }
        delay(150)
        // Let go (or picked up something else) while waiting: what's showing is already right
        if (drag.key != carried) return@LaunchedEffect
        drag.plan = vm.planWidgetMove(carried.removePrefix(WIDGET_PREFIX), spot)
    }
    // Done resizing: the page shows what was saved again
    LaunchedEffect(drag.resizing) {
        if (drag.resizing == null && !drag.active) drag.plan = null
    }

    // Log every posture change and time how long the new layout took to reach the screen.
    // ---- Folding and unfolding ----
    // Unfolding, the cards swing open on the hinge like the phone itself: with the home card on the left it swings
    // open from the fold like a book cover, and the drawer card slides out from behind it; with the home card on the
    // right, the drawer card swings open from the fold like a page. Without the drawer beside it, the cover's card
    // grows out to fill the big screen. Folding, the cover's home card flips into place as the cover comes on.
    var settledPosture by remember { mutableStateOf(screen.posture) }
    var foldMove by remember { mutableStateOf<FoldMove?>(null) }
    val folding = remember { Animatable(1f) }
    fun moveFor(from: Posture, to: Posture): FoldMove? = when {
        from == Posture.COVER && to == Posture.UNFOLDED -> FoldMove.UNFOLD
        from == Posture.UNFOLDED && to == Posture.COVER -> FoldMove.FOLD
        else -> null
    }
    // (The new screen's first frame is drawn before the animation can start: it starts from the beginning then)
    val pendingMove = moveFor(settledPosture, screen.posture)
    val move = pendingMove ?: foldMove
    val foldAt: () -> Float = { if (moveFor(settledPosture, screen.posture) != null) 0f else folding.value }
    LaunchedEffect(screen.posture) {
        val m = moveFor(settledPosture, screen.posture)
        if (m == null) {
            settledPosture = screen.posture
            // (nothing half-turned left behind)
            foldMove = null
            folding.snapTo(1f)
            return@LaunchedEffect
        }
        // (the long-press menu doesn't hang over the cards as they move)
        menuOpen = false
        foldMove = m
        folding.snapTo(0f)
        settledPosture = screen.posture
        // (a moment for the screen to wake)
        delay(FOLD_WAIT_MS)
        folding.animateTo(1f, tween(FOLD_MS, easing = FastOutSlowInEasing))
        foldMove = null
    }
    val foldDensity = LocalDensity.current.density

    LaunchedEffect(screen.posture, screen.widthDp, screen.heightDp) {
        Diag.log("Posture: ${screen.posture.label}, ${screen.widthDp}×${screen.heightDp}dp, display ${screen.displayId}")
        openFolder = null
        overviewOpen = false
        drag.resizing = null
        if (drag.active) {
            drag.cancel()
            Diag.log("Drag interrupted by the fold change; icon stayed in its spot")
        }
        val changedAt = Diag.lastConfigAt
        withFrameNanos { }
        val elapsed = SystemClock.uptimeMillis() - changedAt
        if (changedAt != 0L && elapsed < 3000) {
            Diag.lastRelayoutMs = elapsed
            Diag.log("New layout on screen ${elapsed}ms after the config change")
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var travel = 0f
                var inPane = false
                detectVerticalDragGestures(
                    onDragStart = {
                        travel = 0f
                        // (A swipe on the drawer beside the home card is the drawer's own)
                        inPane = paneNow?.contains(it) == true
                    },
                    onDragEnd = {
                        val threshold = 80.dp.toPx()
                        if (!inPane && !drag.active && !drawerOpen && openFolder == null && !overviewOpen && SystemClock.uptimeMillis() > multiTouchUntil) {
                            if (travel < -threshold) run(store[S.gesture(GestureSlot.SWIPE_UP)])
                            if (travel > threshold) run(store[S.gesture(GestureSlot.SWIPE_DOWN)])
                        }
                        travel = 0f
                    },
                    onDragCancel = { travel = 0f },
                    onVerticalDrag = { _, dy -> travel += dy },
                )
            }
            .pointerInput(Unit) {
                // Two-finger gestures: pinch, and two-finger swipe down. Watches without taking touches from anything.
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // (A page opened by this touch comes out of it)
                    Pages.touched(first.position)
                    val onPane = paneNow?.contains(first.position) == true
                    var startDist = -1f
                    var startCenter = Offset.Zero
                    var lastDist = 0f
                    var lastCenter = Offset.Zero
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val down = event.changes.filter { it.pressed }
                        if (down.size >= 2) {
                            multiTouchUntil = SystemClock.uptimeMillis() + 400
                            val a = down[0].position
                            val b = down[1].position
                            val dist = (a - b).getDistance()
                            val center = (a + b) / 2f
                            if (startDist < 0f) {
                                startDist = dist
                                startCenter = center
                            }
                            lastDist = dist
                            lastCenter = center
                        }
                    } while (event.changes.any { it.pressed })
                    if (!onPane && startDist > 0f && !drag.active && !drawerOpen && openFolder == null && !overviewOpen) {
                        val dy = lastCenter.y - startCenter.y
                        when {
                            lastDist < startDist * 0.65f -> run(store[S.gesture(GestureSlot.PINCH)])
                            dy > 100.dp.toPx() && lastDist > startDist * 0.7f -> run(store[S.gesture(GestureSlot.TWO_FINGER_DOWN)])
                        }
                    }
                }
            }
            .onRightClick(behind = true) {
                if (Pages.shown == null && !drawerOpen && openFolder == null && !overviewOpen && !menuOpen && !widgetPicker && drag.widgetMenu == null && drag.appMenu == null) {
                    drag.resizing = null
                    menuOpen = true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { drag.resizing = null },
                    onDoubleTap = { run(store[S.gesture(GestureSlot.DOUBLE_TAP)]) },
                    onLongPress = {
                        if (Pages.shown != null && !twoCardsNow) return@detectTapGestures
                        menuOpen = true
                        if (!hintSeen) {
                            hintSeen = true
                            prefs.edit().putBoolean(Prefs.HINT_SEEN, true).apply()
                        }
                    },
                )
            },
    ) {
      // The blurred, tinted wallpaper around the card
      CardBackdrop(backdrop, cardTintColor)
      CompositionLocalProvider(LocalHomeLook provides look, LocalLabelColor provides homeLabels, LocalCardStyle provides card) {
        // The drawer card swaps in for the home card: the home card fades as the drawer card comes up (it stays fully
        // there while an app is carried out of the drawer onto it)
        val swap = remember { Animatable(0f) }
        // Opening grows the search bar out of the dock; closing shrinks the card into the top bar
        var closing by remember { mutableStateOf(false) }
        LaunchedEffect(drawerOpen, drag.fromDrawer) {
            // An app carried out of the drawer: the home card is back at once, and stays when the drawer then closes
            if (drag.fromDrawer) {
                swap.snapTo(0f)
            } else if (!drawerOpen && Pages.shown?.from == PageFrom.Drawer && !twoCards) {
                // A page opened from the drawer slides in over it: the drawer stays until it's covered, then goes
                closing = false
                snapshotFlow { pageRise.value >= 1f || Pages.shown == null }.first { it }
                swap.snapTo(0f)
            } else {
                val open = drawerOpen
                closing = !open
                swap.animateTo(if (open) 1f else 0f, tween(if (open) DRAWER_OPEN_MS else DRAWER_CLOSE_MS, easing = LinearEasing))
            }
        }
        // (read when a page opens: from the open drawer, it slides in over it)
        SideEffect { Pages.drawerUp = drawerOpen && !twoCards }
        val progress: () -> Float = remember { { swap.value } }
        val isClosing: () -> Boolean = remember { { closing } }

        // Covered by the drawer or the page overview: the widgets underneath hold still
        CompositionLocalProvider(
            LocalWidgetsPaused provides (drawerOpen || overviewOpen || (pageCovers && !twoCards)),
            LocalDrawerProgress provides progress,
            LocalDrawerClosing provides isClosing,
        ) {
            Box(
                // The home card stays until the drawer card has turned black over it (read while drawing, so the
                // animation doesn't recompose the home screen every frame)
                Modifier
                    .fillMaxSize()
                    // (unfolding with it on the left, it's above the drawer card sliding out from behind it)
                    .zIndex(if (move == FoldMove.UNFOLD && twoCards && homeLeft) 1f else 0f)
                    .graphicsLayer {
                        val q = foldAt()
                        when (move) {
                            FoldMove.UNFOLD -> if (twoCards) {
                                if (homeLeft) {
                                    // Swings open from the fold, like a book cover
                                    val a = phase(q, 0f, 0.7f)
                                    transformOrigin = TransformOrigin(splitPx / screen.widthPx.coerceAtLeast(1), 0.5f)
                                    rotationY = -90f * (1f - a)
                                    cameraDistance = 16f * foldDensity
                                }
                            } else {
                                // The cover's card grows out to fill the big screen
                                val k = 0.72f + 0.28f * q
                                scaleX = k
                                scaleY = k
                                alpha = phase(q, 0f, 0.35f)
                            }
                            FoldMove.FOLD -> {
                                // Flips into place on the cover
                                rotationY = 90f * (1f - q)
                                cameraDistance = 16f * foldDensity
                            }
                            null -> Unit
                        }
                    }
                    .graphicsLayer {
                    // (closing, it's simply there underneath as the drawer shrinks away)
                    alpha = when {
                        // (a page fully over it: not drawn; the moment it starts to go, the home card is back under it)
                        // (A back swipe on the last page shows it underneath)
                        !twoCards && pageRise.value >= 1f && (Pages.back == 0f || Pages.stack.size > 1) -> 0f
                        closing -> 1f
                        else -> 1f - phase(if (drag.active) 0f else swap.value, 0.4f, 0.05f)
                    }
                },
            ) {
                // A page coming up over the home card: the icons and widgets sink into it in a ripple from where it
                // came out (and pop back up as it goes)
                val sinkAt = when (val e = entry) {
                    is PageFrom.Point -> e.at
                    is PageFrom.Widget -> e.panel.center
                    is PageFrom.TopBar -> e.bar.center
                    PageFrom.Drawer -> null
                    null -> Offset(screen.widthPx / 2f, screen.heightPx / 2f)
                }
                val reach = hypot(screen.widthPx.toFloat(), screen.heightPx.toFloat())
                // (One holder, so a page coming and going doesn't redo the home screen; a back swipe on the last page
                // pops the icons back up as you go)
                val sink = remember { HomeSink { pageRise.value * (1f - if (Pages.stack.size <= 1) Pages.back else 0f) } }
                sink.at = sinkAt ?: Offset.Zero
                sink.reach = reach
                sink.on = !twoCards && sinkAt != null
                CompositionLocalProvider(LocalCardRegion provides homeRegion, LocalHomeSink provides sink) {
                    HomeLayout(screen, vm, drag, showHint = false, split = twoCards)
                }
            }
        }

        // Beside the home card: the drawer card, always open
        if (twoCards) {
            CompositionLocalProvider(
                LocalCardRegion provides drawerRegion,
                LocalDrawerProgress provides { 1f },
                LocalDrawerClosing provides { false },
            ) {
                // A page coming up in the drawer's half: the drawer card flips over, and the page is on its back
                val flipDensity = LocalDensity.current.density
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        // Unfolding: it slides out from behind the home card on the left, or swings open from the fold
                        // like a page when the home card is on the right
                        if (move == FoldMove.UNFOLD) {
                            val q = foldAt()
                            if (homeLeft) {
                                // (once the home card is most of the way open)
                                val b = phase(q, 0.45f, 0.55f)
                                translationX = -(1f - b) * (screen.widthPx - splitPx)
                                alpha = if (b > 0f) 1f else 0f
                            } else {
                                val a = phase(q, 0f, 0.75f)
                                transformOrigin = TransformOrigin(splitPx / screen.widthPx.coerceAtLeast(1), 0.5f)
                                rotationY = 90f * (1f - a)
                                cameraDistance = 16f * flipDensity
                            }
                        }
                    }.graphicsLayer {
                        val p = pageRise.value
                        alpha = if (p < 0.5f) 1f else 0f
                        rotationY = p * 180f
                        cameraDistance = 16f * flipDensity
                    },
                ) {
                    AppDrawer(
                        vm, drag, drawerLookFor(paneLook = true), startWithSearch = false, onClose = { },
                        pane = true, searchRequest = searchRequest, reset = paneReset,
                    )
                }
            }
        }

        // The drawer card over the home card: there from the moment it starts opening until it has finished closing
        if (!twoCards) {
            val shown by remember { derivedStateOf { drawerOpen || swap.value > 0f } }
            if (shown) {
                // (No dock: the search bar just fades in where it is)
                val from = if (look.dockPosition == DockPosition.NONE) Rect.Zero else dockRect
                CompositionLocalProvider(
                    LocalDrawerProgress provides progress,
                    LocalDrawerClosing provides isClosing,
                    LocalCardDockRect provides from,
                    LocalCardTopBarRect provides topBarRect,
                ) {
                    // (A page opened from it slides in over it; it slides away to the left, a step behind)
                    val fromDrawer = entry == PageFrom.Drawer && (pageNow ?: lastPage) != null
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (fromDrawer) {
                                val p = pageRise.value
                                translationX = -p * size.width * 0.3f
                                alpha = 1f - 0.6f * p
                            }
                        },
                    ) {
                        AppDrawer(vm, drag, drawerLookFor(), startWithSearch = drawerSearch, onClose = { drawerOpen = false })
                    }
                }
            }
        }

        // A page on its own card: over the home card, or beside it in the drawer's half (there while it goes away too)
        val page = pageNow ?: lastPage
        if (page != null) {
            PageCard(page, entry, pageRise, if (twoCards) drawerRegion else PaddingValues(0.dp), card, beside = twoCards, onClose = { Pages.close() })
        }

        openFolder?.let { (id, ref) ->
            val folder = vm.folders[id]
            if (folder == null) {
                LaunchedEffect(id) { openFolder = null }
            } else {
                val anchor = drag.bounds[ref]
                val w = screen.widthPx.toFloat()
                val h = screen.heightPx.toFloat()
                // On the unfolded screen a folder opens within its own half
                val region = if (twoCards) {
                    // Side by side: within the home card's half
                    if (homeLeft) Rect(0f, 0f, splitPx, h) else Rect(splitPx, 0f, w, h)
                } else if (screen.posture == Posture.UNFOLDED && screen.widthDp > screen.heightDp && anchor != null) {
                    val hinge = (screen.hingeCenterPx ?: (screen.widthPx / 2)).toFloat()
                    if (anchor.center.x < hinge) Rect(0f, 0f, hinge, h) else Rect(hinge, 0f, w, h)
                } else {
                    Rect(0f, 0f, w, h)
                }
                FolderOverlay(
                    folder = folder,
                    vm = vm,
                    drag = drag,
                    anchor = anchor,
                    region = region,
                    style = store[S.folderOpen],
                    view = store[S.folderView],
                    columns = store[S.folderCols],
                    rowDirection = store[S.folderRow],
                    onClose = { openFolder = null },
                )
            }
        }

        // Asked once per pick-up, not on every frame of the drag
        val carriedKey = drag.key
        val canUninstallCarried = remember(carriedKey) { vm.canUninstall(carriedKey) }
        if (drag.active) RemoveZone(drag, canUninstall = canUninstallCarried)

        // A widget being moved: where it would land, and the widget under your finger
        drag.key?.let { carried -> vm.widgetFor(carried)?.let { CarriedWidget(it, vm, drag) } }

        // The icon under your finger while dragging
        drag.key?.takeIf { !isWidgetKey(it) }?.let { carried ->
            val sizePx = with(LocalDensity.current) { 64.dp.toPx() }
            ItemIcon(
                key = carried,
                vm = vm,
                size = 64.dp,
                showLabel = false,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (drag.pointer.x - sizePx / 2).roundToInt(),
                            (drag.pointer.y - sizePx / 2).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        alpha = 0.92f
                    },
            )
        }

        AnimatedVisibility(visible = menuOpen, enter = fadeIn(), exit = fadeOut()) {
            HomeMenu(
                onSettings = {
                    menuOpen = false
                    SettingsActivity.open(activity)
                },
                onThemes = {
                    menuOpen = false
                    SettingsActivity.open(activity, route = Route.THEMES)
                },
                onWallpaper = {
                    menuOpen = false
                    SettingsActivity.open(activity, route = Route.WALLPAPER)
                },
                onPages = {
                    menuOpen = false
                    overviewOpen = true
                },
                onWidgets = {
                    menuOpen = false
                    widgetPicker = true
                },
                onDismiss = { menuOpen = false },
            )
        }

        AnimatedVisibility(visible = widgetPicker, enter = fadeIn(), exit = fadeOut()) {
            WidgetPicker(
                onPick = { kind ->
                    if (vm.addWidget(kind, vm.currentPage)) {
                        widgetPicker = false
                        if (kind.weather) Weather.refresh(activity)
                    } else {
                        Toast.makeText(activity, "No room on this page for the ${kind.label.lowercase()}. Make some space, or try another page.", Toast.LENGTH_LONG).show()
                    }
                },
                onPickApp = { info ->
                    val cell = drag.cellSize
                    val spans = AppWidgets.spans(activity, info, cell.width.value, cell.height.value, vm.cols, vm.rows)
                    val page = vm.currentPage
                    if (vm.findSpace(page, spans.w, spans.h, spans.minW, spans.minH) == null) {
                        Toast.makeText(activity, "No room on this page for that widget. Make some space, or try another page.", Toast.LENGTH_LONG).show()
                    } else {
                        widgetPicker = false
                        AppWidgets.add(activity, info) { home, id ->
                            // The home screen may have been recreated while Android's screens showed: use the one now
                            val now = (home as? ComponentActivity)?.let { ViewModelProvider(it).get(HomeViewModel::class.java) } ?: vm
                            now.addAppWidget(page, id, info.provider.flattenToString(), spans)
                        }
                    }
                },
                sizeOf = { info ->
                    val cell = drag.cellSize
                    AppWidgets.spans(activity, info, cell.width.value, cell.height.value, vm.cols, vm.rows)
                },
                onDismiss = { widgetPicker = false },
            )
        }

        drag.widgetMenu?.let { id ->
            val widget = vm.widgets[id]
            if (widget == null) {
                LaunchedEffect(id) { drag.widgetMenu = null }
            } else {
                WidgetMenu(
                    widget = widget,
                    canResize = !drag.reflow,
                    onResize = {
                        drag.widgetMenu = null
                        drag.resizing = id
                    },
                    onKind = { kind ->
                        if (vm.changeWidgetKind(id, kind)) {
                            drag.widgetMenu = null
                            if (kind.weather) Weather.refresh(activity)
                        }
                    },
                    onSettings = {
                        drag.widgetMenu = null
                        SettingsActivity.open(activity, route = Route.WIDGETS, widget = vm.widgets[id])
                    },
                    onRemove = {
                        drag.widgetMenu = null
                        vm.removeWidget(id)
                    },
                    onDismiss = { drag.widgetMenu = null },
                    onReconfigure = {
                        drag.widgetMenu = null
                        AppWidgets.reconfigure(activity, widget.appWidgetId)
                    },
                    onGlass = { vm.setWidgetGlass(id, it) },
                )
            }
        }

        drag.appMenu?.let { (key, ref) ->
            val app = vm.apps[key]
            if (app == null) {
                LaunchedEffect(key) { drag.appMenu = null }
            } else {
                AppMenu(
                    app = app,
                    canUninstall = vm.canUninstall(key),
                    onHome = ref != null,
                    onInfo = {
                        drag.appMenu = null
                        vm.appInfo(app)
                    },
                    onUninstall = {
                        drag.appMenu = null
                        vm.uninstall(key)
                    },
                    onRemove = {
                        drag.appMenu = null
                        // Only if it's still there (the layout may have changed while the menu was open)
                        ref?.takeIf { vm.keyAt(it) == key }?.let { vm.remove(it) }
                    },
                    onAddToHome = {
                        drag.appMenu = null
                        vm.addToHome(key)
                    },
                    onDismiss = { drag.appMenu = null },
                )
            }
        }

        if (drag.resizing != null) {
            if (drag.resizing?.let { vm.widgets[it] } == null) LaunchedEffect(Unit) { drag.resizing = null }
            ResizeBar(onDone = { drag.resizing = null })
        }

        AnimatedVisibility(visible = overviewOpen, enter = fadeIn() + scaleIn(initialScale = 1.08f), exit = fadeOut() + scaleOut(targetScale = 1.08f)) {
            PageOverview(
                vm = vm,
                // Pages of the layout showing: the unfolded screen's own one has its own count
                onAddPage = { store.set(if (board == Board.INNER) S.innerPages else S.pages, value = (vm.pages + 1).coerceAtMost(HomeViewModel.MAX_PAGES)) },
                onPagesChanged = { store.set(if (board == Board.INNER) S.innerPages else S.pages, value = vm.pages) },
                onClose = { overviewOpen = false },
            )
        }

        AnimatedVisibility(visible = panelOpen, enter = fadeIn(), exit = fadeOut()) {
            TestPanel(activity, vm, screen, onClose = { panelOpen = false })
        }

        if (lockPrompt) {
            AlertDialog(
                onDismissRequest = { lockPrompt = false },
                title = { Text("Turn on Quartz Lock") },
                text = {
                    Text(
                        "To lock your screen with a gesture, Android needs you to turn on Quartz Lock in " +
                            "Accessibility settings. It can only lock the screen: it can't read your screen or " +
                            "anything you type.",
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        lockPrompt = false
                        LockService.openSettings(activity)
                    }) { Text("Open settings") }
                },
                dismissButton = { TextButton(onClick = { lockPrompt = false }) { Text("Not now") } },
            )
        }
      }
    }
}

/** Shown at the top while dragging. Dropping a home icon here takes it off the home screen (it stays installed). */
@Composable
private fun RemoveZone(drag: DragController, canUninstall: Boolean) {
    val label = if (drag.fromDrawer) "Cancel" else "Remove from home"
    DisposableEffect(Unit) {
        onDispose {
            drag.removeZone = Rect.Zero
            drag.uninstallZone = Rect.Zero
        }
    }
    if (!canUninstall) {
        SideEffect { drag.uninstallZone = Rect.Zero }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            Modifier
                .onGloballyPositioned { drag.removeZone = it.boundsInRoot() }
                .clip(RoundedCornerShape(24.dp))
                .background(if (drag.overRemove) Color(0xFFD9443B) else Color(0xCC1A1A22))
                .padding(horizontal = 28.dp, vertical = 14.dp),
        ) {
            Text("✕  $label", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        if (canUninstall) {
            Box(
                Modifier
                    .onGloballyPositioned { drag.uninstallZone = it.boundsInRoot() }
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (drag.overUninstall) Color(0xFFD9443B) else Color(0xCC1A1A22))
                    .padding(horizontal = 28.dp, vertical = 14.dp),
            ) {
                Text("🗑  Uninstall", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** The long-press menu on an empty spot of the home screen. */
@Composable
private fun HomeMenu(
    onSettings: () -> Unit,
    onThemes: () -> Unit,
    onWallpaper: () -> Unit,
    onPages: () -> Unit,
    onWidgets: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth(0.8f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF0221F2E))
                .padding(vertical = 8.dp),
        ) {
            MenuItem("Wallpaper", Icons.Rounded.Wallpaper, onWallpaper)
            MenuItem("Themes", Icons.Rounded.Style, onThemes)
            MenuItem("Widgets", Icons.Rounded.Widgets, onWidgets)
            MenuItem("Quartz settings", Icons.Rounded.Settings, onSettings)
            MenuItem("Pages", Icons.Rounded.GridView, onPages)
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Q.Text)
        Spacer(Modifier.width(16.dp))
        Text(text, color = Q.Text, fontSize = 16.sp)
    }
}

/** Pulls down the notification shade, the way most launchers do it. */
@SuppressLint("WrongConstant")
private fun expandNotifications(context: Context) {
    runCatching {
        val service = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
    }.onFailure {
        Diag.log("Couldn't open notifications: ${it.message}")
        Toast.makeText(context, "This phone didn't let Quartz open notifications", Toast.LENGTH_SHORT).show()
    }
}

/** Settings-driven look of the home screen, shared down the tree. */
data class HomeLook(
    /** The widgets' panels (the dock's color). */
    val panel: Color = Color.White.copy(alpha = 0.14f),
    val dockIconScale: Float = 1f,
    /** Where the dock sits on screen, reported by the dock itself. */
    val onDockBounds: (Rect) -> Unit = {},
    val labelsHome: Boolean = true,
    val labelsDock: Boolean = false,
    val labelsDrawer: Boolean = true,
    val iconScale: Float = 1f,
    /** Text and icon color on the widgets' panels, and on the wallpaper. */
    val onPanel: Color = Color.White,
    val onHome: Color = Color.White,
    val button: ButtonEnd? = null,
    val buttonIcon: ButtonIcon = ButtonIcon.QUARTZ,
    val openDrawer: () -> Unit = {},
    /** Opens the drawer ready to type (the top bar's search). */
    val openSearch: () -> Unit = {},
    /** Where the card's top bar is on screen, reported by the bar. */
    val onTopBarBounds: (Rect) -> Unit = {},
    val carryOver: Boolean = true,
    val innerCols: Int = 8,
    val innerRows: Int = 6,
    val dockPosition: DockPosition = DockPosition.BOTTOM,
    val dockAlign: DockAlign = DockAlign.END,
    val folderIcon: FolderIcon = FolderIcon.GRID2,
    val openFolder: (String, SlotRef) -> Unit = { _, _ -> },
    /** Swiping past the first (true) or last (false) page. */
    val onSwipePast: (Boolean) -> Unit = {},
)

val LocalHomeLook = compositionLocalOf { HomeLook() }

/** The color of icon labels where they're drawn: white on dark glass and wallpapers, dark on light ones. */
val LocalLabelColor = compositionLocalOf { Color.White }

@Composable
internal fun Cell(
    ref: SlotRef,
    key: String?,
    iconSize: Dp,
    showLabel: Boolean,
    vm: HomeViewModel,
    drag: DragController,
    modifier: Modifier,
) {
    val app = key?.let { vm.apps[it] }
    val folder = vm.folderFor(key)
    val haptics = LocalHapticFeedback.current
    val look = LocalHomeLook.current

    DisposableEffect(ref) {
        onDispose { drag.bounds.remove(ref) }
    }

    // Slide in from wherever this icon was last drawn, when the icons make room for a drag (or spring back after)
    val glide = remember(ref) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val fromSlot = remember(ref, key) { key?.let { drag.lastSlot[it] } }
    LaunchedEffect(ref, key) {
        val here = drag.bounds[ref]?.topLeft
        val from = fromSlot?.takeIf { it != ref }?.let { drag.bounds[it]?.topLeft }
        // Not the icon being carried: it's hidden in its gap and shows up there when you let go
        // (or a widget being resized pushes it aside)
        val recent = key != drag.key && (drag.active || drag.resizing != null || SystemClock.uptimeMillis() - drag.endedAt < 600)
        if (from != null && here != null && from != here && recent) {
            glide.snapTo(from - here)
            glide.animateTo(Offset.Zero, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
        } else {
            glide.snapTo(Offset.Zero)
        }
    }
    SideEffect {
        if (key != null) drag.lastSlot[key] = ref
    }

    // The icon being dragged keeps its gesture even when the icons sliding over put something else in its slot
    val held = drag.source == ref && drag.key != null
    val gestureKey = if (held) drag.key else key
    val gestureApp = gestureKey?.let { vm.apps[it] }
    val gestureFolder = vm.folderFor(gestureKey)
    val gestures = if (gestureKey == null || (gestureApp == null && gestureFolder == null)) Modifier else Modifier
        .pointerInput(ref, gestureKey) {
            detectTapGestures(
                onTap = {
                    if (gestureFolder != null) look.openFolder(gestureFolder.id, ref)
                    else if (gestureApp != null) vm.launch(gestureApp, drag.bounds[ref]?.toAndroidRect())
                },
                onLongPress = { }, // long press belongs to dragging
            )
        }
        .pointerInput(ref, gestureKey) {
            var moved = 0f
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    moved = 0f
                    val origin = drag.bounds[ref]?.topLeft ?: Offset.Zero
                    // bounds are measured outside the 2.dp padding; `local` is inside it
                    val pad = 2.dp.toPx()
                    drag.start(ref, gestureKey, origin + Offset(pad, pad) + local)
                },
                onDrag = { change, amount ->
                    change.consume()
                    moved += amount.getDistance()
                    drag.moveBy(amount)
                },
                onDragEnd = {
                    // Held and let go without moving: an app's menu (app info, uninstall, remove)
                    if (moved < viewConfiguration.touchSlop * 2 && gestureApp != null) {
                        drag.cancel()
                        drag.appMenu = gestureApp.key to ref
                    } else {
                        drag.drop(vm)
                    }
                },
                onDragCancel = { drag.cancel() },
            )
        }

    val hovered by remember(ref) { derivedStateOf { drag.hover == ref && drag.source != ref && drag.plan == null && !isWidgetKey(drag.key) } }
    val folderArmed = drag.folderTarget == ref
    val sink = LocalHomeSink.current
    Box(
        modifier
            .onGloballyPositioned { drag.bounds[ref] = it.boundsInRoot() }
            // (sinking as a page comes up over it; a pulse when its look changes in Settings beside it)
            .sink(sink) { drag.bounds[ref]?.center }
            .pulse(PulsePart.ICONS, 0.12f)
            .padding(2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    folderArmed -> Q.Accent.copy(alpha = 0.45f)
                    hovered -> Color.White.copy(alpha = 0.18f)
                    else -> Color.Transparent
                },
            )
            // A right click opens an app's menu at once (a folder just opens)
            .onRightClick(enabled = app != null || folder != null) {
                if (folder != null) look.openFolder(folder.id, ref) else if (app != null) drag.appMenu = app.key to ref
            }
            .then(gestures),
        contentAlignment = Alignment.Center,
    ) {
        if (key != null && (app != null || folder != null)) {
            ItemIcon(
                key = key,
                vm = vm,
                size = iconSize,
                showLabel = showLabel,
                modifier = Modifier
                    .alpha(if (drag.active && key == drag.key && (drag.source == ref || drag.isGap(ref))) 0f else 1f)
                    .graphicsLayer {
                        val s = if (folderArmed) 1.12f else 1f
                        scaleX = s
                        scaleY = s
                        translationX = glide.value.x
                        translationY = glide.value.y
                    },
            )
        }
    }
}

@Composable
fun AppIcon(app: AppEntry, size: Dp, showLabel: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            StyledIcon(app, size, contentDescription = app.label)
            BadgeOverlay(store, listOf(app.component.packageName), size, Modifier.align(Alignment.TopEnd))
        }
        if (showLabel) {
            val color = LocalLabelColor.current
            Text(
                text = app.label,
                color = color,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = labelStyle(color),
                fontFamily = labelFont(),
                modifier = Modifier.padding(top = 4.dp).widthIn(max = size * 1.6f),
            )
        }
    }
}

/**
 * An app's icon as you've styled it for where it's shown, [size] across. A shadow is drawn on a slightly bigger
 * picture, which spills past [size] so the icon itself stays the same size.
 */
@Composable
fun StyledIcon(
    app: AppEntry,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    /** A style to show instead of the saved one (the settings preview). */
    spec: IconRender.Spec? = null,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val slot = LocalIconSlot.current
    val shared = remember(slot) { IconRender.specState(store, slot) }
    val s = spec ?: shared.value
    @Suppress("UNUSED_VARIABLE") val epoch = IconRender.epoch // drawn icons were thrown away: look again
    val drawn = IconRender.icon(context, app, s)
    // Still being drawn: redraw when new icons are ready (an icon already drawn doesn't need to)
    if (drawn == null && !s.plain) {
        @Suppress("UNUSED_VARIABLE") val ready = IconRender.version
    }
    // While a new style is being drawn, keep showing the last one rather than flashing back to the plain icon
    val last = remember(app.key) { arrayOfNulls<Pair<ImageBitmap, Float>>(1) }
    val shown: Pair<ImageBitmap, Float> = when {
        drawn != null -> drawn to (if (drawn !== app.icon) s.overscan else 1f)
        s.plain -> app.icon to 1f
        else -> last[0] ?: (app.icon to 1f)
    }
    if (drawn != null || s.plain) last[0] = shown
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Image(shown.first, contentDescription = contentDescription, modifier = Modifier.requiredSize(size * shown.second))
    }
}

/** Light labels get a soft dark shadow to lift them off busy wallpapers; dark labels get a faint light one. */
internal fun labelStyle(color: Color = Color.White) = TextStyle(
    shadow = if (color.luminance() > 0.5f) {
        Shadow(color = Color.Black.copy(alpha = 0.6f), offset = Offset(0f, 1f), blurRadius = 4f)
    } else {
        Shadow(color = Color.White.copy(alpha = 0.35f), offset = Offset(0f, 1f), blurRadius = 3f)
    },
)

@Composable
internal fun HintLine() {
    Text(
        "Phase 0 test · swipe up for apps · long-press empty space for the test panel",
        color = LocalLabelColor.current.copy(alpha = 0.75f),
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        style = labelStyle(LocalLabelColor.current),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

/** A fold or unfold, for the cards' animation as the other screen comes on. */
enum class FoldMove { UNFOLD, FOLD }

/** How long the cards take to swing open (or flip into place), and the moment given to the screen to wake first. */
const val FOLD_MS = 560
const val FOLD_WAIT_MS = 60L
