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

Start still opens native All Apps in this stage. Stage (b), after (a) passes on the
device, adds the compact 380x460dp Start panel, search/Enter, separate desktop pins,
four-column pinned page, grouped A-Z page, Back and show-desktop behavior.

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

Do not start stage (b) until build and device results for (a) are reviewed.
