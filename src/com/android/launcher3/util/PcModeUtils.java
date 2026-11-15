/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.util;

import android.content.Context;
import android.net.Uri;
import android.provider.Settings;
import android.view.Display;

/** The user-selected PC UI on the built-in display; independent of other desktop displays. */
public final class PcModeUtils {
    public static final String SETTING = "pc_mode_enabled";
    public static final Uri URI = Settings.Global.getUriFor(SETTING);
    public static final int BAR_HEIGHT_DP = 44;
    public static final int ICON_SIZE_DP = 28;
    public static final int CONTROLS_WIDTH_DP = 200;
    /** Search + show-desktop buttons (44dp each) and a divider with 6dp margins, after Start. */
    public static final int LEFT_CONTROLS_WIDTH_DP = 101;

    private PcModeUtils() { }

    public static boolean isEnabled(Context context) {
        return isEnabled(context, context.getDisplayId());
    }

    public static boolean isEnabled(Context context, int displayId) {
        return displayId == Display.DEFAULT_DISPLAY
                && Settings.Global.getInt(context.getContentResolver(), SETTING, 0) == 1;
    }
}
