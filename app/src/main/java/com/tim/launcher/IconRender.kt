package com.tim.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import com.tim.launcher.wallpaper.WallRenderer
import com.tim.launcher.wallpaper.PatternStyle
import com.tim.launcher.settings.IconShadow
import com.tim.launcher.settings.DockEdge
import android.graphics.BlurMaskFilter
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.LinearGradient
import com.tim.launcher.settings.GradientDirection
import android.graphics.RadialGradient
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import com.tim.launcher.settings.IconBackground
import com.tim.launcher.settings.IconShape
import com.tim.launcher.settings.IconStyle
import com.tim.launcher.settings.S
import com.tim.launcher.settings.FolderColorMode
import com.tim.launcher.settings.StrokeStyle
import com.tim.launcher.settings.IconLook
import com.tim.launcher.settings.SettingsStore
import com.tim.launcher.settings.Setting
import com.tim.launcher.settings.orHome
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Where an icon is shown. Each place can use its own icon pack. */
enum class IconSlot { HOME, DOCK, DRAWER }

/** Which place the icons being drawn belong to; the dock and drawer set this for everything inside them. */
val LocalIconSlot = staticCompositionLocalOf { IconSlot.HOME }

/**
 * Draws app icons the way you've styled them: from an icon pack, cut to a shape, minimal (one-color) or not, on a
 * light, dark or colored background. Icons are drawn in the background and kept, so the home screen never waits;
 * until one is ready the app's own icon shows.
 */
object IconRender {

    data class Spec(
        val pack: String,
        val shape: IconShape,
        val force: Boolean,
        val style: IconStyle,
        val background: IconBackground,
        val color: Int,
        val color2: Int = 0,
        val pattern: PatternStyle = PatternStyle.NONE,
        val patternStrength: Float = 0.3f,
        val edge: DockEdge = DockEdge.NONE,
        val shadow: IconShadow = IconShadow.NONE,
        val patternSize: Float = 0.5f,
        val gradient: GradientDirection = GradientDirection.DIAGONAL,
        val stroke: StrokeSpec = StrokeSpec(),
        val patternWeight: Float = 0.5f,
        val patternAnchor: com.tim.launcher.wallpaper.PatternAnchor = com.tim.launcher.wallpaper.PatternAnchor.CENTER,
        val patternDark: Boolean = false,
    ) {
        /** Nothing to change: the app's own icon is used as it is. */
        val plain get() = pack.isEmpty() && shape == IconShape.SYSTEM && style == IconStyle.DEFAULT &&
            background == IconBackground.NONE && edge == DockEdge.NONE && shadow == IconShadow.NONE && stroke.none
        val key get() = "$pack|$shape|$force|$style|$background|$color|$color2|$pattern|$patternStrength|$edge|$shadow|$patternSize|$patternWeight|$patternAnchor|$patternDark|$gradient|" +
            if (stroke.none) "-" else "${stroke.style}|${stroke.color}|${stroke.width}"

        /** How much bigger than the icon its picture is drawn, to leave room for the shadow. */
        val overscan get() = if (shadow == IconShadow.NONE) 1f else OVERSCAN
    }

    /** Room around an icon for its shadow: the picture is this much bigger than the icon. */
    const val OVERSCAN = 1.25f

    /** Where icon settings are read from: the saved settings, or changes in settings that haven't been applied yet. */
    interface Values {
        fun <T> get(setting: Setting<T>): T

        /** A dock or drawer value, or the home screen's while that place has no value of its own. */
        fun <T> place(own: Setting<T>?, home: Setting<T>): T
    }

    private class Saved(private val store: SettingsStore) : Values {
        override fun <T> get(setting: Setting<T>): T = store[setting]
        override fun <T> place(own: Setting<T>?, home: Setting<T>): T = store.orHome(own, home)
    }

    fun specFor(store: SettingsStore, slot: IconSlot): Spec = specFor(Saved(store), slot)

    /** The saved settings, read the way [Values] reads them (a dock preview from settings, say). */
    fun saved(store: SettingsStore): Values = Saved(store)

    /**
     * The card look's icons: one look for the home screen, dock and drawer ([slot] no longer matters). Shape cuts
     * each icon to your shape, Standard leaves it as the app drew it, Minimal draws it in one color on a plate (the
     * secondary color, or your own), Icon pack uses a pack. Any of them can have a border.
     */
    @Suppress("UNUSED_PARAMETER")
    fun specFor(v: Values, slot: IconSlot): Spec {
        val border = if (v.get(S.cardIconBorder)) {
            StrokeSpec(StrokeStyle.SOLID, v.get(S.cardIconBorderColor), v.get(S.cardIconBorderWidth).dp)
        } else {
            StrokeSpec()
        }
        val shape = v.get(S.cardIconShape).let { if (it == IconShape.SYSTEM) IconShape.SQUIRCLE else it }
        return when (v.get(S.cardIconLook)) {
            IconLook.STANDARD -> Spec("", IconShape.SYSTEM, false, IconStyle.DEFAULT, IconBackground.NONE, 0, stroke = border)
            IconLook.SHAPE -> Spec("", shape, false, IconStyle.DEFAULT, IconBackground.NONE, 0, stroke = border)
            IconLook.MINIMAL -> Spec("", shape, false, IconStyle.MINIMAL, IconBackground.COLOR, minimalColor(v), stroke = border)
            IconLook.PACK -> Spec(v.get(S.iconPackHome), IconShape.SYSTEM, false, IconStyle.DEFAULT, IconBackground.NONE, 0, stroke = border)
        }
    }

    /** Minimal icons' plate: the secondary color (the wallpaper's, or the one you picked), unless you pick its own. */
    fun minimalColor(v: Values): Int = when {
        !v.get(S.cardMinimalAuto) -> v.get(S.cardMinimalColor)
        v.get(S.cardSecondaryAuto) -> WallPalette.secondary(WallPalette.current ?: emptyList())
        else -> v.get(S.cardSecondary)
    }

    /**
     * A folder's tile style: like the icons around it, or on a color (the folder's own, else the one for every
     * folder). On a color it keeps the icons' shape and border.
     */
    fun folderSpec(spec: Spec, store: SettingsStore, own: Int?): Spec {
        val color = own ?: store[S.cardFolderColor].takeIf { store[S.cardFolderMode] == FolderColorMode.COLOR } ?: return spec
        return spec.copy(background = IconBackground.COLOR, color = color, pattern = PatternStyle.NONE, edge = DockEdge.NONE)
    }

    /**
     * Bumped when newly drawn icons are ready, so icons still waiting for theirs swap in. Only icons that are
     * waiting watch it: an icon already showing its drawing doesn't redraw every time another one is ready
     * (that made scrolling the drawer stutter on slower devices while new icons were being drawn).
     */
    var version by mutableIntStateOf(0)
        private set

    /** Bumped when drawn icons are thrown away (a pack changed or an app updated), so every icon looks again. */
    var epoch by mutableIntStateOf(0)
        private set

    private val specStates = HashMap<IconSlot, State<Spec>>()

    /**
     * The style for [slot], worked out once and shared by every icon in that place (rather than each icon reading
     * every icon setting itself). Follows the settings as they change.
     */
    fun specState(store: SettingsStore, slot: IconSlot): State<Spec> =
        specStates.getOrPut(slot) { derivedStateOf { specFor(store, slot) } }

    // Same size as the apps' own icons, so styled ones are just as sharp
    private const val SIZE = 192
    private val cache = object : LruCache<String, ImageBitmap>(96 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    private val pending = HashSet<String>()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "quartz-icons").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val main = Handler(Looper.getMainLooper())

    /**
     * Kept for an icon that couldn't be drawn, so it isn't tried again on every redraw. [icon] hands back the
     * caller's own icon for it (not whichever copy happened to be loaded when it failed), so callers can tell.
     */
    private val FAILED = ImageBitmap(1, 1)

    /** The styled icon for [app], or null while it's being drawn (or when there's nothing to change). */
    /** Icons drawn exactly as their icon pack drew them (no shape, background or rim), by cache key. */
    private val asDrawn = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * True when [app]'s icon in [spec] is its pack's own picture, left as the pack drew it: nothing goes behind it
     * (no frosted glass), whatever background your other icons have.
     */
    fun drawnAsIs(app: AppEntry, spec: Spec): Boolean = (spec.key + "|" + app.key) in asDrawn

    fun icon(context: Context, app: AppEntry, spec: Spec): ImageBitmap? {
        if (spec.plain) return null
        val key = spec.key + "|" + app.key
        cache.get(key)?.let { return if (it === FAILED) app.icon else it }
        synchronized(pending) {
            if (!pending.add(key)) return null
        }
        val appContext = context.applicationContext
        worker.execute {
            // Already drawn while this waited (by Apply getting everything ready)
            if (cache.get(key) != null) {
                synchronized(pending) { pending.remove(key) }
                refreshSoon()
                return@execute
            }
            val bmp = runCatching { render(appContext, app, spec) }
                .onFailure { Diag.log("Icon for ${app.label} couldn't be drawn: ${it.message}") }
                .getOrNull()
            // Nothing to draw, or it failed: keep the app's own icon, so it isn't tried again on every redraw
            cache.put(key, bmp?.asImageBitmap() ?: FAILED)
            synchronized(pending) { pending.remove(key) }
            if (bmp != null) refreshSoon()
        }
        return null
    }

    /**
     * Draws every app's icon for each of [specs] ahead of time, so the home screen can switch to a new style all at
     * once. Reports progress on the main thread, then [onDone].
     */
    fun prepare(context: Context, apps: List<AppEntry>, specs: List<Spec>, onProgress: (Int, Int) -> Unit, onDone: () -> Unit) {
        val appContext = context.applicationContext
        worker.execute {
            // Whatever happens, say it's done, so the progress popup can't be left up
            try {
                val jobs = specs.filterNot { it.plain }.distinctBy { it.key }
                    .flatMap { spec -> apps.map { spec to it } }
                    .filter { (spec, app) -> cache.get(spec.key + "|" + app.key) == null }
                jobs.forEachIndexed { i, (spec, app) ->
                    val key = spec.key + "|" + app.key
                    if (cache.get(key) == null) {
                        val bmp = runCatching { render(appContext, app, spec) }
                            .onFailure { Diag.log("Icon for ${app.label} couldn't be drawn: ${it.message}") }
                            .getOrNull()
                        cache.put(key, bmp?.asImageBitmap() ?: FAILED)
                    }
                    if (i % 3 == 0 || i == jobs.lastIndex) main.post { onProgress(i + 1, jobs.size) }
                }
            } catch (t: Throwable) {
                Diag.log("Icons couldn't all be drawn ahead: ${t.message}")
            } finally {
                main.post {
                    version++
                    onDone()
                }
            }
        }
    }

    /** An app was updated or removed: redraw everything if it was an icon pack in use, else just its own icons. */
    fun packageChanged(pkg: String?) {
        if (pkg == null) return
        if (IconPacks.isLoaded(pkg)) {
            clear()
        } else {
            // Otherwise the app's own icon may have changed: drop what was drawn from the old one
            cache.snapshot().keys.filter { it.contains("|$pkg/") }.forEach { cache.remove(it) }
            main.post { epoch++ }
        }
    }

    private var refreshQueued = false

    /** Lets icons on screen swap in, once for a batch of newly drawn icons rather than once per icon. */
    private fun refreshSoon() {
        main.post {
            if (refreshQueued) return@post
            refreshQueued = true
            main.postDelayed({
                refreshQueued = false
                version++
            }, 60)
        }
    }

    /** Throws away drawn icons (a pack changed). */
    fun clear() {
        cache.evictAll()
        plates.evictAll()
        IconPacks.clear()
        main.post {
            epoch++
            version++
        }
    }

    // ---- Drawing ----

    /** The icon, then its rim of light and its shadow. */
    private fun render(context: Context, app: AppEntry, spec: Spec): Bitmap? {
        // The outline the rim follows: your shape, or the system's mask when the icon is left as the app drew it
        val outline = path(if (spec.shape == IconShape.SYSTEM) IconShape.SQUIRCLE else spec.shape, SIZE.toFloat())
        val cacheKey = spec.key + "|" + app.key
        masked = false
        val drawn = drawIcon(context, app, spec, outline) ?: return null
        val icon = drawn.first
        if (drawn.second) {
            // The pack's own picture: no rim along a shape it doesn't have, just its own shadow if you have one. A
            // border follows the picture's own outline.
            asDrawn += cacheKey
            val bordered = if (spec.stroke.none) icon else borderAround(icon, spec.stroke)
            return if (spec.shadow == IconShadow.NONE) bordered else withShadow(bordered, spec.shadow)
        }
        asDrawn -= cacheKey
        val plate = plateColor(spec)
        val light = isLight(plate ?: 0xFF000000.toInt())
        if (plate != null) {
            // On a background, the rim is drawn whole and trimmed to the shape, so it's as bright on a see-through
            // background (frosted glass) as on a solid one, the same as folders and the dock
            rimLayer(Canvas(icon), outline, spec.edge, light)
        } else {
            drawEdge(Canvas(icon), outline, SIZE.toFloat(), spec.edge, light)
        }
        // Only along an outline the icon really has: its background, your shape, or Android's mask for an app's own
        // icon. Not around a minimal icon's bare glyph, or an old-style icon that has no shape to follow.
        val hasOutline = plate != null || (spec.style == IconStyle.DEFAULT && (spec.shape != IconShape.SYSTEM || masked))
        // An old-style icon (no shape to follow) still gets its border, around its own outline
        val done = when {
            hasOutline -> icon.also { strokeInside(Canvas(it), outline, spec.stroke) }
            spec.style == IconStyle.DEFAULT && !spec.stroke.none -> borderAround(icon, spec.stroke)
            else -> icon
        }
        if (spec.shadow == IconShadow.NONE) return done
        // Frosted glass is see-through: no shadow under it, or the glass goes murky
        return withShadow(done, spec.shadow, cut = if (spec.background == IconBackground.FROSTED) outline else null)
    }

    /** Set while drawing an icon: its outline is Android's own mask for it (icons are drawn on one thread). */
    @Volatile
    private var masked = false

    /** An icon's size in dp at normal size, to turn a stroke's dp width into the icon picture's pixels. */
    private const val ICON_DP = 56f

    /**
     * [stroke] along [shape], pulled in by half its width so all of it shows inside the picture (the picture's
     * edge would cut off the outer half).
     */
    private fun strokeInside(canvas: Canvas, shape: Path, stroke: StrokeSpec) {
        if (stroke.none) return
        val s = SIZE.toFloat()
        val w = stroke.width * s / ICON_DP
        if (stroke.style == StrokeStyle.SOLID) {
            // A ring hugging the inside of the shape, cut by the shape itself, so its outer edge is exactly the icon's
            // edge (corners too). Laid first only over what's there, covering the icon's soft edge pixels so none of
            // the icon's color fringes outside the border; then laid again normally, so it's solid on a see-through
            // tile (a folder's veil).
            val ring = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val rc = Canvas(ring)
            ringPaint.color = stroke.color
            ringPaint.strokeWidth = 2f * w
            rc.drawPath(shape, ringPaint)
            val mask = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            fillShape(Canvas(mask), shape, 0xFF000000.toInt())
            rc.drawBitmap(mask, 0f, 0f, keepPaint)
            canvas.drawBitmap(ring, 0f, 0f, atopPaint)
            canvas.drawBitmap(ring, 0f, 0f, null)
            mask.recycle()
            ring.recycle()
            return
        }
        val inset = Path(shape)
        val k = ((s - w) / s).coerceAtLeast(0.5f)
        inset.transform(android.graphics.Matrix().apply { setScale(k, k, s / 2f, s / 2f) })
        Strokes.draw(canvas, inset, stroke, w)
    }

    /**
     * A border that follows the picture's own outline, for icons with no shape to trace (a pack's own picture, an
     * old-style icon): the icon shrinks a little and a solid copy of its outline, in the border color, is laid
     * around it. Recycles [icon].
     */
    private fun borderAround(icon: Bitmap, stroke: StrokeSpec): Bitmap {
        val s = SIZE.toFloat()
        val w = stroke.width * s / ICON_DP
        val inner = (SIZE - 2f * w).coerceAtLeast(SIZE * 0.6f).toInt()
        val small = Bitmap.createScaledBitmap(icon, inner, inner, true)
        val alpha = small.extractAlpha()
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val o = (SIZE - inner) / 2f
        // Laid on a layer at full strength, then the layer takes the border color's own see-through, so the copies
        // don't stack up darker where they overlap
        val see = (stroke.color ushr 24) and 0xFF
        val layer = canvas.saveLayerAlpha(null, see)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = stroke.color or (0xFF shl 24) }
        val steps = 24
        for (i in 0 until steps) {
            val a = 2.0 * PI * i / steps
            canvas.drawBitmap(alpha, o + (w * cos(a)).toFloat(), o + (w * sin(a)).toFloat(), paint)
        }
        canvas.restoreToCount(layer)
        canvas.drawBitmap(small, o, o, Paint(Paint.FILTER_BITMAP_FLAG))
        alpha.recycle()
        small.recycle()
        icon.recycle()
        return out
    }

    /** A rim of light along [shape], at full strength whatever's under it, kept inside the shape. */
    private fun rimLayer(canvas: Canvas, shape: Path, edge: DockEdge, lightPlate: Boolean) {
        if (edge == DockEdge.NONE) return
        val s = SIZE.toFloat()
        val mask = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        fillShape(Canvas(mask), shape, 0xFF000000.toInt())
        val rim = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val rc = Canvas(rim)
        drawEdge(rc, shape, s, edge, lightPlate, atop = false)
        rc.drawBitmap(mask, 0f, 0f, keepPaint)
        canvas.drawBitmap(rim, 0f, 0f, null)
        rim.recycle()
        mask.recycle()
    }

    /** The icon, and whether it's an icon pack's picture left exactly as the pack drew it. */
    private fun drawIcon(context: Context, app: AppEntry, spec: Spec, outline: Path): Pair<Bitmap, Boolean>? {
        val density = context.resources.displayMetrics.densityDpi
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        // Quartz Settings isn't a launcher activity, so Android won't resolve it: it wears Quartz's own icon
        val own: Drawable? = if (app.key == StarterApps.QUARTZ_SETTINGS) {
            runCatching { context.packageManager.getApplicationIcon(context.packageName) }.getOrNull()
        } else {
            launcherApps?.resolveActivity(Intent().setComponent(app.component), Process.myUserHandle())?.getIcon(density)
        }
        val theme = IconPacks.theme(context, spec.pack)
        val packIcon = theme?.let { IconPacks.iconFor(it, app.component) }
        // Nothing to draw from (the app was just removed): leave its own icon showing
        if (own == null && packIcon == null) return null

        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val s = SIZE.toFloat()
        val shape = path(if (spec.shape == IconShape.SYSTEM) IconShape.SQUIRCLE else spec.shape, s)
        val plate = plateColor(spec)

        if (spec.style == IconStyle.MINIMAL) {
            // One color: Android 13's monochrome icon when the app has one, otherwise a grey version of its icon
            if (plate != null) paintPlate(canvas, shape, spec, s)
            val ink = if (plate != null && isLight(plate)) 0xFF1E1D24.toInt() else 0xFFFFFFFF.toInt()
            val mono = (own as? AdaptiveIconDrawable)?.monochrome?.mutate()
            if (mono != null) {
                mono.colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
                drawLayer(canvas, mono, s, adaptive = true)
            } else {
                val icon = (packIcon ?: own)?.mutate() ?: return out to false
                icon.colorFilter = ColorMatrixColorFilter(minimalMatrix(isLight(plate ?: 0xFF000000.toInt())))
                drawInset(canvas, icon, s, if (plate != null) 0.62f else 0.8f)
                icon.colorFilter = null
            }
            return out to false
        }

        // An icon from the pack, exactly as the pack drew it: its own shape (or none), no background, tile or rim.
        // Your shape and background are for the icons the pack doesn't cover, unless you put them on every icon
        if (packIcon != null && !spec.force) {
            packIcon.setBounds(0, 0, SIZE, SIZE)
            packIcon.draw(canvas)
            return out to true
        }
        // The pack doesn't have this app: dress the app's icon in the pack's frame, if it has one
        if (theme != null && packIcon == null && !spec.force && plate == null && (theme.back.isNotEmpty() || theme.mask != null)) {
            if (own != null) packFrame(canvas, theme, own, app, s)
            return out to false
        }
        // Left as the app drew it
        if (spec.shape == IconShape.SYSTEM && !spec.force && plate == null) {
            val icon = packIcon ?: own ?: return out to false
            icon.setBounds(0, 0, SIZE, SIZE)
            icon.draw(canvas)
            // Android's own mask (a circle on many phones), scaled to the bounds just set
            (icon as? AdaptiveIconDrawable)?.let {
                outline.set(it.iconMask)
                masked = true
            }
            return out to false
        }

        // Cut to your shape, on your background if you picked one. The shape goes down first and the icon is drawn
        // into it, so the edge comes out smooth (a clipPath edge is jagged)
        fillShape(canvas, shape, 0xFF000000.toInt())
        val layer = canvas.saveLayer(null, cutPaint)
        val adaptive = own as? AdaptiveIconDrawable
        when {
            packIcon != null -> {
                if (plate != null) fillPlate(canvas, spec, s) else canvas.drawColor(0xFFF4F4F6.toInt())
                drawInset(canvas, packIcon, s, 0.78f)
            }
            adaptive != null -> {
                if (plate != null) fillPlate(canvas, spec, s) else adaptive.background?.let { drawLayer(canvas, it, s, adaptive = true) }
                adaptive.foreground?.let { drawLayer(canvas, it, s, adaptive = true) }
            }
            own != null -> {
                // An old-style icon with its own outline: sit it on a plate so it fills the shape neatly
                if (plate != null) fillPlate(canvas, spec, s) else canvas.drawColor(0xFFF4F4F6.toInt())
                drawInset(canvas, own, s, 0.7f)
            }
        }
        canvas.restoreToCount(layer)
        return out to false
    }

    private fun plateColor(spec: Spec): Int? = when (spec.background) {
        IconBackground.NONE -> null
        IconBackground.LIGHT -> 0xFFF4F4F6.toInt()
        IconBackground.DARK -> 0xFF1E1D24.toInt()
        // Frosted: the tint over the blurred wallpaper, which StyledIcon lays down behind the drawn icon
        IconBackground.COLOR, IconBackground.GRADIENT, IconBackground.FROSTED -> spec.color
    }

    /** The outline an icon in [spec] is cut to, as a Compose shape (for the frosted glass behind it). */
    fun outline(spec: Spec): androidx.compose.ui.graphics.Shape = IconOutline(if (spec.shape == IconShape.SYSTEM) IconShape.SQUIRCLE else spec.shape)

    private class IconOutline(private val shape: IconShape) : androidx.compose.ui.graphics.Shape {
        override fun createOutline(
            size: androidx.compose.ui.geometry.Size,
            layoutDirection: androidx.compose.ui.unit.LayoutDirection,
            density: androidx.compose.ui.unit.Density,
        ): androidx.compose.ui.graphics.Outline {
            val p = path(shape, 100f)
            p.transform(android.graphics.Matrix().apply { setScale(size.width / 100f, size.height / 100f) })
            return androidx.compose.ui.graphics.Outline.Generic(p.asComposePath())
        }

        override fun equals(other: Any?) = other is IconOutline && other.shape == shape
        override fun hashCode() = shape.hashCode()
    }

    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    /** The background inside the shape: a color or a corner-to-corner gradient, then the pattern, if any. */
    private fun fillPlate(canvas: Canvas, spec: Spec, s: Float) {
        val base = plateColor(spec) ?: return
        if (spec.background == IconBackground.GRADIENT) {
            platePaint.shader = when (spec.gradient) {
                GradientDirection.HORIZONTAL -> LinearGradient(0f, 0f, s, 0f, base, spec.color2, Shader.TileMode.CLAMP)
                GradientDirection.VERTICAL -> LinearGradient(0f, 0f, 0f, s, base, spec.color2, Shader.TileMode.CLAMP)
                GradientDirection.DIAGONAL -> LinearGradient(0f, 0f, s, s, base, spec.color2, Shader.TileMode.CLAMP)
                GradientDirection.RADIAL -> RadialGradient(s / 2f, s / 2f, s * 0.6f, base, spec.color2, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, s, s, platePaint)
            platePaint.shader = null
        } else {
            canvas.drawColor(base)
        }
        if (spec.pattern != PatternStyle.NONE) {
            // Sized as if the icon were a small piece of a screen, so a few facets or dots show across it
            // (Rings spread from the icon's own middle or corner)
            WallRenderer.drawPatternOnly(
                canvas, s, s * 3.5f, Rect(0, 0, s.toInt(), s.toInt()), spec.pattern, spec.patternStrength, spec.patternSize, spec.patternWeight,
                spec.patternAnchor, android.graphics.RectF(0f, 0f, s, s), spec.patternDark,
            )
        }
    }

    /** [fillPlate], cut to [shape] with a smooth edge. */
    private fun paintPlate(canvas: Canvas, shape: Path, spec: Spec, s: Float) {
        fillShape(canvas, shape, 0xFF000000.toInt())
        val layer = canvas.saveLayer(null, cutPaint)
        fillPlate(canvas, spec, s)
        canvas.restoreToCount(layer)
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        // Only where the icon already is, so the outer half of the line disappears and the edge stays smooth
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }

    /** The rim around an icon: a hairline, or light catching the edge (brightest top left, a glint bottom right). */
    private fun drawEdge(canvas: Canvas, shape: Path, s: Float, edge: DockEdge, lightPlate: Boolean, atop: Boolean = true) {
        // On its own layer (a folder's tile), the rim is drawn whole and trimmed to the shape afterwards
        val mode = if (atop) PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) else null
        rimPaint.xfermode = mode
        sheenPaint.xfermode = mode
        when (edge) {
            DockEdge.NONE -> return
            DockEdge.HAIRLINE -> {
                rimPaint.shader = null
                rimPaint.color = if (lightPlate) 0x40000000 else 0x55FFFFFF
                rimPaint.strokeWidth = s * 0.03f
                canvas.drawPath(shape, rimPaint)
            }
            DockEdge.SOFT, DockEdge.BRIGHT -> {
                val k = if (edge == DockEdge.BRIGHT) 1f else 0.6f
                fun w(a: Float) = (((a * k).coerceIn(0f, 1f) * 255).toInt() shl 24) or 0xFFFFFF
                rimPaint.color = 0xFFFFFFFF.toInt()
                rimPaint.shader = LinearGradient(
                    0f, 0f, s, s,
                    intArrayOf(w(0.95f), w(0.32f), w(0.12f), w(0.3f), w(0.75f)),
                    floatArrayOf(0f, 0.3f, 0.5f, 0.75f, 1f),
                    Shader.TileMode.CLAMP,
                )
                rimPaint.strokeWidth = s * if (edge == DockEdge.BRIGHT) 0.05f else 0.04f
                canvas.drawPath(shape, rimPaint)
                rimPaint.shader = null
                if (edge == DockEdge.BRIGHT) {
                    // A soft sheen across the top, as if the icon were a curved piece of glass
                    sheenPaint.shader = LinearGradient(0f, 0f, 0f, s * 0.5f, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, s, s * 0.5f, sheenPaint)
                    sheenPaint.shader = null
                }
            }
        }
    }

    // ---- Folders ----

    private val plates = LruCache<String, ImageBitmap>(16)

    /**
     * The outline of a folder's tile. Your icon shape; left as the system's, it's a rounded square (or the squircle
     * your icons use once they have a background).
     */
    fun folderPath(spec: Spec, s: Float): Path = when {
        spec.shape != IconShape.SYSTEM -> path(spec.shape, s)
        plateColor(spec) != null -> path(IconShape.SQUIRCLE, s)
        else -> Path().apply { addRoundRect(RectF(0f, 0f, s, s), s * 0.28f, s * 0.28f, Path.Direction.CW) }
    }

    /** How far in from the tile's edge a folder's little app grid sits, so it stays inside rounder shapes. */
    fun folderInset(spec: Spec): Float = when (if (spec.shape == IconShape.SYSTEM && plateColor(spec) != null) IconShape.SQUIRCLE else spec.shape) {
        IconShape.CIRCLE, IconShape.TEARDROP -> 0.11f
        IconShape.HEXAGON -> 0.16f
        IconShape.SQUIRCLE -> 0.04f
        else -> 0f
    }

    /** Ink for the folder glyph on the tile's background, or null to use the label color (no background). */
    fun folderInk(spec: Spec): Int? = plateColor(spec)?.let { if (isLight(it)) 0xFF1E1D24.toInt() else 0xFFFFFFFF.toInt() }

    /**
     * A folder's tile drawn in your icon style: its shape, background (color, gradient, pattern, see-through), rim
     * of light and shadow. With no background it's a [veil] with a faint [line] round it, as before. Drawn
     * [Spec.overscan] times the tile's size when it has a shadow.
     */
    fun folderPlate(spec: Spec, veil: Int, line: Int): ImageBitmap? {
        val key = "folder|${spec.key}|$veil|$line"
        plates.get(key)?.let { return if (it === FAILED) null else it }
        synchronized(pending) {
            if (!pending.add(key)) return null
        }
        // Drawn alongside the icons, on their thread (they share the brushes)
        worker.execute {
            val bmp = runCatching { renderFolder(spec, veil, line) }
                .onFailure { Diag.log("A folder tile couldn't be drawn: ${it.message}") }
                .getOrNull()
            plates.put(key, bmp?.asImageBitmap() ?: FAILED)
            synchronized(pending) { pending.remove(key) }
            if (bmp != null) refreshSoon()
        }
        return null
    }

    private fun renderFolder(spec: Spec, veil: Int, line: Int): Bitmap {
        val s = SIZE.toFloat()
        val shape = folderPath(spec, s)
        val plate = plateColor(spec)
        val mask = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        fillShape(Canvas(mask), shape, 0xFF000000.toInt())

        val body = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(body)
        if (plate != null) paintPlate(canvas, shape, spec, s) else fillShape(canvas, shape, veil)

        // The rim goes on its own layer, then is trimmed to the shape: on a see-through tile it still shows
        val rim = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val rc = Canvas(rim)
        if (spec.edge != DockEdge.NONE) {
            drawEdge(rc, shape, s, spec.edge, isLight(plate ?: 0xFF000000.toInt()), atop = false)
        } else if (plate == null) {
            linePaint.color = line
            linePaint.strokeWidth = s * 0.036f
            rc.drawPath(shape, linePaint)
        }
        rc.drawBitmap(mask, 0f, 0f, keepPaint)
        canvas.drawBitmap(rim, 0f, 0f, null)
        rim.recycle()
        strokeInside(canvas, shape, spec.stroke)

        val out = if (spec.shadow == IconShadow.NONE) body else {
            val big = (SIZE * OVERSCAN).toInt()
            val framed = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888)
            val fc = Canvas(framed)
            val strong = spec.shadow == IconShadow.STRONG
            val offset = IntArray(2)
            val blur = Paint().apply { maskFilter = BlurMaskFilter(SIZE * if (strong) 0.07f else 0.05f, BlurMaskFilter.Blur.NORMAL) }
            val alpha = mask.extractAlpha(blur, offset)
            val margin = (big - SIZE) / 2f
            val drop = SIZE * if (strong) 0.05f else 0.035f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (strong) 0x8C000000.toInt() else 0x59000000 }
            fc.drawBitmap(alpha, margin + offset[0], margin + offset[1] + drop, paint)
            alpha.recycle()
            // No shadow under the tile itself, so a see-through tile stays clear rather than going murky
            fc.drawBitmap(mask, margin, margin, maskPaint)
            fc.drawBitmap(body, margin, margin, null)
            body.recycle()
            framed
        }
        mask.recycle()
        return out
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val atopPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val keepPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }

    /** The icon on a bigger picture with a blurred shadow under it, falling slightly down. */
    private fun withShadow(icon: Bitmap, shadow: IconShadow, cut: Path? = null): Bitmap {
        val big = (SIZE * OVERSCAN).toInt()
        val out = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val strong = shadow == IconShadow.STRONG
        val blur = SIZE * if (strong) 0.07f else 0.05f
        val offset = IntArray(2)
        val alpha = icon.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }, offset)
        val margin = (big - SIZE) / 2f
        val drop = SIZE * if (strong) 0.05f else 0.035f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (strong) 0x8C000000.toInt() else 0x59000000 }
        canvas.drawBitmap(alpha, margin + offset[0], margin + offset[1] + drop, paint)
        alpha.recycle()
        if (cut != null) {
            canvas.save()
            canvas.translate(margin, margin)
            canvas.drawPath(cut, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
            canvas.restore()
        }
        canvas.drawBitmap(icon, margin, margin, null)
        icon.recycle()
        return out
    }

    /**
     * Whether ink on [c] should be dark. A see-through color counts for only as much as it covers, over a
     * mid-dark wallpaper (most are), so a faint white frost still gets white ink.
     */
    private fun isLight(c: Int): Boolean {
        val a = ((c ushr 24) and 0xFF) / 255.0
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val luma = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        return luma * a + 0.3 * (1 - a) > 0.6
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Keeps only what lands inside the shape already drawn underneath. */
    private val cutPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }

    private fun fillShape(canvas: Canvas, shape: Path, color: Int) {
        fill.color = color
        canvas.drawPath(shape, fill)
    }

    /** An adaptive icon layer is drawn half again as big as the icon, so its middle part fills the shape. */
    private fun drawLayer(canvas: Canvas, d: Drawable, s: Float, adaptive: Boolean) {
        val extra = if (adaptive) s * 0.25f else 0f
        d.setBounds((-extra).toInt(), (-extra).toInt(), (s + extra).toInt(), (s + extra).toInt())
        d.draw(canvas)
    }

    private fun drawInset(canvas: Canvas, d: Drawable, s: Float, scale: Float) {
        val inset = s * (1f - scale) / 2f
        d.setBounds(inset.toInt(), inset.toInt(), (s - inset).toInt(), (s - inset).toInt())
        d.draw(canvas)
    }

    /** Grey, then pushed toward white (or dark, on a light background), for the minimal style. */
    private fun minimalMatrix(lightPlate: Boolean): ColorMatrix {
        val m = ColorMatrix().apply { setSaturation(0f) }
        val shift = if (lightPlate) -60f else 60f
        m.postConcat(ColorMatrix(floatArrayOf(1.1f, 0f, 0f, 0f, shift, 0f, 1.1f, 0f, 0f, shift, 0f, 0f, 1.1f, 0f, shift, 0f, 0f, 0f, 1f, 0f)))
        return m
    }

    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    /** The classic icon pack treatment: a back plate, the app's icon shrunk, cut by a mask, with a frame on top. */
    private fun packFrame(canvas: Canvas, theme: IconPacks.Theme, own: Drawable, app: AppEntry, s: Float) {
        if (theme.back.isNotEmpty()) {
            val pick = theme.back[Math.floorMod(app.key.hashCode(), theme.back.size)]
            IconPacks.drawable(theme, pick)?.let { it.setBounds(0, 0, SIZE, SIZE); it.draw(canvas) }
        }
        val layer = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val lc = Canvas(layer)
        drawInset(lc, own, s, theme.scale.coerceIn(0.3f, 1f))
        IconPacks.drawable(theme, theme.mask)?.let { mask ->
            val mb = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            mask.setBounds(0, 0, SIZE, SIZE)
            mask.draw(Canvas(mb))
            lc.drawBitmap(mb, 0f, 0f, maskPaint)
            mb.recycle()
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
        layer.recycle()
        IconPacks.drawable(theme, theme.upon)?.let { it.setBounds(0, 0, SIZE, SIZE); it.draw(canvas) }
    }

    // ---- Shapes ----

    /** The outline of an icon shape, [s] pixels square. Shared with the settings preview. */
    fun path(shape: IconShape, s: Float): Path {
        val p = Path()
        val r = RectF(0f, 0f, s, s)
        when (shape) {
            IconShape.CIRCLE -> p.addCircle(s / 2f, s / 2f, s / 2f, Path.Direction.CW)
            IconShape.ROUNDED -> p.addRoundRect(r, s * 0.24f, s * 0.24f, Path.Direction.CW)
            IconShape.SQUARE -> p.addRoundRect(r, s * 0.06f, s * 0.06f, Path.Direction.CW)
            IconShape.TEARDROP -> {
                val big = s * 0.5f
                val small = s * 0.12f
                p.addRoundRect(r, floatArrayOf(big, big, big, big, small, small, big, big), Path.Direction.CW)
            }
            IconShape.HEXAGON -> {
                // A soft hexagon, points at the top and bottom
                for (i in 0 until 6) {
                    val a = PI / 3 * i - PI / 2
                    val x = (s / 2f + s / 2f * cos(a)).toFloat()
                    val y = (s / 2f + s / 2f * sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
            IconShape.SQUIRCLE, IconShape.SYSTEM -> {
                // A superellipse: between a circle and a rounded square
                val n = 4.0
                val steps = 64
                for (i in 0..steps) {
                    val t = 2 * PI * i / steps
                    val c = cos(t)
                    val si = sin(t)
                    val x = (s / 2f + s / 2f * (abs(c).pow(2.0 / n) * sign(c))).toFloat()
                    val y = (s / 2f + s / 2f * (abs(si).pow(2.0 / n) * sign(si))).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
        }
        return p
    }
}
