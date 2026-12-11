# MacDroid

**A complete macOS-style desktop for Android, with a full-screen laptop experience on an external display.**

MacDroid turns an Android phone into a desktop computer. You get a menu bar, a Dock, overlapping resizable windows, Spotlight search, Mission Control with multiple desktops, Control Center, Notification Center, a lock screen and a set of built-in desktop apps. Plug the phone into a monitor or TV and the desktop moves to the big screen while the phone becomes a multi-touch trackpad and keyboard.

> **About "running macOS":** MacDroid does **not** run Apple's macOS, and no Android app can. Apple's license only allows macOS on Apple hardware, and phone CPUs can't virtualize it at a usable speed. MacDroid is an original desktop environment written from scratch in Kotlin and Jetpack Compose. It follows the macOS way of working, but uses its own icons, artwork and names and no Apple code or assets.

| Desktop | Dark mode |
|---|---|
| ![Files](docs/screenshots/01_files.png) | ![Dark](docs/screenshots/14_dark_mode.png) |
| ![Notes + Calculator](docs/screenshots/02_notes_calculator.png) | ![Control Center](docs/screenshots/08_control_center.png) |
| ![Launchpad](docs/screenshots/10_launchpad.png) | ![Displays](docs/screenshots/settings_displays.png) |
| ![Calendar](docs/screenshots/05_calendar.png) | ![Phone as trackpad](docs/screenshots/20_phone_trackpad.png) |

## Features

### Desktop
- **Menu bar** with the system menu (About, System Settings, Force Quit, Sleep/Restart/Shut Down, Lock, Log Out), per-app menus with keyboard shortcuts, and status items: external display, battery, Wi‑Fi, Spotlight, Control Center, and the clock (which opens Notification Center).
- **Windows:** traffic-light buttons, drag, resize from any edge or corner, double-click to zoom, full screen, edge snapping/tiling (halves, maximize), open/close/minimize animations, and unsaved-changes dots.
- **Dock:** magnification, running indicators, bouncing launches, minimized windows, Downloads stack, Trash, pin/unpin, left/bottom/right position, auto-hide.
- **Spotlight** (⌘Space): apps, settings, notes, files, calculator results and web search, all usable from the keyboard.
- **Mission Control** (⌃↑ or three-finger swipe up): live window thumbnails and multiple desktops (Spaces) that you can add or remove.
- **Launchpad:** every built-in app plus every installed Android app, with paging and search.
- **Control Center:** Wi‑Fi, Bluetooth, screen mirroring, Focus (Do Not Disturb), dark mode, torch, brightness, volume, Now Playing, screenshot, lock.
- **Notification Center:** your phone's notifications (with notification access), plus calendar, battery and world-clock widgets. New notifications also appear as banners.
- **⌘Tab app switcher**, **Force Quit** (⌥⌘Esc), **lock screen** with an optional password (salted SHA-256) and auto-lock, **boot screen**, **screenshots** (⌘⇧3, saved to the Desktop folder), and desktop icons with context menus.
- **Appearance:** light, dark or auto; 8 accent colours; reduce transparency; 8 built-in wallpapers that adapt to light and dark mode, or any of your photos.

### Built-in apps
| App | What it does |
|---|---|
| **Files** | Full file manager with sidebar, icon/list views, search, back/forward, path bar, new folder/file, rename, copy/cut/paste, duplicate, compress/expand ZIP, Get Info, Trash with Put Back, Open With (Android apps), Share |
| **Browser** | Tabbed browser (Android System WebView) that requests desktop sites by default, with bookmarks, a start page, downloads to the Downloads folder, and find |
| **Notes** | Auto-saving notes with pinning, search and checklists |
| **Calendar** | Month view with events |
| **Photos** | Your photo and video library: albums, favourites, a viewer with zoom, and Set as Wallpaper |
| **Music** | Plays your music library (songs, artists, albums, Up Next), with shuffle/repeat and seeking |
| **Terminal** | A real Android shell (`/system/bin/sh`) with history, tab completion, Ctrl‑C, and `cd`/`open`/`edit`/`sysinfo` built-ins |
| **Text Editor** | Plain-text and code editor with open/save/save as, find and replace, and an unsaved-changes prompt |
| **Calculator** | Basic and scientific modes, memory, a paper tape and keyboard input |
| **Preview** | Image viewer (zoom, rotate, flip through a folder) and PDF viewer with page thumbnails |
| **Clock** | World clock, stopwatch, timer and alarms (via Android's alarm app) |
| **Activity Monitor** | CPU, memory, energy, disk and network graphs; quit or force-quit apps |
| **System Settings** | 16 panes: General, Appearance, Wallpaper, Desktop & Dock, Displays, Control Center, Notifications, Sound, Network, Bluetooth, Battery, Keyboard, Trackpad & Mouse, Users & Login, Privacy & Security, Internet & Search |

**Android apps** appear in Launchpad, Spotlight and the Dock (right-click → Keep in Dock). They open in their own Android windows: on the external display when your phone supports freeform/desktop windows, otherwise on the phone.

### External display: the "MacBook mode"
Connect a USB‑C to HDMI adapter, a USB‑C monitor, or cast wirelessly. MacDroid detects the display automatically:

- The desktop goes full screen on the monitor, scaled to a comfortable "looks like" resolution (for example 1440 wide on a 1080p screen). You can change the scaling in **System Settings → Displays**.
- The phone becomes a **trackpad**:
  - one finger moves the pointer
  - tap to click; two-finger tap to right-click
  - double-tap and drag to drag
  - two-finger scrolling with inertia
  - three-finger swipe up for Mission Control, down to show the desktop, left or right to switch desktops; three-finger tap for Launchpad
  - on-screen buttons for left and right click
- A **keyboard** button opens the phone's keyboard and sends what you type to the big screen. There are also shortcut chips for Search, ⌘Tab, Mission Control, Launchpad, esc, ⌘W, ⌘Q, Screenshot and Lock.
- **Bluetooth or USB keyboards and mice** work directly. A mouse used on the phone is captured and drives the external pointer.
- Three hosting modes (**System Settings → Displays**):
  1. **Desktop + phone trackpad** (default). With "Display over other apps" allowed, the desktop runs in a foreground service, so the big screen keeps working while you use other apps on the phone. Without that permission it uses an Android `Presentation`.
  2. **Native desktop window:** runs as an activity on the external display, so Android apps open next to it in freeform windows (needs device support; see below).
  3. **Mirror phone.**

#### Optional: Android desktop mode for Android apps
On phones without a built-in desktop mode (such as Samsung DeX or Motorola Ready For), you can enable freeform windows over `adb`. Android apps then open as windows on the external display:

```sh
adb shell settings put global enable_freeform_support 1
adb shell settings put global force_desktop_mode_on_external_displays 1
adb shell settings put global force_resizable_activities 1
adb reboot
```

## Keyboard shortcuts
Most PC keyboards have no Command key, so with **Use Ctrl as ⌘** on (the default) Ctrl acts as ⌘. The Meta/Windows key always does.

| Shortcut | Action |
|---|---|
| ⌘Space | Spotlight |
| ⌘Tab / ⌘⇧Tab | Switch apps |
| ⌘\` | Cycle windows of the current app |
| ⌘N / ⌘O / ⌘S | New / Open / Save |
| ⌘W / ⌘Q / ⌘M / ⌘H | Close window / Quit / Minimize / Hide |
| ⌘C / ⌘V / ⌘X / ⌘Z / ⌘A | Edit commands (also on Mac-layout keyboards) |
| ⌃⌘F or F11 | Full screen |
| ⌃↑ / F3 | Mission Control |
| ⌃← / ⌃→ / ⌃1…9 | Switch desktops |
| F4 | Launchpad |
| ⌘⇧3 | Screenshot |
| ⌥⌘Esc | Force Quit |
| ⌃⌘Q | Lock screen |

## Using MacDroid as your home screen
**System Settings → General → Use MacDroid as Home app** (or Android Settings → Apps → Default apps → Home app). After that, pressing Home goes to the desktop. Choose **Shut Down…** from the system menu to go back to Android's own launcher picker.

## Permissions
Every permission is optional. Each one only enables the feature listed, and you can grant them all from **System Settings → Privacy & Security**.

| Permission | Used for |
|---|---|
| All files access | Browsing the whole phone in Files (otherwise Files uses MacDroid's private Home folder) |
| Photos/videos, music | Photos, Wallpaper, Music |
| Notification access | Notification Center and banners |
| Display over other apps | Keeping the external desktop running in the background |
| Modify system settings | The brightness slider |
| Do Not Disturb access | The Focus toggle |
| Internet | The Browser |

MacDroid has no analytics and sends no data anywhere.

## Building
Requirements: JDK 17 and the Android SDK (platform 35).

```sh
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # minified build, signed with the debug key for side-loading
./gradlew testDebugUnitTest      # unit tests + Robolectric screenshot test (writes app/build/screenshots)
./gradlew lintDebug
```

Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Minimum Android version is 8.0 (API 26). The external-display trackpad works on any phone with video output or casting; native desktop windows need Android 10+ with freeform support.

If Maven Central rate-limits the Robolectric runtime download, put the `android-all-instrumented` jars in a folder and set `ROBOLECTRIC_DEPS_DIR` to that folder.

## Architecture
- Single-activity Jetpack Compose app (`com.macdroid`):
  - `core/`: state and services. `Mac` is the root singleton; `DesktopController` manages windows, spaces, overlays and keyboard shortcuts. The other services are the file system with Trash/ZIP, Android app catalogue, system status, notifications, music player, expression evaluator, settings and permissions.
  - `ui/desktop/`: menu bar, Dock, window frames, Spotlight, Launchpad, Mission Control, Control Center, Notification Center, lock and boot screens.
  - `apps/`: the built-in apps. Each one is a `BuiltinApp` with menus and content, registered in `Registry.kt`.
  - `display/`: external display detection and hosting (overlay service, `Presentation`, native activity), the virtual pointer that injects mouse events, the trackpad, and keyboard forwarding.
- Every menu, dialog and overlay is drawn inside the desktop's own layer tree; there are no Compose popups. This lets the same desktop render unchanged on any surface, including overlay windows on another display.
- The desktop renders at a logical "looks like" width through a density override, so it scales cleanly from a 6" phone to a 4K monitor.

## Licence notes
- The UI font is [Inter](https://rsms.me/inter/), under the SIL Open Font License (see `third_party/Inter-OFL.txt`).
- MacDroid is not affiliated with or endorsed by Apple Inc. "macOS" and "MacBook" are trademarks of Apple Inc. and are used here only to describe the style of the interface.
