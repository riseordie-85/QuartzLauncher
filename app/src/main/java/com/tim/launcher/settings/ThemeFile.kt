package com.tim.launcher.settings

import android.content.Context
import android.util.Base64
import com.tim.launcher.wallpaper.FoldMode
import com.tim.launcher.wallpaper.WallKind
import com.tim.launcher.wallpaper.WallConfig
import com.tim.launcher.wallpaper.WallSlot
import com.tim.launcher.wallpaper.WallStore
import org.json.JSONObject

/**
 * A theme file: just the look (the card look: card colors, tint, blur and shadow, the dock, top bar, icons and
 * folders; the wallpaper with its photo; your font and the widget font (with any you added); widget colors and badge
 * style), with none of your layout, apps or other settings. For keeping a look, sharing one, or loading one someone
 * made. Plain JSON, so it can be read and written by hand too.
 *
 * Version 2 is the card look. A version 1 file (the old dock and icon styles) still loads: its wallpaper, fonts and
 * widget colors apply, and the card look goes back to its defaults (the old dock and icon values aren't used now).
 *
 * ```
 * { "format": "quartz-launcher-theme", "version": 2, "name": "Crystal",
 *   "settings": { "card.tint": "DARK", ... },          // setting id → value, as Settings stores it
 *   "wallpaper": { "main": {…}, "cover": {…}, "mode": "separate" },   // cover and mode only for a separate cover
 *   "images": { "img_1.jpg": "<base64 JPEG or PNG>" },  // the wallpaper's photo, if it has one
 *   "fonts": { "Outfit-Bold.ttf": "<base64>" } }         // fonts you added, if the theme uses any
 * ```
 * A theme kept in the app names its photo and fonts instead ("assetImages", "assetFonts": files in assets/themes/files).
 */
object ThemeFile {
    const val FORMAT = "quartz-launcher-theme"
    const val VERSION = 2

    /** (Version 1's dock and drawer icon values; nothing now.) */
    private val placeKeys: List<Setting<*>> = emptyList()

    /** Everything a theme carries, apart from the wallpaper. */
    private val keys: List<Setting<*>> = (
        listOf(S.widgetColorAuto, S.widgetColor, S.widgetAccentAuto, S.widgetAccent, S.weatherIcons, S.badgeStyle) + fontKeys +
            // The card look
            listOf(
                S.cardTint, S.cardTintLevel, S.cardBlur, S.cardShadow, S.cardGradient, S.cardColorsAuto,
                S.cardColor1, S.cardColor2, S.cardColor3, S.cardColor4, S.cardDockAuto, S.cardDockColor, S.cardDockBorder,
                S.cardDockBorderColor, S.cardSecondaryAuto, S.cardSecondary, S.topBar, S.cardMode, S.cardShadowStyle, S.cardOverlay, S.cardOverlayBlur, S.cardOverlayOpacity,
                S.cardIconLook, S.cardIconShape, S.cardMinimalAuto, S.cardMinimalColor, S.cardIconBorder, S.cardIconBorderColor,
                S.cardIconBorderWidth, S.cardFolderMode, S.cardFolderColor,
                // (Not your icon pack or your own top bar words: a theme keeps those as they are)
            )
        ).distinct()

    private val fontKeys: List<Setting<String>> get() = listOf(S.fontHome, S.fontWidgets)

    private val byId by lazy { (keys + placeKeys).associateBy { it.id } }

    /** What [finish] puts in place, by id (so a version 1 file's old values are skipped, not applied). */
    private val appliedIds by lazy { (keys + placeKeys).map { it.id }.toSet() }

    @Suppress("UNCHECKED_CAST")
    private fun encode(store: SettingsStore, s: Setting<*>): String = (s as Setting<Any?>).codec.encode(store[s])

    fun export(context: Context, name: String): String {
        val store = SettingsStore.get(context)
        val settings = JSONObject()
        keys.forEach { settings.put(it.id, encode(store, it)) }
        placeKeys.forEach { if (store.owner(it, Scope.GLOBAL) != null) settings.put(it.id, encode(store, it)) }

        val wallpaper = JSONObject()
        val images = JSONObject()
        fun addWall(slot: WallSlot, key: String) {
            // A gradient or color wallpaper still remembers the photo it had before (so switching back finds it):
            // a theme leaves that photo out, since it isn't shown
            val config = WallStore.load(context, slot).let { if (it.kind != WallKind.IMAGE) it.copy(image = null) else it }
            wallpaper.put(key, JSONObject(config.toJson()))
            config.image?.let { img ->
                val file = WallStore.imageFile(context, img)
                if (file.exists() && !images.has(img)) images.put(img, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
            }
        }
        // The unfolded (and only) screen's wallpaper; the cover screen's only while it has its own. A phone or tablet
        // shows "main"; a folding phone set to a shared wallpaper shows "main" on both screens.
        addWall(WallSlot.MAIN, "main")
        if (WallStore.mode(context) == FoldMode.SEPARATE) {
            addWall(WallSlot.COVER, "cover")
            wallpaper.put("mode", FoldMode.SEPARATE.id)
        }

        // Fonts you added travel with the theme (a font from this phone or Android is named, not carried)
        val fonts = JSONObject()
        fontKeys.map { store[it] }.distinct().forEach { id ->
            com.tim.launcher.Fonts.importedFiles(context, id).forEach { f ->
                if (!fonts.has(f.name)) fonts.put(f.name, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
            }
        }

        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("name", name.trim().ifEmpty { "My theme" })
            put("settings", settings)
            put("wallpaper", wallpaper)
            if (images.length() > 0) put("images", images)
            if (fonts.length() > 0) put("fonts", fonts)
        }.toString(2)
    }

    /** The theme's name, or an error if [text] isn't a theme file (a full backup says so). */
    fun nameOf(text: String): String {
        val json = JSONObject(text)
        val format = json.optString("format")
        require(format != "quartz-launcher-settings") { "That's a full backup. Import it under Import profile." }
        require(format == FORMAT) { "Not a Quartz theme" }
        return json.optString("name").ifBlank { "Theme" }
    }

    /**
     * Puts the theme in place. Anything it doesn't name goes back to its default (and dock or drawer icons it doesn't
     * give a look of their own follow the home screen's), so you get the theme as it was made. Returns its name.
     */
    fun import(context: Context, text: String): String {
        val name = nameOf(text)
        finish(context, stageText(context, text))
        return name
    }

    /** [import], with the slow part (reading the file, writing its photo and fonts) off the main thread. */
    suspend fun importStaged(context: Context, text: String): String {
        val (name, staged) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { nameOf(text) to stageText(context, text) }
        // Settings and the wallpaper are put in place on the main thread, whoever asks
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { finish(context, staged) }
        return name
    }

    private fun stageText(context: Context, text: String): Staged {
        val json = JSONObject(text)
        val images = json.optJSONObject("images")
        val fonts = json.optJSONObject("fonts")
        return stage(
            context, json,
            images?.keys()?.asSequence()?.toList() ?: emptyList(), { Base64.decode(images!!.getString(it), Base64.DEFAULT) },
            fonts?.keys()?.asSequence()?.toList() ?: emptyList(), { Base64.decode(fonts!!.getString(it), Base64.DEFAULT) },
        )
    }

    /** A theme with its photos and fonts written in place (the slow part, fine off the main thread), ready for [finish]. */
    class Staged internal constructor(internal val json: JSONObject, internal val renamed: Map<String, String>)

    /**
     * A theme kept in the app (assets/themes/[file].json): the same as a theme file, with its photo and fonts stored
     * beside it (assets/themes/files) so each is in the app once. Reads and writes files: best off the main thread.
     */
    fun stageAsset(context: Context, file: String): Staged {
        val json = JSONObject(context.assets.open("themes/$file.json").bufferedReader().readText())
        fun names(key: String) = json.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        val read: (String) -> ByteArray = { context.assets.open("themes/files/$it").use { s -> s.readBytes() } }
        return stage(context, json, names("assetImages"), read, names("assetFonts"), read)
    }

    /**
     * Every look setting a theme carries that [look] doesn't name, apart from [skip], back to its default: so a theme
     * built here (not from a file) leaves nothing of one used before it, the way a theme file doesn't.
     */
    fun clearRest(store: SettingsStore, look: Look, skip: Collection<Setting<*>>) {
        (keys + placeKeys).forEach { s -> if (s !in skip && s !in look.values) store.clear(s) }
    }

    /** A theme's look settings as a [Look], for drawing it before it's used. */
    fun lookOf(settings: JSONObject): Look {
        val values = HashMap<Setting<*>, Any>()
        settings.keys().forEach { id ->
            val s = byId[id] ?: return@forEach
            @Suppress("UNCHECKED_CAST")
            (s as Setting<Any?>).codec.decode(settings.optString(id))?.let { values[s] = it }
        }
        return Look(values)
    }

    private fun stage(
        context: Context,
        json: JSONObject,
        imageNames: List<String>,
        image: (String) -> ByteArray,
        fontNames: List<String>,
        font: (String) -> ByteArray,
    ): Staged {
        // Its fonts first, so the settings that name them find them
        fontNames.forEach { file -> runCatching { com.tim.launcher.Fonts.addFile(context, file, font(file)) } }
        // The photo(s) come in under new names, so they never replace one you have
        val renamed = HashMap<String, String>()
        imageNames.forEach { old ->
            runCatching {
                val bytes = image(old)
                // (Keeping its kind: a PNG stays a PNG)
                val ext = old.substringAfterLast('.', "jpg").lowercase().takeIf { it == "png" || it == "jpg" || it == "jpeg" || it == "webp" } ?: "jpg"
                val fresh = "img_${System.currentTimeMillis()}_${renamed.size}.$ext"
                WallStore.imageFile(context, fresh).writeBytes(bytes)
                renamed[old] = fresh
            }
        }
        return Staged(json, renamed)
    }

    /** Puts a [stage]d theme's settings and wallpaper in place. */
    fun finish(context: Context, staged: Staged) {
        val json = staged.json
        val renamed = staged.renamed
        val store = SettingsStore.get(context)
        val settings = json.optJSONObject("settings") ?: JSONObject()

        (keys + placeKeys).forEach { s ->
            val raw = settings.optString(s.id, "")
            @Suppress("UNCHECKED_CAST")
            val value = if (settings.has(s.id)) (s as Setting<Any?>).codec.decode(raw) else null
            if (value != null) {
                @Suppress("UNCHECKED_CAST")
                store.set(s as Setting<Any?>, value = value)
                // These are shared by every screen, so no screen keeps a value of its own
                store.linkAll(s, Scope.entries.filter { it != Scope.GLOBAL })
            } else {
                store.clear(s)
            }
        }
        // A version 1 theme picked its widget colors (it had no way to follow the card)
        if (settings.has(S.widgetColor.id) && !settings.has(S.widgetColorAuto.id)) store.set(S.widgetColorAuto, value = false)
        if (settings.has(S.widgetAccent.id) && !settings.has(S.widgetAccentAuto.id)) store.set(S.widgetAccentAuto, value = false)
        // (Keys from a newer Quartz that this one doesn't know are skipped)
        settings.keys().forEach { k -> if (k !in appliedIds) com.tim.launcher.Diag.log("Theme setting skipped: $k") }

        fun wall(key: String): WallConfig? {
            val obj = json.optJSONObject("wallpaper")?.optJSONObject(key) ?: return null
            val config = WallConfig.fromJson(obj.toString()) ?: return null
            // A photo that didn't come with the file can't be shown here: the rest of the wallpaper still applies
            val image = config.image?.let { renamed[it] }
            return config.copy(image = image)
        }
        wall("main")?.let { WallStore.save(context, WallSlot.MAIN, it) }
        val cover = wall("cover")
        if (cover != null) {
            WallStore.save(context, WallSlot.COVER, cover)
            WallStore.setMode(context, FoldMode.SEPARATE)
        } else if (WallStore.mode(context) == FoldMode.SEPARATE) {
            // One wallpaper in the theme: the cover screen shows it too
            WallStore.setMode(context, FoldMode.STRETCHED)
        }
    }
}
