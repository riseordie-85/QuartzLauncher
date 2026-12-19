package com.tim.launcher.settings

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tim.launcher.quietTransitions
import kotlinx.coroutines.launch
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import com.tim.launcher.ui.Q
import com.tim.launcher.ui.QuartzTheme
import com.tim.launcher.wizard.SetupWizard

enum class Route { MAIN, HOME, DOCK, DRAWER, DRAWER_TAB, THEMES, CARD, ICONS, FONTS, WIDGETS, WALLPAPER, GESTURES, PRIVACY, ABOUT, WIZARD }

/** Quartz settings and the setup wizard, shown as a frosted sheet over the wallpaper. */
class SettingsActivity : ComponentActivity() {

    /** Plays the card's way out, then finishes (set once the card is showing). */
    private var leave: (() -> Unit)? = null
    private var leaving = false

    /** Closing plays the card's way out first: it fades back into the home screen. */
    override fun finish() {
        val out = leave
        if (out != null && !leaving) {
            leaving = true
            out()
        } else {
            super.finish()
            quietTransitions()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quietTransitions()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Real frosted glass where the device supports cross-window blur; a dark tint otherwise
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setBackgroundBlurRadius((48 * resources.displayMetrics.density).toInt())
        }

        val start = when {
            intent.getBooleanExtra(EXTRA_WIZARD, false) -> Route.WIZARD
            else -> Route.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_ROUTE) } ?: Route.MAIN
        }
        val store = SettingsStore.get(this)
        // A fresh Settings starts with an empty search
        if (savedInstanceState == null) SettingsSearch.last = ""
        // Opened from a widget's menu: that widget, for the preview
        val shownWidget = intent.getStringExtra(EXTRA_WIDGET)?.let { text ->
            runCatching { com.tim.launcher.WidgetJson.read(text).firstOrNull() }.getOrNull()
        }
        val type = detectDeviceType(this)
        store.ensureGridDefaults(type)
        if (start == Route.WIZARD) SetupNag.current = java.lang.ref.WeakReference(this)

        // The card look, for Settings' own card: its shadow, and the secondary color as the accent from the first frame
        com.tim.launcher.CardStyle.phoneDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val card = com.tim.launcher.CardStyle.of(store, com.tim.launcher.WallPalette.saved(this) ?: emptyList())
        Q.useAccent(card.secondary)

        setContent {
            QuartzTheme {
                var stack by remember { mutableStateOf(listOf(start)) }
                var editing by remember { mutableStateOf(type.primary) }
                // The widget these were opened from, as changed here (kept above the screens, so going to another
                // screen and back doesn't show it as it was)
                var widgetNow by remember { mutableStateOf(shownWidget) }
                fun go(route: Route) {
                    stack = stack + route
                }
                fun back() {
                    if (stack.size > 1) {
                        stack = stack.dropLast(1)
                    } else {
                        // Backing out of unfinished setup: give it a minute before it comes back
                        if (start == Route.WIZARD && !store[S.wizardDone]) SetupNag.backedOut()
                        finish()
                    }
                }
                BackHandler { back() }

                // Settings is a dark card, like the drawer, over the blurred home screen; the secondary color is
                // its accent. It rises into place as it opens.
                // Everything fades in over the home screen (whose surround is the same), so it reads as one card
                // turning into the other; closing, the reverse
                val rise = remember { Animatable(0f) }
                LaunchedEffect(Unit) { rise.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                val scope = rememberCoroutineScope()
                SideEffect {
                    leave = {
                        scope.launch {
                            rise.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                            finish()
                        }
                    }
                }
                val shape = RoundedCornerShape(com.tim.launcher.CARD_RADIUS)
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = rise.value }) {
                    // Around the card: the wallpaper blurred and tinted, as on the home screen
                    com.tim.launcher.CardSurround()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.systemBars)
                            .padding(horizontal = 10.dp)
                            .padding(top = 6.dp, bottom = 8.dp)
                            .graphicsLayer {
                                val p = rise.value
                                alpha = p
                                translationY = (1f - p) * 40.dp.toPx()
                                scaleX = 0.96f + 0.04f * p
                                scaleY = 0.96f + 0.04f * p
                            }
                            .then(if (card.shadow) Modifier.shadow(24.dp, shape, clip = false, ambientColor = card.glow, spotColor = card.glow) else Modifier)
                            .clip(shape)
                            .background(com.tim.launcher.CardDrawerColor),
                    ) {
                    AnimatedContent(
                        targetState = stack,
                        transitionSpec = {
                            // A new screen slides in from the right over the one it came from (which drifts left and
                            // fades); going back, the reverse
                            val forward = targetState.size >= initialState.size
                            val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                            ((slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(240))) togetherWith
                                (slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(240))))
                                // The screen sliding over the other is drawn on top (going back, that's the one leaving)
                                .apply { targetContentZIndex = if (forward) 1f else -1f }
                        },
                        label = "settings",
                    ) { s ->
                        val ctx = SettingsContext(store, type, editing, onEditing = { editing = it }, go = { go(it) }, back = { back() }, widget = widgetNow, onWidget = { widgetNow = it })
                        // Each screen has the card's own color, so the one under it doesn't show through as they slide
                        Box(Modifier.fillMaxSize().background(com.tim.launcher.CardDrawerColor)) {
                        when (s.last()) {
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
                            Route.WIZARD -> SetupWizard(store, type, onFinish = {
                                if (stack.size > 1) stack = stack.dropLast(1) else finish()
                            })
                        }
                        }
                    }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_WIZARD = "wizard"
        const val EXTRA_ROUTE = "route"
        const val EXTRA_WIDGET = "widget"

        fun open(context: Context, wizard: Boolean = false, route: Route? = null, widget: com.tim.launcher.HomeWidget? = null) {
            context.startActivity(
                Intent(context, SettingsActivity::class.java)
                    .putExtra(EXTRA_WIZARD, wizard)
                    .putExtra(EXTRA_ROUTE, route?.name)
                    .apply { if (widget != null) putExtra(EXTRA_WIDGET, com.tim.launcher.WidgetJson.write(listOf(widget))) }
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    // Asking for a particular screen: start fresh rather than bringing back an older settings window
                    .apply { if (route != null) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK) },
            )
        }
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
