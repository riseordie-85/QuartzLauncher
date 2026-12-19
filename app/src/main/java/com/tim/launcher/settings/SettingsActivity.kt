package com.tim.launcher.settings

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.Job
import androidx.compose.animation.core.animate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import com.tim.launcher.quietTransitions
import com.tim.launcher.wizard.SetupWizard

enum class Route { MAIN, HOME, DOCK, DRAWER, DRAWER_TAB, THEMES, CARD, ICONS, FONTS, WIDGETS, WALLPAPER, GESTURES, PRIVACY, ABOUT, WIZARD }

/**
 * Opens Quartz Settings from outside the launcher's own screen (the Quartz Settings app on your home screen or in the
 * drawer, say): Settings itself is a page inside the launcher (see [SettingsPage]), so this hands over and goes away.
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quietTransitions()
        open(
            this,
            wizard = intent.getBooleanExtra(EXTRA_WIZARD, false),
            route = Route.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_ROUTE) },
        )
        finish()
        quietTransitions()
    }

    companion object {
        const val EXTRA_WIZARD = "wizard"
        const val EXTRA_ROUTE = "route"

        /** Shows Settings (at [route], or setup) on its card in the launcher; [widget]: the widget it's for. */
        fun open(context: Context, wizard: Boolean = false, route: Route? = null, widget: com.tim.launcher.HomeWidget? = null) {
            val start = if (wizard) Route.WIZARD else route ?: Route.MAIN
            com.tim.launcher.Pages.open(context, com.tim.launcher.Page.Settings(start, widget))
        }
    }
}

/**
 * Quartz Settings and setup: a dark card, like the drawer, with the secondary color as its accent. A new screen
 * slides in from the right over the one it came from; going back, the reverse. Where it goes is kept on [page], so
 * coming back to it from the weather page finds it where you left it.
 */
@Composable
internal fun SettingsPage(page: com.tim.launcher.Page.Settings, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val type = remember { detectDeviceType(context).also { store.ensureGridDefaults(it) } }
    // A fresh Settings starts with an empty search
    remember(page) {
        if (page.fresh) SettingsSearch.last = ""
        page.fresh = false
        true
    }
    val stack = page.stack
    val editing = page.editing ?: type.primary
    fun go(route: Route) {
        page.stack = page.stack + route
    }
    fun back() {
        if (page.stack.size > 1) {
            page.stack = page.stack.dropLast(1)
        } else {
            // Backing out of unfinished setup: give it a minute before it comes back
            if (page.start == Route.WIZARD && !store[S.wizardDone]) SetupNag.backedOut()
            onClose()
        }
    }
    // Back follows your finger: the screen shrinks and slides toward the edge, the one before it showing behind,
    // and lets go if you change your mind. (On the first screen, the whole card does that instead: see Pages.)
    // Only while it's the page on top, and nothing on the home card beside it is open.
    var peek by remember { mutableFloatStateOf(0f) }
    var peekEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var peeking by remember { mutableStateOf(false) }
    // The screens as they were when the swipe started (that one follows your finger), and whether the last move
    // back was a swipe (then the screen behind carries on from where it was waiting, rather than sliding in afresh)
    var peeked by remember { mutableStateOf<List<Route>?>(null) }
    var swiped by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val top = com.tim.launcher.Pages.shown === page && !com.tim.launcher.Pages.homeBusy
    PredictiveBackHandler(enabled = top && page.stack.size > 1) { events ->
        settling?.cancel()
        swiped = false
        try {
            peeked = page.stack
            peeking = true
            events.collect { e ->
                peekEdge = e.swipeEdge
                peek = e.progress
            }
            // Gone back: the screen behind slides on in from where it was waiting
            swiped = true
            peeking = false
            back()
            settling = scope.launch {
                animate(peek, 0f, animationSpec = tween(360, easing = FastOutSlowInEasing)) { v, _ -> peek = v }
                peeked = null
                swiped = false
            }
        } catch (e: CancellationException) {
            settling = scope.launch {
                animate(peek, 0f, animationSpec = tween(220)) { v, _ -> peek = v }
                peeking = false
                peeked = null
            }
            throw e
        }
    }
    val ctx = SettingsContext(
        store, type, editing, onEditing = { page.editing = it }, go = { go(it) }, back = { back() },
        widget = page.widget, onWidget = { page.widget = it },
    )
    // The screen waiting behind doesn't take back presses (a search box on it, say): those are the real screen's
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val quietBack = remember(lifecycleOwner) {
        object : OnBackPressedDispatcherOwner {
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val lifecycle: androidx.lifecycle.Lifecycle get() = lifecycleOwner.lifecycle
        }
    }
    // How far left the screen behind waits while you swipe (as it would slide in)
    fun waiting(width: Float) = -width / 3f * (1f - 0.2f * peek)

    Box(Modifier.fillMaxSize()) {
        val under = stack.getOrNull(stack.size - 2)
        if (peeking && under != null && under != Route.WIZARD) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = waiting(size.width) }
                    .background(com.tim.launcher.CardDrawerColor),
            ) {
                CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides quietBack) {
                    SettingsScreen(under, ctx, page, onClose)
                }
            }
        }
        AnimatedContent(
            targetState = stack,
            transitionSpec = {
                // A new screen slides in from the right over the one it came from (which drifts left and fades); going
                // back, the reverse
                val forward = targetState.size >= initialState.size
                val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                val gesture = !forward && swiped
                val enter = if (gesture) {
                    // (from where it was waiting behind, already showing)
                    val from = peek
                    slideInHorizontally(spec) { (-it / 3f * (1f - 0.2f * from)).toInt() }
                } else {
                    slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(240))
                }
                (enter togetherWith (slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(240))))
                    // The screen sliding over the other is drawn on top (going back, that's the one leaving)
                    .apply { targetContentZIndex = if (forward) 1f else -1f }
            },
            label = "settings",
        ) { s ->
            // Each screen has the card's own color, so the one under it doesn't show through as they slide
            Box(
                Modifier
                    .fillMaxSize()
                    // (the one being swiped back from follows your finger, shrinking toward the edge)
                    .graphicsLayer {
                        val b = peek
                        if (b > 0f && s === peeked) {
                            val k = 1f - 0.08f * b
                            scaleX = k
                            scaleY = k
                            val away = if (peekEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                            translationX = away * size.width * 0.18f * b
                            shape = RoundedCornerShape(24.dp * b)
                            clip = true
                        }
                    }
                    .background(com.tim.launcher.CardDrawerColor),
            ) {
                SettingsScreen(s.last(), ctx, page, onClose)
            }
        }
    }
}

/** One Settings screen. */
@Composable
private fun SettingsScreen(route: Route, ctx: SettingsContext, page: com.tim.launcher.Page.Settings, onClose: () -> Unit) {
    when (route) {
        Route.MAIN -> MainSettings(ctx)
        Route.HOME -> HomeSettings(ctx)
        Route.DOCK -> DockSettings(ctx)
        Route.DRAWER -> DrawerSettings(ctx)
        Route.DRAWER_TAB -> TabEditor(ctx)
        Route.THEMES -> ThemesSettings(ctx)
        Route.CARD -> CardSettings(ctx)
        Route.ICONS -> CardIconSettings(ctx)
        Route.WIDGETS -> WidgetSettings(ctx)
        Route.FONTS -> FontSettings(ctx)
        Route.WALLPAPER -> WallpaperSettings(ctx)
        Route.GESTURES -> GestureSettings(ctx)
        Route.PRIVACY -> PrivacySettings(ctx)
        Route.ABOUT -> AboutSettings(ctx)
        Route.WIZARD -> SetupWizard(ctx.store, ctx.type, onFinish = {
            if (page.stack.size > 1) page.stack = page.stack.dropLast(1) else onClose()
        })
    }
}

/** What every settings screen needs: the store, the device, which screen is being edited, and navigation. */
class SettingsContext(
    val store: SettingsStore,
    val type: DeviceType,
    val editing: Scope,
    val onEditing: (Scope) -> Unit,
    val go: (Route) -> Unit,
    val back: () -> Unit,
    /** The widget whose settings were asked for from its menu, to show in the preview. */
    val widget: com.tim.launcher.HomeWidget? = null,
    /** That widget changed on its settings page. */
    val onWidget: (com.tim.launcher.HomeWidget) -> Unit = {},
)
