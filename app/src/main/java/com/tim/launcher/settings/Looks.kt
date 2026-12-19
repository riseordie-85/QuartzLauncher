package com.tim.launcher.settings

import android.content.Context
import com.tim.launcher.IconRender
import com.tim.launcher.WidgetKind
import com.tim.launcher.wallpaper.FoldMode
import com.tim.launcher.wallpaper.GradientStyle
import com.tim.launcher.wallpaper.PatternAnchor
import com.tim.launcher.wallpaper.PatternStyle
import com.tim.launcher.wallpaper.WallPresets
import com.tim.launcher.wallpaper.WallSlot
import com.tim.launcher.wallpaper.WallStore

/**
 * A set of look settings (a theme's). Anything it doesn't name is at its default, so using one gives exactly what its
 * picture shows.
 */
class Look(internal val values: Map<Setting<*>, Any>) : IconRender.Values {
    /** This look with [other]'s values on top. */
    operator fun plus(other: Look) = Look(values + other.values)

    @Suppress("UNCHECKED_CAST")
    override fun <T> get(setting: Setting<T>): T = (values[setting] as T?) ?: setting.default

    override fun <T> place(own: Setting<T>?, home: Setting<T>): T = if (own != null && values.containsKey(own)) get(own) else get(home)
}

// ---- Home screen themes ----

/**
 * A whole home screen to start from: its look (dock, icons, widget colors, fonts…), a wallpaper and a widget.
 * Most are theme files kept in the app (assets/themes, saved with Save your look as a theme); Crystal is built from presets.
 */
data class HomeTheme(
    val name: String,
    val about: String,
    val widget: WidgetKind,
    /** Every look setting it sets (anything else at its default). */
    val look: Look,
    val wallConfig: com.tim.launcher.wallpaper.WallConfig,
    /** Its file in assets/themes, without ".json" (null: built here). */
    val file: String? = null,
    /** Its wallpaper photo and fonts, in assets/themes/files. */
    val wallImage: String? = null,
    val fontFiles: List<String> = emptyList(),
) {
    val cards: Int get() = look.get(S.widgetColor)
    val accent: Int get() = look.get(S.widgetAccent)

    /** Its widgets follow the card's colors (a version 1 theme that names a color doesn't). */
    val cardsAuto: Boolean get() = (look.values[S.widgetColorAuto] as? Boolean) ?: (S.widgetColor !in look.values)
    val accentAuto: Boolean get() = (look.values[S.widgetAccentAuto] as? Boolean) ?: (S.widgetAccent !in look.values)
}

object HomeThemes {
    private val crystal: HomeTheme
        get() = HomeTheme(
            "Crystal", "Amethyst, with icons cut to squircles", WidgetKind.FLIP,
            Look(
                mapOf<Setting<*>, Any>(
                    S.widgetColorAuto to false,
                    S.widgetColor to 0xFFA4509E.toInt(),
                    S.widgetAccentAuto to false,
                    S.widgetAccent to 0xFFE9B8F2.toInt(),
                    S.cardIconLook to IconLook.SHAPE,
                ),
            ),
            (WallPresets.all.firstOrNull { it.name == "Amethyst" } ?: WallPresets.all.first()).config,
        )

    @Volatile
    private var loaded: List<HomeTheme>? = null

    /** Every theme, in the order they're shown: Crystal, then the files in assets/themes/index.json. */
    fun all(context: Context): List<HomeTheme> = loaded ?: synchronized(this) {
        loaded ?: runCatching { files(context) }
            .onFailure { com.tim.launcher.Diag.log("Themes: ${it.message}") }
            // (Not kept when the list couldn't be read, so it's tried again)
            .fold({ (listOf(crystal) + it).also { list -> loaded = list } }, { listOf(crystal) })
    }

    private fun files(context: Context): List<HomeTheme> {
        val index = org.json.JSONArray(context.assets.open("themes/index.json").bufferedReader().readText())
        return (0 until index.length()).mapNotNull { i ->
            val entry = index.optJSONObject(i)
            val file = entry?.optString("file").orEmpty()
            if (entry == null || file.isEmpty()) return@mapNotNull null
            runCatching {
                val json = org.json.JSONObject(context.assets.open("themes/$file.json").bufferedReader().readText())
                val main = json.optJSONObject("wallpaper")?.optJSONObject("main")
                val wall = main?.let { com.tim.launcher.wallpaper.WallConfig.fromJson(it.toString()) } ?: WallPresets.all.first().config
                HomeTheme(
                    name = entry.optString("name", json.optString("name")),
                    about = entry.optString("about"),
                    widget = runCatching { WidgetKind.valueOf(entry.optString("widget", "FLIP")) }.getOrDefault(WidgetKind.FLIP),
                    look = ThemeFile.lookOf(json.optJSONObject("settings") ?: org.json.JSONObject()),
                    wallConfig = wall,
                    file = file,
                    wallImage = wall.image,
                    fontFiles = json.optJSONArray("assetFonts")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
                )
            }.onFailure { com.tim.launcher.Diag.log("Theme $file: ${it.message}") }.getOrNull()
        }
    }

    /** A theme file's photo and fonts written ahead (off the main thread), for [apply]; null for Crystal. */
    fun stage(context: Context, theme: HomeTheme): ThemeFile.Staged? = theme.file?.let { ThemeFile.stageAsset(context, it) }

    /**
     * Puts [theme] in place: its look and wallpaper straight away, the widget for when setup ends. [staged]: from
     * [stage], when that was done ahead. [widget]: the theme's widget is set for setup's end (not from Settings).
     */
    fun apply(context: Context, store: SettingsStore, theme: HomeTheme, staged: ThemeFile.Staged? = null, widget: Boolean = true) {
        if (theme.file != null) {
            ThemeFile.finish(context, staged ?: ThemeFile.stageAsset(context, theme.file))
        } else {
            // Nothing left over from a theme used before this one: what Crystal doesn't set goes back to its default
            ThemeFile.clearRest(store, theme.look, emptyList())
            theme.look.values.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                store.set(k as Setting<Any>, value = v)
            }
            val current = WallStore.load(context, WallSlot.MAIN)
            WallStore.save(context, WallSlot.MAIN, applyPreset(current, theme.wallConfig))
            // A fold with its own cover wallpaper gets the theme's there too
            if (WallStore.mode(context) == FoldMode.SEPARATE) {
                WallStore.save(context, WallSlot.COVER, applyPreset(WallStore.load(context, WallSlot.COVER), theme.wallConfig))
            }
        }
        if (widget) store.set(S.widgets, value = theme.widget.name)
    }
}
