package com.tim.launcher

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tim.launcher.settings.Route
import com.tim.launcher.settings.Scope
import com.tim.launcher.settings.SettingsPage
import com.tim.launcher.ui.QuartzTheme

/**
 * A page Quartz shows inside the launcher, on a card of its own: no separate window, so every move is ours. Each
 * opening is a page of its own (they're compared by identity).
 */
sealed class Page {
    /** The weather page, at [place] ([com.tim.launcher.weather.Weather.ME] or a saved place's key). */
    class Weather(val place: String) : Page()

    /** Settings (or setup), starting at [start]; [widget]: the widget it was opened for, as changed here. */
    class Settings(val start: Route, widget: HomeWidget? = null) : Page() {
        /** The screens you've gone through, the one showing last (kept here so coming back finds it where it was). */
        var stack by mutableStateOf(listOf(start))
        var widget by mutableStateOf(widget)
        /** Which screen's layout is being edited (null: the one you're on). */
        var editing by mutableStateOf<Scope?>(null)
        val setup get() = start == Route.WIZARD
    }
}

/**
 * The pages showing over the home screen (or beside it, unfolded), the top one last. Opening a different kind of
 * page from one (the weather from Settings, say) goes on top of it, and back returns to it; opening the same kind
 * again takes its place.
 */
object Pages {
    var stack by mutableStateOf<List<Page>>(emptyList())
        private set

    /** Whether the last change went deeper (a page on top) or back: which way the pages slide. */
    var forward by mutableStateOf(true)
        private set

    val shown: Page? get() = stack.lastOrNull()

    /** Shows [page]. From outside the home screen (another Quartz window), the home screen comes forward with it. */
    fun open(context: Context, page: Page) {
        val top = stack.lastOrNull()
        forward = true
        stack = if (top != null && top::class == page::class) stack.dropLast(1) + page else stack + page
        if (context.activity() !is HomeActivity) {
            context.startActivity(Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Back: the page underneath, or the home screen. */
    fun close() {
        forward = false
        stack = stack.dropLast(1)
    }

    /** Home: every page goes. */
    fun closeAll() {
        forward = false
        stack = emptyList()
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** How long a page takes to come up, and to go away again. */
const val PAGE_IN_MS = 420
const val PAGE_OUT_MS = 260

/**
 * The card a page sits on, in [region] (the drawer's half beside the home card, or the whole screen). It rises into
 * place as [rise] goes to 1 and sinks away as it goes back to 0. Moving to another page, the new one slides in from
 * the right over the one it came from; going back, the reverse (as Settings' own screens do). Each page brings its
 * own card color: the weather is on the home card's colors, Settings on the dark card.
 */
@Composable
internal fun PageCard(page: Page, rise: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, region: PaddingValues, card: CardStyle, onClose: () -> Unit) {
    val shape = RoundedCornerShape(CARD_RADIUS)
    Box(
        Modifier
            .fillMaxSize()
            .padding(region)
            // A tap around the card closes it; nothing around it reaches what's underneath
            .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }, onLongPress = { }, onDoubleTap = { }) }
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 10.dp)
            .padding(top = 6.dp, bottom = 8.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = rise.value
                    alpha = p
                    translationY = (1f - p) * 40.dp.toPx()
                    scaleX = 0.96f + 0.04f * p
                    scaleY = 0.96f + 0.04f * p
                }
                .then(if (card.shadow) Modifier.shadow(24.dp, shape, clip = false, ambientColor = card.glow, spotColor = card.glow) else Modifier)
                .clip(shape)
                // (Taps on the card itself are the page's)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            // Inside, nothing of the home screen's carries over (Settings' previews bring their own looks)
            QuartzTheme {
              CompositionLocalProvider(
                  LocalCardStyle provides null,
                  LocalHomeLook provides HomeLook(),
                  LocalLabelColor provides androidx.compose.ui.graphics.Color.White,
                  LocalWidgetsPaused provides false,
              ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = Pages.forward
                        val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                        ((slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(240))))
                            .apply { targetContentZIndex = if (forward) 1f else -1f }
                    },
                    label = "page",
                ) { shown ->
                    when (shown) {
                        is Page.Weather -> Box(Modifier.fillMaxSize().cardFill(card).cardOverlay(card)) {
                            com.tim.launcher.weather.WeatherPage(shown.place, card.onCard, onClose)
                        }
                        is Page.Settings -> Box(Modifier.fillMaxSize().background(CardDrawerColor)) {
                            SettingsPage(shown, onClose)
                        }
                    }
                }
              }
            }
        }
    }
}
