package com.tim.launcher.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.compose.runtime.mutableStateMapOf
import com.tim.launcher.Prefs
import com.tim.launcher.wallpaper.PatternStyle
import com.tim.launcher.wallpaper.PatternAnchor
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Where a setting's value lives. Values resolve upward: a screen inherits from its device type, which inherits
 * from "All devices". A screen only holds its own value when it's been unlinked ("Only this screen").
 */
enum class Scope(val label: String, val parent: Scope?) {
    GLOBAL("All devices", null),
    PHONE("Phone", GLOBAL),
    FOLDABLE("Folding phone", GLOBAL),
    COVER("Cover screen", FOLDABLE),
    INNER("Unfolded screen", FOLDABLE),
    TABLET("Tablet", GLOBAL),
}

enum class DeviceType(val label: String) {
    PHONE("Phone"),
    FOLDABLE("Folding phone"),
    TABLET("Tablet");

    /** The screens this kind of device has, in the order they're shown. */
    val screens: List<Scope>
        get() = when (this) {
            PHONE -> listOf(Scope.PHONE)
            FOLDABLE -> listOf(Scope.COVER, Scope.INNER)
            TABLET -> listOf(Scope.TABLET)
        }

    /** The small "main" screen whose grid the others are based on. */
    val primary: Scope get() = screens.first()
}

fun detectDeviceType(context: Context): DeviceType {
    val foldable = Prefs.get(context).getBoolean(Prefs.FOLDABLE, false) ||
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    if (foldable) return DeviceType.FOLDABLE
    val sw = context.resources.configuration.smallestScreenWidthDp
    return if (sw >= 600) DeviceType.TABLET else DeviceType.PHONE
}

// ---- Value types ----

sealed interface Codec<T> {
    fun encode(value: T): String
    fun decode(text: String): T?
}

object IntCodec : Codec<Int> {
    override fun encode(value: Int) = value.toString()
    override fun decode(text: String) = text.toIntOrNull()
}

object FloatCodec : Codec<Float> {
    override fun encode(value: Float) = value.toString()
    override fun decode(text: String) = text.toFloatOrNull()
}

object BoolCodec : Codec<Boolean> {
    override fun encode(value: Boolean) = value.toString()
    override fun decode(text: String) = text.toBooleanStrictOrNull()
}

object StringCodec : Codec<String> {
    override fun encode(value: String) = value
    override fun decode(text: String) = text
}

class EnumCodec<E : Enum<E>>(private val values: Array<E>) : Codec<E> {
    override fun encode(value: E) = value.name
    override fun decode(text: String) = values.firstOrNull { it.name == text }
}

/** One setting. [perScreen] settings can differ between screens; the rest are shared everywhere. */
class Setting<T>(val id: String, val default: T, val codec: Codec<T>, val perScreen: Boolean = false)

// ---- Choices ----

enum class DockPosition(val label: String) { BOTTOM("Bottom"), RIGHT("Right"), TOP("Top"), LEFT("Left"), NONE("No dock") }
enum class DockLength(val label: String) { FULL("Full width or height"), FIT("Fit to icons") }
enum class DockAlign(val label: String) { START("Start"), CENTER("Center"), END("End") }
/** A line drawn around an icon, the dock or a widget panel. Pen thickens and thins like a fountain pen's nib. */
enum class StrokeStyle(val label: String) { NONE("None"), SOLID("Solid"), DASHED("Dashed"), DOTTED("Dotted"), PEN("Pen") }
/** Which way an icon plate's gradient runs (drawing only). Radial glows out from the middle. */
enum class GradientDirection(val label: String) { HORIZONTAL("Across →"), VERTICAL("Down ↓"), DIAGONAL("Diagonal ↘"), RADIAL("Radial ◎") }
enum class DockEdge(val label: String) { NONE("None"), HAIRLINE("Hairline"), SOFT("Soft light"), BRIGHT("Bright light") }
enum class CoverSide(val label: String) { LEFT("Left half"), RIGHT("Right half") }
enum class PageMode(val label: String) { STRIP("Side by side"), PAIRED("Paired (old)") }
enum class DrawerOpen(val label: String) { SWIPE("Swipe"), BUTTON("Button"), BOTH("Swipe and button") }
enum class ButtonEnd(val label: String) { START("Start of the dock"), END("End of the dock") }
enum class ButtonIcon(val label: String) { QUARTZ("Quartz Q"), GRID("Grid"), DOTS("Dots"), CIRCLE("Circle") }
enum class DrawerView(val label: String) { ICONS("Icons"), LIST("List") }
enum class DrawerScroll(val label: String) { VERTICAL("Vertical (infinite)"), HORIZONTAL("Horizontal (paged)") }
enum class DrawerSort(val label: String) { ALPHA("A to Z"), INSTALLED("Newest first"), CUSTOM("Custom order") }
enum class TabMode(val label: String) { NONE("No tabs"), CUSTOM("My tabs"), AUTO("Automatic") }
enum class IconShape(val label: String) {
    SYSTEM("App's own shape"), CIRCLE("Circle"), SQUIRCLE("Squircle"), ROUNDED("Rounded square"), SQUARE("Square"),
    TEARDROP("Teardrop"), HEXAGON("Hexagon"),
}
enum class IconStyle(val label: String) { DEFAULT("Default"), MINIMAL("Minimal") }
enum class IconBackground(val label: String) {
    NONE("None"),

    /** Frosted glass: the wallpaper blurred behind the icon, like the dock, under a see-through tint. */
    FROSTED("Frosted glass"),
    LIGHT("Light"),
    DARK("Dark"),
    COLOR("Color"),
    GRADIENT("Gradient"),
}
enum class IconShadow(val label: String) { NONE("None"), SOFT("Soft"), STRONG("Strong") }
enum class BadgeStyle(val label: String) { DOT("Dot"), COUNTER("Counter") }
enum class FolderIcon(val label: String) { PLAIN("Folder"), BADGE("Folder with badge"), GRID2("2 × 2 preview"), GRID3("3 × 3 preview") }
enum class FolderOpen(val label: String) { FULL("Full screen"), CENTER("Floating box"), POPUP("Pop up by the icon"), ROW("Expanding row") }
enum class FolderView(val label: String) { GRID("Grid"), LIST("List") }
enum class RowDirection(val label: String) { HORIZONTAL("Sideways"), VERTICAL("Up and down") }
enum class WeatherSource(val label: String) { CITY("A city you choose"), DEVICE("This phone's location") }
enum class TempUnit(val label: String) { F("°F"), C("°C") }

// ---- Version 2: the card look ----

/** The tint over the blurred wallpaper around the card. */
enum class CardTint(val label: String) { DARK("Dark"), LIGHT("Light") }

/** Lore's four steps, for blur and tint. */
enum class Level(val label: String, val amount: Float) { OFF("Off", 0f), SOME("Some", 0.35f), MORE("More", 0.65f), MOST("Most", 1f) }

/** How the card's colors blend. */
enum class CardGradient(val label: String) { LINEAR("Linear"), RADIAL("Radial"), CORNERS("Corners") }

/** The bar across the top of the home card: search, the weather, the date or your own words, each with or without search. */
enum class TopBar(val label: String, val search: Boolean, val weather: Boolean, val date: Boolean = false, val words: Boolean = false) {
    OFF("Off", false, false),
    SEARCH("Search", true, false),
    WEATHER("Weather", false, true),
    WEATHER_SEARCH("Weather and search", true, true),
    DATE("Date", false, false, date = true),
    DATE_SEARCH("Date and search", true, false, date = true),
    WORDS("Your own words", false, false, words = true),
    WORDS_SEARCH("Your own words and search", true, false, words = true),
}

/** Light or dark card: the wallpaper's colors as they are, or deep versions of them. Or as the phone is set. */
enum class CardMode(val label: String) { LIGHT("Light"), DARK("Dark"), SYSTEM("As the phone") }

/** The card's shadow: a glow in its own first color (as Lore's), or a plain dark shadow. */
enum class CardShadowStyle(val label: String) { GLOW("Glow"), SHADOW("Shadow") }

/**
 * How app icons look on the card. Shape: each app's icon cut to one shape. Standard: as the app drew it. Minimal: one
 * color on a solid plate (the secondary color, or your own). Icon pack: a pack's icons. Any of them can have a border.
 */
enum class IconLook(val label: String) { SHAPE("Shape"), STANDARD("Standard"), MINIMAL("Minimal"), PACK("Icon pack") }

/** How thick an icon's (and a folder's) border is, in dp at normal icon size. */
enum class BorderWidth(val label: String, val dp: Float) { THIN("Thin", 1.5f), MEDIUM("Medium", 2.5f), THICK("Thick", 4f) }

/** A folder's tile: like your icons, or a color of its own. (A folder can also have its own color.) */
enum class FolderColorMode(val label: String) { MATCH("Match the icons"), COLOR("A color") }

/** The four Meteocons styles: full color with depth, flat color, colored outlines, or one color (the widget's text). */
enum class WeatherIconStyle(val label: String, val folder: String) {
    FILL("Fill", "fill"), FLAT("Flat", "flat"), LINE("Line", "line"), MONOCHROME("Mono", "monochrome"),
}

enum class GestureAction(val label: String) {
    NONE("Nothing"),
    APP_DRAWER("Open apps"),
    NOTIFICATIONS("Open notifications"),
    SEARCH("Search apps"),
    SETTINGS("Open Quartz settings"),
    LOCK("Lock screen"),
    SWAP_DOCK("Swap dock side"),
    OVERVIEW("Page overview"),
}

enum class GestureSlot(val label: String) {
    SWIPE_UP("Swipe up"),
    SWIPE_DOWN("Swipe down"),
    SWIPE_PAST_LEFT("Swipe past the first page"),
    SWIPE_PAST_RIGHT("Swipe past the last page"),
    DOUBLE_TAP("Double-tap"),
    TWO_FINGER_DOWN("Two-finger swipe down"),
    PINCH("Pinch"),
}

/** Every setting Quartz knows about. Changing an id here orphans saved values, so ids stay stable. */
object S {
    // Home screen
    val gridCols = Setting("home.cols", 4, IntCodec, perScreen = true)
    val gridRows = Setting("home.rows", 6, IntCodec, perScreen = true)
    val pages = Setting("home.pages", 3, IntCodec)
    val carryOver = Setting("home.carryOver", true, BoolCodec)
    /** Pages on the unfolded screen's own layout (when the cover doesn't carry over). 0: as many as the cover has. */
    val innerPages = Setting("home.innerPages", 0, IntCodec)
    val coverSide = Setting("home.coverSide", CoverSide.RIGHT, EnumCodec(CoverSide.entries.toTypedArray()))
    val pageMode = Setting("home.pageMode", PageMode.STRIP, EnumCodec(PageMode.entries.toTypedArray()))
    val labelsHome = Setting("home.labels", true, BoolCodec, perScreen = true)
    val iconSize = Setting("home.iconSize", 1.0f, FloatCodec, perScreen = true)
    val rotateHome = Setting("home.rotate", false, BoolCodec)

    // Folders
    val folderIcon = Setting("folder.icon", FolderIcon.GRID2, EnumCodec(FolderIcon.entries.toTypedArray()))
    val folderOpen = Setting("folder.open", FolderOpen.POPUP, EnumCodec(FolderOpen.entries.toTypedArray()))
    val folderView = Setting("folder.view", FolderView.GRID, EnumCodec(FolderView.entries.toTypedArray()))
    /** Columns in an open folder; it sets how wide the window is. */
    val folderCols = Setting("folder.cols", 3, IntCodec)
    val folderRow = Setting("folder.row", RowDirection.HORIZONTAL, EnumCodec(RowDirection.entries.toTypedArray()))

    // Dock
    val dockPosition = Setting("dock.position", DockPosition.BOTTOM, EnumCodec(DockPosition.entries.toTypedArray()), perScreen = true)
    /** Where a side dock sits along its edge. */
    val dockAlign = Setting("dock.align", DockAlign.END, EnumCodec(DockAlign.entries.toTypedArray()), perScreen = true)
    /** 0 means unlimited (the dock scrolls). */
    val dockIcons = Setting("dock.icons", 5, IntCodec, perScreen = true)
    /** Flipped by the swap gesture: left ↔ right, on every screen. */
    val dockSwapped = Setting("dock.swapped", false, BoolCodec)
    val labelsDock = Setting("dock.labels", false, BoolCodec)

    // The card look (version 2). Colors marked "auto" come from the wallpaper; the color beside each is used when not.
    val cardTint = Setting("card.tint", CardTint.DARK, EnumCodec(CardTint.entries.toTypedArray()))
    val cardTintLevel = Setting("card.tintLevel", Level.SOME, EnumCodec(Level.entries.toTypedArray()))
    val cardBlur = Setting("card.blur", Level.MORE, EnumCodec(Level.entries.toTypedArray()))
    val cardShadow = Setting("card.shadow", true, BoolCodec)
    val cardGradient = Setting("card.gradient", CardGradient.LINEAR, EnumCodec(CardGradient.entries.toTypedArray()))
    val cardColorsAuto = Setting("card.colorsAuto", true, BoolCodec)
    /** Linear: 1 → 2. Radial: 1 in the middle, 2 at the edge. Corners: 1 top left, 2 top right, 3 bottom left, 4 bottom right. */
    val cardColor1 = Setting("card.color1", 0xFFD65DB1.toInt(), IntCodec)
    val cardColor2 = Setting("card.color2", 0xFF2C73D2.toInt(), IntCodec)
    val cardColor3 = Setting("card.color3", 0xFF845EC2.toInt(), IntCodec)
    val cardColor4 = Setting("card.color4", 0xFF0081CF.toInt(), IntCodec)
    val cardDockAuto = Setting("card.dockAuto", true, BoolCodec)
    val cardDockColor = Setting("card.dockColor", 0xFFFF6FD8.toInt(), IntCodec)
    val cardDockBorder = Setting("card.dockBorder", true, BoolCodec)
    val cardDockBorderColor = Setting("card.dockBorderColor", 0xFF000000.toInt(), IntCodec)
    /** The secondary color: minimal icons' background and the drawer's selected tab. */
    val cardSecondaryAuto = Setting("card.secondaryAuto", true, BoolCodec)
    val cardSecondary = Setting("card.secondary", 0xFF845EC2.toInt(), IntCodec)
    /** Always shown; this is what it shows. (Off is kept only to read older settings, and shows search.) */
    val topBar = Setting("card.topBar", TopBar.SEARCH, EnumCodec(TopBar.entries.toTypedArray()))
    /** The drawer card open beside the home card: the unfolded screen (on unless turned off) and tablets (off unless on). */
    val cardSplitUnfolded = Setting("card.splitUnfolded", true, BoolCodec)
    val cardSplitTablet = Setting("card.splitTablet", false, BoolCodec)
    val cardMode = Setting("card.mode", CardMode.LIGHT, EnumCodec(CardMode.entries.toTypedArray()))
    val cardShadowStyle = Setting("card.shadowStyle", CardShadowStyle.GLOW, EnumCodec(CardShadowStyle.entries.toTypedArray()))
    /** Lore's background overlay: the wallpaper, blurred, showing through the card's colors. */
    val cardOverlay = Setting("card.overlay", true, BoolCodec)
    val cardOverlayBlur = Setting("card.overlayBlur", Level.MOST, EnumCodec(Level.entries.toTypedArray()))
    /** As in Lore: Off is the wallpaper at full strength over the colors, Most only a little of it. */
    val cardOverlayOpacity = Setting("card.overlayOpacity", Level.MOST, EnumCodec(Level.entries.toTypedArray()))
    /** What the top bar says when it shows your own words (a quote, say). Empty shows the date. */
    val topBarWords = Setting("card.topBarWords", "", StringCodec)
    // Icons on the card (one look for the home screen, dock and drawer)
    val cardIconLook = Setting("card.iconLook", IconLook.STANDARD, EnumCodec(IconLook.entries.toTypedArray()))
    /** The shape for the Shape and Minimal looks. */
    val cardIconShape = Setting("card.iconShape", IconShape.SQUIRCLE, EnumCodec(IconShape.entries.toTypedArray()))
    /** Minimal icons' plate: the secondary color, unless you pick your own. */
    val cardMinimalAuto = Setting("card.minimalAuto", true, BoolCodec)
    val cardMinimalColor = Setting("card.minimalColor", 0xFF845EC2.toInt(), IntCodec)
    val cardIconBorder = Setting("card.iconBorder", false, BoolCodec)
    val cardIconBorderColor = Setting("card.iconBorderColor", 0xFF000000.toInt(), IntCodec)
    val cardIconBorderWidth = Setting("card.iconBorderWidth", BorderWidth.MEDIUM, EnumCodec(BorderWidth.entries.toTypedArray()))
    /** Folders match the icons, or all wear one color (each folder can still have its own). */
    val cardFolderMode = Setting("card.folderMode", FolderColorMode.MATCH, EnumCodec(FolderColorMode.entries.toTypedArray()))
    val cardFolderColor = Setting("card.folderColor", 0xFF845EC2.toInt(), IntCodec)

    // App drawer
    val drawerOpen = Setting("drawer.open", DrawerOpen.SWIPE, EnumCodec(DrawerOpen.entries.toTypedArray()))
    val drawerButtonEnd = Setting("drawer.buttonEnd", ButtonEnd.START, EnumCodec(ButtonEnd.entries.toTypedArray()))
    val drawerButtonIcon = Setting("drawer.buttonIcon", ButtonIcon.QUARTZ, EnumCodec(ButtonIcon.entries.toTypedArray()))
    val drawerView = Setting("drawer.view", DrawerView.ICONS, EnumCodec(DrawerView.entries.toTypedArray()))
    val drawerScroll = Setting("drawer.scroll", DrawerScroll.VERTICAL, EnumCodec(DrawerScroll.entries.toTypedArray()))
    val drawerCols = Setting("drawer.cols", 4, IntCodec, perScreen = true)
    val drawerSort = Setting("drawer.sort", DrawerSort.ALPHA, EnumCodec(DrawerSort.entries.toTypedArray()))
    val drawerTabs = Setting("drawer.tabs", false, BoolCodec)
    val drawerTabMode = Setting("drawer.tabMode", TabMode.NONE, EnumCodec(TabMode.entries.toTypedArray()))
    /** Columns fit the space on their own; off uses [drawerCols]. */
    val drawerColsAuto = Setting("drawer.colsAuto", true, BoolCodec)
    /** Letter (A to Z) or month (newest first) headings between apps. */
    val drawerDividers = Setting("drawer.dividers", false, BoolCodec)
    /** A strip of letters down the side of a scrolling drawer: slide along it to jump through your apps. */
    val drawerLetters = Setting("drawer.letters", true, BoolCodec)
    /** The drawer opens on the tab and spot you left it at, instead of the top of All apps. */
    val drawerRemember = Setting("drawer.remember", false, BoolCodec)
    val searchSettings = Setting("search.settings", true, BoolCodec)
    val searchContacts = Setting("search.contacts", false, BoolCodec)
    val labelsDrawer = Setting("drawer.labels", true, BoolCodec)

    // Appearance
    /** The icon pack (a package name) for the Icon pack look; "" is none. */
    val iconPackHome = Setting("look.iconPackHome", "", StringCodec)
    /** How big dock and drawer icons are (the home screen's size is per screen: [iconSize]). */
    val dockIconSize = Setting("dock.iconSize", 1.0f, FloatCodec)
    val drawerIconSize = Setting("drawer.iconSize", 1.0f, FloatCodec)
    /** Notification badges; needs notification access, which you turn on yourself. */
    val badgesOn = Setting("look.badgesOn", false, BoolCodec)
    val badgeStyle = Setting("look.badgeStyle", BadgeStyle.DOT, EnumCodec(BadgeStyle.entries.toTypedArray()))
    val badgeThreshold1 = Setting("look.badgeThreshold1", 10, IntCodec)
    val badgeThreshold2 = Setting("look.badgeThreshold2", 50, IntCodec)
    /** The widget picked in setup (a WidgetKind name, or "" for none). It's added to your home page when setup ends. */
    val widgets = Setting("look.widgets", "", StringCodec)
    val clock24h = Setting("look.clock24h", false, BoolCodec)

    // Widgets
    /** The flip clock's cards: from the card's colors (which follow the wallpaper), unless you pick one. */
    val widgetColorAuto = Setting("widget.colorAuto", true, BoolCodec)
    val widgetColor = Setting("widget.color", 0xFFBF5AA6.toInt(), IntCodec)
    /** The widgets' accent: from the card's colors, unless you pick one. */
    val widgetAccentAuto = Setting("widget.accentAuto", true, BoolCodec)
    /** The clock's date and the buttons on the tips card: their own color, apart from the flip cards. */
    val widgetAccent = Setting("widget.accent", 0xFFBF5AA6.toInt(), IntCodec)
    val weatherIcons = Setting("widget.weatherIcons", WeatherIconStyle.FILL, EnumCodec(WeatherIconStyle.entries.toTypedArray()))

    // Fonts (see Fonts for what an id can be)
    /** Your font: the home screen, dock, drawer and top bar (and the widgets, unless they have their own). */
    val fontHome = Setting("font.home", "system", StringCodec)
    /** No longer used: the dock and drawer use [fontHome]. (Kept so older theme files still read.) */
    val fontDock = Setting("font.dock", "home", StringCodec)
    val fontDrawer = Setting("font.drawer", "home", StringCodec)
    /** The widgets' font, flip clock included. "home" follows [fontHome]. */
    val fontWidgets = Setting("font.widgets", "home", StringCodec)
    /** Flip cards turning over, and animated weather icons. Off: they change in place and the icons stay still. */
    val widgetMotion = Setting("widget.motion", true, BoolCodec)
    val weatherSource = Setting("weather.source", WeatherSource.CITY, EnumCodec(WeatherSource.entries.toTypedArray()))
    /** The city you chose: its name as shown, and where it is (kept as text, rounded to about 1 km). */
    val weatherCity = Setting("weather.city", "", StringCodec)
    val weatherLat = Setting("weather.lat", "", StringCodec)
    val weatherLon = Setting("weather.lon", "", StringCodec)
    /** The chosen city's country code (US gets weather warnings). */
    val weatherCountry = Setting("weather.country", "", StringCodec)
    /** US weather warnings from the National Weather Service. */
    val weatherAlerts = Setting("weather.alerts", true, BoolCodec)
    /** The rain radar on the weather page (from RainViewer). */
    val weatherRadar = Setting("weather.radar", true, BoolCodec)
    val weatherUnits = Setting("weather.units", TempUnit.F, EnumCodec(TempUnit.entries.toTypedArray()))

    // Setup
    val wizardDone = Setting("setup.wizardDone", false, BoolCodec)
    /** Where you were in setup (a step's name, and the path and customize choices), so it picks up from there. */
    val wizardStep = Setting("setup.step", "", StringCodec)
    val wizardPath = Setting("setup.path", "", StringCodec)
    val wizardCustomize = Setting("setup.customize", "", StringCodec)

    fun gesture(slot: GestureSlot) = gestures.getValue(slot)

    private val gestureDefaults = mapOf(
        GestureSlot.SWIPE_UP to GestureAction.APP_DRAWER,
        GestureSlot.SWIPE_DOWN to GestureAction.NOTIFICATIONS,
        GestureSlot.PINCH to GestureAction.OVERVIEW,
    )
    private val gestures: Map<GestureSlot, Setting<GestureAction>> = GestureSlot.entries.associateWith { slot ->
        Setting(
            "gesture.${slot.name.lowercase()}",
            gestureDefaults[slot] ?: GestureAction.NONE,
            EnumCodec(GestureAction.entries.toTypedArray()),
        )
    }

    /** Every per-screen setting, for counting what's synced vs split. */
    val perScreenSettings: List<Setting<*>> = listOf(
        gridCols, gridRows, labelsHome, iconSize, dockPosition, dockAlign, dockIcons, drawerCols,
    )
}

/**
 * The settings store. One instance per process (the home screen and settings share it), backed by
 * SharedPreferences and mirrored in Compose state so every screen updates the moment a value changes.
 */
class SettingsStore private constructor(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val values = mutableStateMapOf<String, String>()

    init {
        prefs.all.forEach { (k, v) -> if (v is String) values[k] = v }
    }

    private fun key(scope: Scope, setting: Setting<*>) = "${scope.name}/${setting.id}"

    /** The scope a value is stored at for [setting] when seen from [scope] (non-screen settings are always global). */
    private fun effective(setting: Setting<*>, scope: Scope) = if (setting.perScreen) scope else Scope.GLOBAL

    operator fun <T> get(setting: Setting<T>, scope: Scope = Scope.GLOBAL): T {
        var s: Scope? = effective(setting, scope)
        while (s != null) {
            values[key(s, setting)]?.let { text -> setting.codec.decode(text)?.let { return it } }
            s = s.parent
        }
        return setting.default
    }

    /** The nearest scope (from [scope] upward) that holds its own value, or null if it's all defaults. */
    fun owner(setting: Setting<*>, scope: Scope): Scope? {
        var s: Scope? = effective(setting, scope)
        while (s != null) {
            if (values.containsKey(key(s, setting))) return s
            s = s.parent
        }
        return null
    }

    /** True when [scope] follows its parent instead of having its own value. */
    fun isLinked(setting: Setting<*>, scope: Scope): Boolean =
        !setting.perScreen || scope.parent == null || !values.containsKey(key(scope, setting))

    /**
     * Changes a value as seen from [scope]. A linked screen edits the shared value it follows, so every linked
     * screen changes together; an unlinked screen edits only itself.
     */
    fun <T> set(setting: Setting<T>, scope: Scope = Scope.GLOBAL, value: T) {
        val target = if (!setting.perScreen) Scope.GLOBAL else owner(setting, scope) ?: Scope.GLOBAL
        put(key(target, setting), setting.codec.encode(value))
    }

    /** Writes a value at exactly [scope], unlinking it if needed. Used by setup when screens differ. */
    fun <T> setAt(setting: Setting<T>, scope: Scope, value: T) {
        put(key(effective(setting, scope), setting), setting.codec.encode(value))
    }

    /** "Only this screen": copies the current value down so this screen can change on its own. */
    fun unlink(setting: Setting<*>, scope: Scope) {
        if (!setting.perScreen || scope.parent == null) return
        @Suppress("UNCHECKED_CAST")
        val s = setting as Setting<Any?>
        put(key(scope, s), s.codec.encode(get(s, scope)))
    }

    /** "Synced": drops this screen's own value so it follows its parent again. */
    fun link(setting: Setting<*>, scope: Scope) {
        if (scope.parent == null) return
        val k = key(scope, setting)
        values.remove(k)
        prefs.edit().remove(k).apply()
    }

    /** Forgets [setting]'s saved value everywhere, so it's back to its default (or, for a dock or drawer icon value, the home screen's). */
    fun clear(setting: Setting<*>) {
        val keys = values.keys.filter { it.endsWith("/" + setting.id) && it.substringBefore('/') in Scope.entries.map { s -> s.name } }
        if (keys.isEmpty()) return
        val edit = prefs.edit()
        keys.forEach { values.remove(it); edit.remove(it) }
        edit.apply()
    }

    /** Clears any per-screen values for [setting] on these screens so they all follow one shared value. */
    fun linkAll(setting: Setting<*>, scopes: List<Scope>) {
        scopes.forEach { s ->
            link(setting, s)
            s.parent?.takeIf { it != Scope.GLOBAL }?.let { link(setting, it) }
        }
    }

    private fun put(k: String, v: String) {
        if (values[k] != v) {
            lastChanged = k.substringAfter('/')
            changes++
        }
        values[k] = v
        prefs.edit().putString(k, v).apply()
    }

    /** Counts changes (the last one's setting id in [lastChanged]): the home screen beside Settings shows what changed. */
    var changes by androidx.compose.runtime.mutableIntStateOf(0)
        private set
    var lastChanged: String? = null
        private set

    // ---- Profiles ----

    fun exportJson(): String {
        val json = JSONObject()
        json.put("format", "quartz-launcher-settings")
        json.put("version", 1)
        val data = JSONObject()
        values.forEach { (k, v) -> data.put(k, v) }
        json.put("settings", data)
        return json.toString(2)
    }

    /** Imports settings from another device. Values for this device's own screens are kept unless overwritten. */
    fun importJson(text: String): Int {
        val json = JSONObject(text)
        require(json.optString("format") == "quartz-launcher-settings") { "Not a Quartz settings file" }
        val data = json.getJSONObject("settings")
        var count = 0
        val edit = prefs.edit()
        data.keys().forEach { k ->
            // Setup's own progress belongs to this device
            if (listOf(S.wizardDone, S.wizardStep, S.wizardPath, S.wizardCustomize).any { k.endsWith("/" + it.id) }) return@forEach
            val v = data.getString(k)
            values[k] = v
            edit.putString(k, v)
            count++
        }
        edit.apply()
        return count
    }

    fun resetAll() {
        values.clear()
        prefs.edit().clear().apply()
    }

    companion object {
        private const val FILE = "quartz_settings"

        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) { instance ?: SettingsStore(context).also { instance = it } }
    }
}

/**
 * Dock icon counts as (folded or only screen, unfolded). 0 means unlimited. Unfolded never has fewer than folded:
 * the extra icons are added after your folded ones. Until it's set on its own, unfolded doubles a top or bottom
 * dock (twice the width) and matches a side dock.
 */
/** Where the dock really is on [scope]: its position, flipped if the dock has been swapped. */
fun SettingsStore.dockPositionOn(scope: Scope): DockPosition {
    val p = this[S.dockPosition, scope]
    if (!this[S.dockSwapped]) return p
    return when (p) {
        DockPosition.BOTTOM -> DockPosition.TOP
        DockPosition.TOP -> DockPosition.BOTTOM
        DockPosition.LEFT -> DockPosition.RIGHT
        DockPosition.RIGHT -> DockPosition.LEFT
        DockPosition.NONE -> DockPosition.NONE
    }
}

/** A tablet starts with a 7 × 6 grid (set for landscape) until you choose your own. */
fun SettingsStore.ensureGridDefaults(type: DeviceType) {
    if (type == DeviceType.TABLET && owner(S.gridCols, Scope.TABLET) == null) {
        setAt(S.gridCols, Scope.TABLET, 7)
        setAt(S.gridRows, Scope.TABLET, 6)
    }
}

/**
 * The accent used to be the flip cards' color: someone who picked a card color keeps it on the date too. And widget
 * colors picked before they could follow the card stay picked.
 */
fun SettingsStore.ensureWidgetAccent() {
    if (owner(S.widgetAccent, Scope.GLOBAL) == null && owner(S.widgetColor, Scope.GLOBAL) != null) {
        set(S.widgetAccent, value = this[S.widgetColor])
    }
    if (owner(S.widgetColorAuto, Scope.GLOBAL) == null && owner(S.widgetColor, Scope.GLOBAL) != null) set(S.widgetColorAuto, value = false)
    if (owner(S.widgetAccentAuto, Scope.GLOBAL) == null && owner(S.widgetAccent, Scope.GLOBAL) != null) set(S.widgetAccentAuto, value = false)
}

/**
 * Setup keeps coming back until it's finished: whenever the home screen shows, unless you backed out of it in the
 * last minute (so you can step away briefly, to answer a message or allow something).
 */
object SetupNag {
    private var lastOpened = 0L
    private var backedOutAt = -60_000L

    fun due(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        return now - lastOpened > 3_000 && now - backedOutAt > 60_000
    }

    fun opened() {
        lastOpened = android.os.SystemClock.elapsedRealtime()
    }

    fun backedOut() {
        backedOutAt = android.os.SystemClock.elapsedRealtime()
    }
}

fun SettingsStore.dockCounts(type: DeviceType): Pair<Int, Int> {
    val folded = this[S.dockIcons, type.primary]
    if (type != DeviceType.FOLDABLE) return folded to folded
    // The unfolded screen's own dock (the cover doesn't carry over) is sized on its own
    val own = !this[S.carryOver]
    if (folded == 0 && !own) return 0 to 0
    val inner = if (isLinked(S.dockIcons, Scope.INNER)) {
        val p = this[S.dockPosition, Scope.INNER]
        if (p == DockPosition.BOTTOM || p == DockPosition.TOP) folded * 2 else folded
    } else {
        this[S.dockIcons, Scope.INNER]
    }
    return folded to if (inner == 0) 0 else if (own) inner else maxOf(inner, folded)
}

/** A pattern size slider's label: 100% is the usual size, in the middle; it runs from about 35% to about 280%. */
fun patternSizeLabel(scale: Float): String =
    "${(Math.pow(2.0, ((scale.coerceIn(0f, 1f) - 0.5f) * 3f).toDouble()) * 100).roundToInt()}%"
