# J716F native PC mode

Stage (a) changes Launcher3 and the PC entry hook in WMShell. It is active when `Settings.Global.pc_mode_enabled=1`
on `Display.DEFAULT_DISPLAY`; tablet mode and other displays retain their existing UI.
WMShell continues to own tasks, captions, resizing, rotation and exit-to-fullscreen.
On PC entry, Shell activates its default desk; taskbar/All Apps launches explicitly
request freeform, including restored tasks made fullscreen by a previous PC exit.

## Stage (a)

- Persistent bottom bar: 44dp, 28dp app icons, 44dp touch targets, 22dp Start glyph,
  physical-left alignment and a one-pixel top separator. The rightmost 160dp contains
  battery, time/date and an exit button using the same global PC mode setting as QS.
- Taskbar profile, icon drawable bounds, layout, touch region and app insets change
  together. Transparent space used by native animations/tooltips above the visible
  bar is not part of its 44dp height.
- Hide Home workspace/hotseat/page indicator while PC mode is enabled, preserving
  their data and widgets. The native desktop wallpaper remains the desktop surface.
- Suppress bottom Home/Overview swipe consumers only during unlocked PC mode.
  Keep edge Back and screen-pinning/keyguard handling. No navigation setting or
  persistent statusbar disable flag is changed.
- Observe the setting and recreate the built-in taskbar on entry/exit. Keep native
  IME, shade, keyguard and dream stashing; the tray follows the icon row visibility.

## Stage (b)

Spec: `SPEC-0.7.7-vs-native.md` (app 0.7.7). Only active when `isPcMode()`.

1. Start panel (`PcStartPanel`): floating view in the taskbar overlay window,
   min(380dp, 45%) x min(460dp, 85%) of the usable area, bottom-left, bottom edge on
   the bar top, no caption, opaque `system_neutral1_900`. Start button, Meta/search
   key and `TaskbarAllAppsController.toggle*` open it instead of All Apps; it never
   toggles closed. Search folds case/diacritics (`đ`->`d`) and also matches package
   names; Enter/GO opens the first result (DOWN only, repeats ignored). Pinned page
   (4 columns) and grouped A-Z page; Back/`‹ Back` returns to Pinned, else closes.
   Outside tap, Esc, app launch and task-to-front close it; each open starts fresh.
   Launches go through `TaskbarActivityContext.startPcModeApp` (the in-app All Apps
   path: freeform/recents restore). Long-press pins/unpins with a toast.
   Apps come from the taskbar All Apps model, or `LauncherApps` for the current user
   when repository binding leaves that empty. Footer power button exits PC mode.
2. Separate pins (`PcModePins`, LauncherPrefs `pc_mode_pins`, flattened components in
   pin order). First use stores the installed defaults: Chrome, Files, Gmail, YouTube,
   Etar, Calculator. In PC mode `TaskbarModelCallbacks` shows these instead of the Home
   hotseat/predictions and recommits on pin or app-list changes; native code then merges
   running tasks (a pin's task uses its slot, other windows follow in run order). Bar
   drop targets and the native "Pin to taskbar" shortcut are off in PC mode so the
   Home hotseat is never edited; it is unchanged after exit.
3. Left group: `PcModeTaskbarLeftControls` (Search 20dp, Show desktop 20dp, 1x22dp
   divider; 101dp) sits in a gap TaskbarView leaves right after Start, like the tray it
   follows the icon row's visibility. Search opens Start with the field focused and IME.
   Show desktop minimizes every running, non-minimized desktop task through
   `IDesktopMode.minimizeDesktopApp`; tapping an icon then unminimizes that window.
   Native All Apps/recents dividers are not added in PC mode.
4. Tray (200dp, right-aligned): divider, battery 12sp (`⚡ 84%` while plugged in),
   two-line `TextClock` (`HH:mm` 13sp, `EEE, dd/MM` 10sp dim -> "Th 7, 15/11"), power
   glyph 20dp tinted `system_accent1_200`. Start glyph is accent-tinted too.
5. Running state and long-press menu: kept native, restyled.
   - Bar order is native (pins, a pin's running task on its slot, then other running
     apps in run order). Line under the icon: 3dp tall, open window 10dp accent,
     minimized 5dp `system_neutral2_300`.
   - Not ported from 0.7.7: the separate "focused" state (20dp line), the 0x2A/0x14
     background pills, "covered but not minimized" (5dp), apps opened earlier in the
     session, and second+ windows of a pinned app listed right after it (native
     multi-instance groups by package; use its window list instead).
   - Menu: native popup plus "Ghim vào thanh tác vụ"/"Bỏ ghim" (`PcModePinShortcut`,
     toast like Start). Native already offers app info, new window/manage windows and
     close. Tap = open or bring to front (0.7.7 "Mở"/"Đưa lên trước"); maximize and
     back-to-window stay on the window caption rather than this menu.

## Validation and handoff

Source review, `git diff --check` and new resource XML parsing are complete. Two
TaskbarSpecsEvaluator tests cover PC sizing across Home grids and returning to
tablet sizing. Compilation, those tests and runtime checks are **pending**.
Build only through Claude's resource-limited unit; do not run m/mmm/Soong directly.
Do not install the old desktop prototype APK or change sensor persist files.

After build/flash and the ROM regression suite, check on the device:

1. Enter PC mode using QS, both with no apps and with an existing app. Check landscape,
   wallpaper-only desktop, left Start and right tray. Visible bar/touch height is
   44dp (88px at 320dpi); no gesture strip or three-button row below it.
2. Open native All Apps from Start and launch two apps. Check real windows, active
   task indication, taskbar switching, close/resize/maximize and caption drag.
3. Verify taps at both ends of the bar and icon overflow; windows must not cover
   the bar or leave a gap above it. Tapping wallpaper must not steal window focus.
4. Swipe from the bottom: no Home/Overview transition. Edge Back must work. Test
   keyboard open/close and notification shade: no invisible tray intercepting taps.
5. Lock/unlock and return from sleep: bar/tray hide and recover together, with no
   stranded navigation state. Verify mouse and touch input.
6. Exit via tray and via QS. Home widgets/dock, tablet taskbar, gesture navigation
   and the previous rotation setting must return. Repeat entry/exit twice.
   On the second entry, launch both a fresh app and an app made fullscreen on exit
   from Start/All Apps and the taskbar. Both should get captions and a running icon.
   Check Shell's active desk and the launch options/windowing mode in WM logs.
7. If an external display is available, confirm its existing desktop/taskbar is
   unchanged. Check large font and RTL for tray overlap and left Start placement.
8. Capture screenshots and window/insets dumps; inspect Launcher/SystemUI crashes.

Stage (b) device checks (append to the list above):

9. Start: 760x920px at bottom-left touching the bar; hint "Tìm ứng dụng"; "calc"+Enter
   opens Calculator once (also when Enter is held); "dong ho" finds Đồng hồ.
   "Tất cả ›" -> grouped A-Z; Back and "‹ Quay lại" return; reopen is always Pinned
   with an empty field. Long-press toggles pins with a toast. Outside tap, Esc and
   launching close it; launched apps open as windows. Footer power exits PC mode.
   Check IME show/hide, Back with IME open, and that no All Apps sheet appears.
10. Bar shows the default pins (not the Home dock); pinning/unpinning in Start updates
    it at once; a running unpinned app appears after the pins; dragging an icon does not
    change pins; after exit the Home dock is the same as before entry.
11. Left side reads Start · Search · Desktop · divider · pins/apps, no extra native
    divider. Search: Start opens with cursor in the field and the keyboard up. Desktop:
    with 2-3 windows open all minimize and the wallpaper shows; tapping one icon brings
    back only that window. Tooltips on hover; touch targets 44dp.
12. Tray: divider, "84%" / "⚡ 84%" when charging (plug/unplug updates), clock "HH:mm"
    over "Th 7, 15/11", accent power button; nothing clipped at large font; Start accent.
13. Running app: 10dp accent line; minimized (Show desktop or caption): 5dp dim line;
    closed: none. Long-press a pin: "Bỏ ghim" removes it from bar and Start; long-press
    a running unpinned app: "Ghim vào thanh tác vụ" adds it; toasts shown; Home dock
    unchanged. Native Close/App info still work.
