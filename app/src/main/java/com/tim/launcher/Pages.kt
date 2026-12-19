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
import com.tim.launcher.ui.QuartzTheme

/** A page Quartz shows inside the launcher, on a card of its own: no separate window, so every move is ours. */
sealed interface Page {
    /** The weather page, at [place] ([com.tim.launcher.weather.Weather.ME] or a saved place's key). */
    data class Weather(val place: String) : Page
}

/** Which page is showing over the home screen (or beside it, unfolded), if any. */
object Pages {
    var shown by mutableStateOf<Page?>(null)
        private set

    /** Shows [page]. From outside the home screen (another Quartz window), the home screen comes forward with it. */
    fun open(context: Context, page: Page) {
        shown = page
        if (context.activity() !is HomeActivity) {
            context.startActivity(Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun close() {
        shown = null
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
 * place as [rise] goes to 1 and sinks away as it goes back to 0. Moving from one page to another, the new one slides
 * in like the next home page.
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
                .cardFill(card)
                .cardOverlay(card)
                // (Taps on the card itself are the page's)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            QuartzTheme {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                        (slideInHorizontally(spec) { it / 4 } + fadeIn(tween(280))) togetherWith
                            (slideOutHorizontally(spec) { -it / 4 } + fadeOut(tween(200)))
                    },
                    label = "page",
                ) { shown ->
                    when (shown) {
                        is Page.Weather -> com.tim.launcher.weather.WeatherPage(shown.place, card.onCard, onClose)
                    }
                }
            }
        }
    }
}
