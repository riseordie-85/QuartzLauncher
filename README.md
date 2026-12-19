# Quartz Launcher

Phase 9 (in progress): first run and setup polish, on phase 8 widgets and weather, phase 7 icons and badges, phase 6 app drawer and search, phase 5 dock styling, the phase 4 wallpaper engine, phase 3 folders and gestures, phase 2 layout engine and phase 1 settings.

## Version 2: the card look (in progress, on the v2-card branch)

A simpler look, after Quartz Lore: the home screen and the app drawer are each one rounded card over the blurred wallpaper.

- **Home card:** colors picked from the wallpaper the way Lore picks a cover's (primary and secondary), as a linear, radial or four-corner blend, or your own. Light or dark tint and blur around it (Off, Some, More, Most), and a drop shadow that's a glow in the card's color or a plain dark shadow. A solid pill dock in the secondary color (or your own), with an optional border, at the bottom, left or right.
- **Top bar (always on):** search, the weather, the weather and search, the date, or your own words (a quote, say), the last two with or without search.
- **Drawer card:** swipe up and the dock morphs into the search bar, the tabs slide in from the left and the letters ripple in; closing shrinks the card back into the top bar. The chosen tab sits on the secondary color.
- **Side by side:** unfolded (and on tablets, if you turn it on), the drawer card stays open on one half and the cover screen's home card is on the other. The top bar leaves search out there, since the drawer's search is right beside it.
- **Page bubbles instead of dots:** while the pages move, each dock icon shrinks into a bubble and the bubbles spread out to one per page; the page you're on grows into its color as you swipe, and when the pages stop the bubbles slide back and the icons pop out of them. Bubbles get a border when the dock has one.
- **One font:** your font for the home screen, dock, drawer and top bar; widgets (the flip clock too) follow it unless you give them a widget font.
- **Settings and setup in a dark card:** like the drawer, rising in over the blurred home screen; screens slide in from the right and panels fade up; the card's secondary color is the accent. Slimmer: no old dock, drawer or icon styles. Setup asks for the wallpaper, then styles the home card and the icons with live previews.
- **Weather page in a card:** in the home card's colors, with a black top bar and darker panels; switching places slides.
- **Settings, setup and the weather page live inside the launcher:** no separate windows, so nothing shows the bare wallpaper going in or out (Android's own window and back-gesture animations no longer run). Folded, on phones and on tablets without side by side, the page rises over the home card. Unfolded with the drawer beside the home card, it opens in the drawer's half instead, with the home card beside it changing live as you change settings. Going from one page to another slides like Settings' screens (the weather from Settings, or Settings from the weather), and back returns to where you were; Home closes them all. The Quartz Settings shortcut still works: it hands over to the launcher.
- **Theme files version 2:** carry the card look; version 1 files still load.
- **The old look is gone:** the card is the only home screen, dock and drawer. Dock styles (shapes, patterns, gradients, edge light, glass), old icon styles, drawer styles and sizes, the swap handle and their settings screens are deleted. Widget panels are rounded panels like the dock.
- **Icons and folders:** one look everywhere: Shape, Standard (as the app drew it), Minimal (one color on a plate in the secondary color or your own) or an icon pack, each with an optional border (icons with no shape get a border around their own outline). Folders match the icons or take one color, and any folder can have its own (⋯ › Color).

## Phase 9: what's new (so far)

- **Choose your Home Screen:** setup opens on a carousel of ten ready-made home screens (Crystal, Clean, Midnight, Paper, Tide, Liberl Sky, Midnight Orbment, Bracer Crimson, Septium Mist, Pure Septium & Brass), each drawn live in this screen's shape with its real wallpaper, widget, icons and dock. **Use** one, then answer a couple of practical questions (fold carry-over and which half, the grid) and you're done. **Start from scratch** (customize every detail) walks through every question, look included; **Import from backup** reads a settings file.
- **Starting points:** Dock › Style and the icon settings (and their setup steps) open with a row of ready-made styles drawn on your own apps: docks (Glass, Taskbar, Pill, Wave, Ribbon, Crystal, Neon, Paper, No background) and icons (As they come, Circles, Frosted, One color, Dark tiles, Gems, Rings, Paper, Neon). Pick one, then change anything. Icon presets keep your icon pack and go through Apply.
- **Dark patterns on the dock and icons:** like the wallpaper's, the dock's and icons' line and dot patterns can be Light or Dark (Dock › Style and the icon settings, per place for the dock and drawer). The crystal patterns shade both ways already, so they don't ask.
- **Date widgets:** Day and date (W | 16 on a card), Date (Dec / 16th), Calendar page, Date and year, Month (today circled), Week, Date line (DEC WED 16), and three 1 × 1s (W16, 16th, 12/16). They use your widget panel, the flip cards' color as paper, the accent, and light and bold weights of the widget font (Outfit Bold added). Month and weekday names, the week's first day and the number order follow your language and country.
- **Widget menu and gallery:** hold a widget for a row of buttons: Resize, Style, Settings, Remove. Style and Add a widget show every widget as a live picture on a four-column grid (a 1 × 1 takes a column, a forecast the row), grouped into Clocks, Dates, Weather, Forecasts and Two places with buttons to show one group. A new style takes its own size if there's room. A widget's own settings (its place, big icon, what tapping it opens) are at the top of its Settings page. Weather with no location says "Tap to set your location", and the weather page has a Set your location / Try again button.
- **Weather page:** tapping any weather widget opens Quartz's weather page for that widget's place: the temperature, feels like, high and low, a sentence about what's coming, US weather warnings (National Weather Service), rain or snow in each quarter hour of the next 2 hours, the past 2 hours of rain radar (RainViewer) over map lines drawn on the phone (Natural Earth, so no map service is involved), 24 hours, 7 days with low-to-high bars, and tiles for wind (speed, direction, gusts), UV, air quality (US AQI, PM2.5), humidity and dew point, visibility, pressure and its trend, sunrise and sunset. °F/°C switch at the top. Saved places: add by city, ZIP/postal code or airport code (airports are looked up on the phone), give them your own names ("Mom & Dad"), reorder, remove; each shows its local time, time difference, nearest airport and elevation. Warnings and radar can be turned off in Settings › Widgets.
- **Weather widgets:** one day: Temperature, Weather icon, Low and high (1 × 1), Weather tall (1 × 2), Weather small, Wind, Sunrise and sunset (2 × 1), Weather card, Big weather, Flip clock and weather small, Weather details (2 × 2), and the Weather bar (4 × 1, redesigned). Forecasts: Next hours, 5-day forecast (4 × 1), Flip clock and forecast (4 × 2), Today and 5 days (4 × 3). Two places: side by side (4 × 1) and with three days each (4 × 2). Each widget's menu sets its place (your weather or a saved place) and, where there's an icon, Big icon (spills past the panel).
- **Weather icon styles:** Settings › Widgets › Weather › Icons: Fill (the original), Flat, Line or Mono. Mono takes the widget's text color so it reads on any panel. All four are Meteocons (MIT), bundled.
- **Tap opens:** every Quartz widget's menu has **Tap opens**: the usual (your calendar for dates, alarms for clocks, a refresh for weather), nothing, or any app.
- **Fonts:** Settings › Fonts picks a font for home screen labels, dock and drawer labels (each can follow the home screen) and widgets (Outfit by default). Choices: your phone's font (including one picked in the phone's own settings), Outfit, Android's families (sans, condensed, serif, mono, casual, cursive, small caps), fonts on this phone, and fonts you add: a .ttf/.otf or a family's .zip straight from Google Fonts (variable files are kept when a zip has both). Widget text shrinks to fit a wider font. Added fonts travel inside theme files.
- **Themes screen:** Settings › Themes (also on the home screen's long-press menu) keeps the chosen theme pinned at the top, drawn like your own home screen, with its name and Use theme button, and every theme in a grid below (tap one to look; three to five across by width). **Use** one and only the look changes (dock, icons, wallpaper, fonts, widget colors, badges); your apps, layout and widgets stay put, and its icons are drawn ahead with the Styling your icons popup.
- **Theme files:** Settings › Themes › **Save your look as a theme** saves just the look (dock, icons everywhere, the wallpaper with its photo, widget colors and accent, badge style) under a name you give it, with no apps or layout. **Load a theme** shows the theme's name before it replaces your look. Setup's Import from backup takes a theme file too, then asks the practical questions. The file is plain JSON (`quartz-launcher-theme`, version 1), ready for a theme gallery later. The built-in home screens (all but Crystal) are theme files kept in the app (`assets/themes`), with each photo and font stored once beside them; their fonts are Google Fonts under the OFL (credited in About). A wallpaper set to a gradient or color leaves out the photo it remembers from before. The unfolded wallpaper is the one a phone or tablet shows; a separate cover-screen wallpaper goes with it only while the cover has its own.
- **Gradient presets:** a dock gradient and an icon gradient background each get a row of ready-made gradients matching the wallpaper presets; picking one keeps how see-through each end is.
- **A real first home screen:** five everyday apps in the dock (calls, messages, the web, the camera, email; the next ones along on a tablet), a row of useful apps along the bottom of your home page with **Quartz Settings** first, and a **Quartz tips** card with buttons for wallpaper, setup and settings. Everything else is in the drawer. Fixes the empty home screen after a fresh install.
- Phones and tablets open on the middle of three pages (existing layouts keep their home page). Tablets start with a 7 × 6 grid.
- **Setup comes back until it's finished**, at the step you were on, whenever the home screen shows (Back gives it a minute's rest). Returning from making Quartz your home screen moves straight on.
- **Setup screens:** dock style and color in one step like Settings › Dock › Style with the dock pinned above; the icon preview pinned on the icons step; moving pictures for which way to swipe, icons or list, how the drawer scrolls and how it opens; and your home page with the widget you pick (columns 3 to 5, rows 1 to 3 on a tablet).
- **More color control:** gradients for the dock and icon plates run across, down, diagonally or radially (from the middle out); every dock and icon plate color has a See-through slider; the dock and icon patterns have a Size slider with the usual size (100%) in the middle, from about 35% to 280%.
- **Mouse:** a right click opens menus straight away: an app's menu on an app (home, dock or drawer), a widget's menu on a widget, the home menu on empty space; a folder just opens. Hold the left button to drag things, as with a finger.
- **Drawer edge light:** the app drawer's panel takes the dock's edge light (hairline, soft or bright), with no separate setting.
- **Folders wear your icon style:** a folder's tile follows the icon settings of the place it's in (home or dock): shape, background color or gradient, pattern, see-through, edge light and shadow. With no background it keeps its light veil, cut to your shape, and the little app grid moves in on round shapes so it stays inside. The icon preview in Icons and badges shows a folder too.
- **Widget colors:** the flip cards and the accent (the clock's date, the tips card's buttons) each have their own color in Settings › Widgets. Numbers on a light card, and button text on a light accent, turn dark.
- **Unfolded screen layouts:** with "Cover screen carries over" on, the unfolded screen shows your cover pages two at a time, side by side (the cover's grid twice across), with the cover's dock plus its extra unfolded slots. With it off, the unfolded screen has a layout of its own: its own grid, pages, apps, folders, widgets and dock, arranged while unfolded, one page at a time. The first time, it's made from your cover pages so it doesn't start empty; after that the two are separate. (Apps' own widgets stay on the cover; Android shows each one in one place.)
- **Icon packs as drawn:** a pack's icons are left exactly as the pack drew them (no shape, background, frosted glass or edge light) unless "Use the shape on every icon" is on; your shape and background dress the icons the pack doesn't cover. Edge light on icon backgrounds is full strength and kept inside the shape, matching folders and the dock.
- **Pattern library:** 34 drawn patterns plus the 5 crystal ones, picked from a grid of little pictures, for the wallpaper, icon backgrounds, the dock and widget panels: dots, dot grid, polka dots, halftone, crosses; diagonal stripes (both ways), pinstripes, candy stripes, lines across and down, dashed and dotted lines, scanlines; grid, graph paper, dashed and dotted grids, diagonal grid, tartan; checkerboard, harlequin, honeycomb (outline and filled), triangles, cubes, zigzag, chevron; waves, scales, interlocking arcs, overlapping circles, rings. A Line weight slider makes lines and dots fine or bold. Rings can spread from the middle or any corner (Rings from): of the screen for the wallpaper and dock, of each icon for icon backgrounds. Patterns line up across the wallpaper, dock and widgets.
- **Strokes:** a line around each icon and folder (Icons and badges), or around the dock, which widget panels and a floating drawer match (Dock › Style). Solid, dashed, dotted or pen (thickens and thins with direction like a fountain pen nib), in any color and see-through, 0.5–8 dp wide. A dock running to the screen edge isn't stroked along that edge.
- **More dock shapes:** Zigzag, Sawtooth (teeth on both edges, pointed ends), Arch, Bowl, Tilt (left or right high), Wavy band (one smooth S along its length), Ribbon (a banner with folded, notched tails tucked behind each end) and Wavy ribbon, with a Tooth size, Depth or Ripple slider.
- **Color picker:** every color (wallpaper, dock, icons, widgets) has swatches, colors taken from your wallpaper (its gradient, or a photo's main colors), a saturation/brightness square with a hue bar, and a box to type a code like #efefef (or #80efefef where the color can be see-through).
- **Wallpaper presets:** each preset is exactly what its thumbnail shows; the gradient presets no longer carry over a pattern from before.
- **Drawer behind the dock:** an option (Settings › App drawer, with the dock kept showing) for the drawer to run to the screen edge under the dock, with your apps scrolling beneath it. Search, tabs and letters stay clear of the dock, and the dock stays usable on top.
- **Letter strip clicks:** a firm vibration click for each letter as you slide (follows your touch vibration setting).
- **Frosted glass icons:** a "Frosted glass" icon background: your wallpaper blurred behind each icon in its shape, like the dock, under a see-through tint you pick. Folders get it too. Edge light, pattern and shadow still apply (no shadow under the glass itself).
- **Letter scroller:** letters down the side of the app drawer when it scrolls up and down in A to Z order. Touch one or slide along them to jump; a big letter shows beside your finger. On by default (Settings › App drawer › Order).
- **Remember where you were:** an option to have the drawer open on the tab and spot you left (each tab keeps its own). Off by default.
- **Tab order:** up and down arrows beside each of your tabs in Settings › App drawer › Tabs. All apps stays first.
- **Shortcuts under the tabs:** pin apps (Settings, Quartz Settings, a calculator…) below the tabs, one tap away from any tab. Add, order and remove them in Settings › App drawer › Shortcuts. Profiles carry them.
- **Home menu:** long-press an empty spot for Wallpaper, Themes, Widgets, Quartz settings and Pages (Restart setup is in Settings). The test panel is gone from it.
- **App menus:** hold an app and let go (home, dock or drawer) for App info, Uninstall (apps you installed), and Remove from home or Add to home screen. While dragging, an **Uninstall** target sits next to Remove.

## Phase 8: what's new

- **Widgets:** long-press an empty spot on the home screen and tap **Widgets**. Four to pick from, each on a glass panel that matches your dock (glass, gradient, pattern and edge light):
  - **Clock:** the time, big, with the date under it in your widget color.
  - **Flip clock:** two cards that really flip over as the minutes change, with the full date underneath.
  - **Flip clock and weather:** the flip clock with today's weather under it; the weather icon spills over the panel's edge.
  - **Weather:** a slim bar with where you are, what it's like, the temperature, and today's high over its low.
- **Moving and resizing:** hold a widget and drag it. Pause over a spot and everything in the way moves aside to show where it would all go: icons glide to the nearest free spots, and other widgets slide to the nearest space that fits them. Resizing previews the same way. Hold and let go for its menu: **Resize** (drag the edge handles; they snap to the grid), **Change style**, **Widget settings**, **Remove**. Icons slide around widgets when you rearrange, and widgets travel with their page when pages move.
- **Weather:** from Open-Meteo (free, no account, no ads or tracking), only while a weather widget is on your home screen, about every half hour. Choose a city by name, or use this phone's location (coarse, rounded to about 1 km; Android asks first). °F by default, °C in settings. Animated Meteocons icons, with day and night versions.
- **Settings › Widgets:** a live preview, widget color, 24-hour time, motion on or off (flip and icon animation), where the weather is for, units, and when it last updated.
- **Widgets from your apps:** the picker's "From your apps" section lists every app with home screen widgets (Calendar, Gmail, music players…), with each widget's preview and size in cells. Android asks once per app whether Quartz may show its widgets, and the app's own setup runs if it has one. Hold one to drag it; hold and let go for **Resize** (only the ways the app allows, down to its smallest size), **Its settings** (when the app offers them), **Glass behind it** (a panel like Quartz's widgets that hugs what the app draws, with an even margin and matching rounded corners), or **Remove**. Widgets update while the home screen is showing. List widgets (like a calendar agenda) scroll as usual.
- **Setup** now offers one widget for your home page; the recommended setup adds a flip clock.
- On the unfolded screen turned upright (and sideways grids), widgets sit across the top of the page above your icons.
- Credits: Meteocons by Bas Milius (MIT), Outfit typeface (SIL OFL), Lottie by Airbnb (Apache 2.0), weather data by Open-Meteo.com (CC BY 4.0). Licences are in `app/src/main/assets/licenses`.

## Phase 7: what's new

- **Icon packs:** any pack made for Nova, Lawnchair and similar launchers. Use one everywhere, or turn off "Match everywhere" to pick one each for the home screen, dock and app drawer. Apps a pack doesn't cover get the pack's own frame when it has one.
- **Shapes:** app's own, circle, squircle, rounded square, square, teardrop, hexagon. "Use the shape on every icon" cuts pack icons too.
- **Style:** default, or minimal (one color: Android 13 monochrome icons where apps have them, a grey version otherwise).
- **Background:** none, light, dark, or a color you pick, as a plate behind each icon.
- **Badges** (Icons and badges › Notification badges): a dot or a count (99+) that changes color at two steps you choose. Folders add up their apps. Needs notification access, which you turn on yourself; Quartz only counts notifications per app and never reads them. Off by default.
- Icons are drawn in the background and kept, so the home screen never waits; the app's own icon shows until its styled one is ready.
- **Apply:** icon style changes show in the preview straight away and reach your icons when you tap **Apply** (or **Undo** to drop them). Apply draws every icon in the new style behind a "Styling your icons" popup, then the home screen switches over in one go. Leaving the screen keeps your changes; setup's icons step applies on Next. Icon sizes and badges still apply instantly.

## Phase 6: what's new

- **Drawer styles:** full screen, floating box, side list or bottom popup, with a Size slider (per screen). The dock stays showing while the drawer is open; turn off "Keep the dock showing" to cover it.
- **Tabs:** My tabs (name, icon, and apps you choose; Quartz suggests apps from what's on the phone and you approve each one) or Automatic (Android's own categories). Names down a sidebar on wide screens, an icon rail with the tab's name as a heading on narrow ones. The tabs sit on the side away from the dock.
- **Apps:** grid, list or swipeable pages. Columns fit the space on their own, or set your own number. A to Z or newest first, with optional letter or month headings.
- **Search** at the top of the drawer: apps always, Android settings pages (Wi‑Fi, Bluetooth, battery…), and contacts if you turn it on (Android asks first; read on the phone only). The Search gesture opens the drawer ready to type.
- **Setup** has a drawer style and tabs step. Profiles carry your tabs.
- **Later:** a custom drag-to-arrange order. File search isn't offered, because Android would have to let Quartz see all your files.

## Phase 5: what's new

- **Dock background** is a simple on/off; one **Roundness** slider (all the way left is square). Old Square/Rounded/None choices carry over.
- **Shapes:** straight, slanted, pointed, wave, or fade (solid at the screen edge, clear toward the middle).
- **Floating or flush:** flush runs to the screen edge like a taskbar, with only the inner corners rounded; icons stay clear of the system bars.
- **Fill:** the shared glass color or a gradient to a second color, plus an optional pattern (including the quartz ones) cut into the glass.
- **Edge:** none, hairline, or a soft or bright rim of light that's brightest at the top-left and bottom-right corners.
- **Padding** around the dock icons.
- **Swap handle** (Settings › Dock): a small pill on the dock's inner edge flips it to the other side, on every screen. "Swap dock side" also works as a gesture.

## Phase 4: what's new

- **Quartz wallpaper:** Quartz draws the wallpaper itself. Settings › Wallpaper has gradients (linear, radial, and four corners plus a middle color), solid colors, your own photos, patterns (dots, grid, stripes, checks, waves) and a Darken slider. Presets to start from. The old test pattern is still there as "Test".
- **Your photos stay on the phone:** Android's photo picker shares only the photo you choose; Quartz keeps a scaled copy in its private storage. Position it with Across, Up and down, and Zoom.
- **Folding phones:** Shared · cropped (the cover shows its half of the unfolded wallpaper), Shared · stretched (fitted to each screen), or Independent (a different wallpaper per screen).
- **Frosted glass:** the dock, app drawer and folders blur the wallpaper behind them. The blurred copy is made once per change and shared, so it costs almost nothing, and a new wallpaper engine after a fold draws instantly.
- **Readable on light backgrounds:** labels, folder text, the drawer header and the status bar turn dark on light glass and light wallpapers.
- **See-through slider:** now 0–100%, with 50% in the middle.
- **Setup:** a wallpaper step after the dock style. Profiles carry the wallpaper settings (not the photo).
- **After updating:** the wallpaper service was renamed, so your phone falls back to its own wallpaper once. Open Settings › Wallpaper and tap **Use Quartz wallpaper**.

## Phase 3: what's new

- **Folders:** drag an app onto another and hold for a moment (the target lights up), then let go. Drop more apps onto a folder the same way. Works on the home screen and in the dock. New folders are named from the apps' shared category when Android knows it.
- **Folder icons:** plain folder, folder with a badge (16 to choose from), or a 2×2 / 3×3 preview of the apps inside.
- **Opening:** full screen, floating box, pop-up above or below the folder (grid or list, with a grid size), or an expanding row (sideways or up and down). On the unfolded Fold, folders open within their own half.
- **Inside a folder:** tap the name to rename it; the ⋯ menu has Rename, Badge and Remove folder. Long-press an app and drag it out onto the home screen or dock. A folder left with one app turns back into that app.
- **Gestures:** swipe past the first or last page, pinch, and two-finger swipe down now work, along with swipe up/down and double-tap.
- **Quartz Lock:** "Lock screen" gestures work once Quartz Lock is turned on in Accessibility settings (you're asked the first time). It can only lock the screen.
- **Profiles** now carry folders too.

## Phase 2

The layout engine: dock on any edge, per-device grids, grid flip on rotation, positions kept on grid changes, rotation lock, layout in profiles.

## Phase 2: what's new

- **Dock on any edge:** bottom, top, left, right or none, per screen. Full length or fit to icons; side docks sit top, middle or bottom. Long docks scroll. On the Fold, a side dock stays on the outer edge.
- **No dock + apps button:** the button sits on the home screen.
- **Per-device grids:** phones and the cover screen have their own grid; tablets have their own single grid (no more doubled phone layout). Up to 10 × 10.
- **Grids flip when the screen turns:** a tablet held upright (or a phone allowed to rotate) flips the grid, iPad style, keeping every app in order.
- **Changing the grid keeps your apps in place:** each app keeps its row and column; only apps that no longer fit move.
- **Unfolded:** pages are always one strip (the old Paired mode is gone, its apps moved onto your pages). With carry-over off, the unfolded screen shows one page at a time in its own grid.
- **Rotation:** the phone and cover screen stay upright unless you allow rotation in Settings › Home screen.
- **Profiles include your layout:** export/import moves settings and home screen between devices. Missing apps leave empty spots.
- **Uninstalled apps** free their spots instead of leaving invisible gaps.

## Phase 1: what's new

- **Setup wizard** on first launch: privacy promise, set as default home, then Recommended / Walk me through it / Import. Function first (dock, grid, fold carry-over, drawer), then form (dock style, color and glass, icons, widgets), with a live preview of this device on every question.
- **Settings** (long-press an empty spot → Quartz settings): a search box at the top (every setting by name and the words people use for it, e.g. "blur" or "labels"; a result opens its screen and tab), then Home screen, Dock, App drawer; Themes, Wallpaper, Icons and badges, Widgets, Fonts; Gestures; Privacy & backup, Restart setup, About.
- **Synced vs per-screen settings:** on a foldable, tap the cover or unfolded screen at the top to choose which one you're editing. Per-screen settings show a link chip: "Synced with the other screen" or "Only this screen".
- **Gesture map:** each gesture holds one action. Picking a taken gesture for the app drawer asks before replacing it.
- **Profiles:** export and import settings as a file (Privacy & backup).
- **Wired into the home screen now:** grid, pages, cover side, page mode, dock color/see-through/shape/roundness, app names, icon size, drawer columns and color, the apps button, swipe up/down and double-tap actions.
- **Saved for later phases:** dock position on other edges, drawer styles, icon shapes, badges, widgets, rotation lock, blur behind the dock.

## Phase 0

The fold test build underneath: its only job was to prove fold behavior on real devices.

## What it does

- Can be set as the default home app.
- **Cover screen / phone:** one grid (default 4×6) plus a dock.
- **Unfolded / tablet:** the same grid doubled horizontally (4×6 → 8×6). The cover layout lands on the left or right half, split at the hinge position the phone reports.
- Long-press an icon and drag it to any slot, including across halves and into the dock. Drag to **Remove from home** at the top to take it off (it stays installed).
- Several home pages (default 3). Swipe left/right; while dragging, hold an icon at the screen edge to flip pages.
- Unfolded page modes (test panel): **Paired** (each cover page has its own inner half) or **Side by side** (unfolding shows two cover pages at once, like an open book).
- Rotated unfolded: one page at a time, with the same columns and rows as each page of the side-by-side view. Phones and tablets also keep their columns and rows when turned (the cells change shape), so icons stay put and can be moved as usual.
- Swipe up for a simple app drawer. Long-press an app there and drag it to a spot on the home screen.
- (Removed from the home menu in phase 9.) Long-press empty space for the **test panel**: what the device reports, cover side, grid size, test wallpaper, default home, copy report, event log.
- A **test live wallpaper** that labels which screen, size, and display it is drawing on.

## Build

Open the folder in Android Studio, let Gradle sync, and run on a device. Same Gradle, Kotlin, and Compose versions as Quartz Gallery.

For speed testing (scrolling, animations), use the **release** variant: View > Tool Windows > Build Variants, then set **:app** to **release** (sync Gradle first if only debug shows). Debug builds of Compose are noticeably slower. Both variants are signed with the debug key, so they install over each other.

## Test checklist

Do these on each device, then use **Copy report to clipboard** in the test panel and paste it into our chat.

### Every device (Fold 8, Pixel 10 Pro, Tab A11+, Alexa Tablet 12 Pro)

1. Install, open Quartz Launcher from the app drawer, open the test panel, tap **Set as default home**. Press Home: does Quartz come up?
2. Do the icons and labels load? Is tapping an app instant?
3. Drag an icon to another slot and into the dock. Does it land where you dropped it?
4. Swipe up: does the drawer open? Does the swipe-home gesture from an app feel normal, or janky?
5. Tap **Set Quartz test wallpaper**. Does the live wallpaper picker open and apply it?

### Fold 8 only

6. Folded: the hint/caption should say cover screen. Unfold: the cover layout should sit on the chosen half, captioned "Cover layout", with "Inner half" on the other side.
7. Fold and unfold several times. Smooth, or a flash/blank frame? Check **Last relayout** in the panel.
8. Switch **Left half / Right half** in the panel. Does the cover layout move?
9. Start dragging an icon, then fold or unfold mid-drag. The icon should go back to its spot without breaking anything.
10. Wallpaper, **Shared · cropped** mode: folded should show "LEFT HALF" (or "RIGHT HALF"); unfolded should show both halves with a dashed hinge line in the middle. Try **Shared · stretched** and **Independent** too.
11. Look at the wallpaper's info box on each screen. Is it one wallpaper engine redrawing at a new size, or a different engine number per screen?
12. Rotate the unfolded phone to landscape. Does the layout still make sense?

### Things to note

- Any crash: what you were doing right before.
- Whether Samsung asks to keep One UI Home, or resets the default home after a restart.
- Anything that feels slow.
