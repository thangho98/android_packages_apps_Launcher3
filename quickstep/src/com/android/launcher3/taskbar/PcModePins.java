/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;

import com.android.launcher3.LauncherPrefs;

import java.util.ArrayList;
import java.util.List;

/** PC mode taskbar pins, stored separately from the Home hotseat. */
final class PcModePins {
    static final String KEY = "pc_mode_pins";
    private static final String[] DEFAULT_PACKAGES = {
            "com.android.chrome",
            "com.android.documentsui",
            "com.google.android.gm",
            "com.google.android.youtube",
            "org.lineageos.etar",
            "com.android.calculator2",
    };

    private PcModePins() { }

    static SharedPreferences prefs(Context context) {
        return LauncherPrefs.getPrefs(context);
    }

    /** Pinned components in pin order. The first call stores the installed defaults. */
    static List<ComponentName> get(Context context) {
        SharedPreferences prefs = prefs(context);
        if (!prefs.contains(KEY)) {
            List<ComponentName> defaults = new ArrayList<>();
            LauncherApps launcherApps = context.getSystemService(LauncherApps.class);
            for (String pkg : DEFAULT_PACKAGES) {
                List<LauncherActivityInfo> activities =
                        launcherApps.getActivityList(pkg, Process.myUserHandle());
                if (!activities.isEmpty()) defaults.add(activities.get(0).getComponentName());
            }
            save(prefs, defaults);
            return defaults;
        }
        List<ComponentName> pins = new ArrayList<>();
        for (String id : prefs.getString(KEY, "").split("\n")) {
            ComponentName cn = ComponentName.unflattenFromString(id);
            if (cn != null) pins.add(cn);
        }
        return pins;
    }

    static boolean contains(Context context, ComponentName cn) {
        return get(context).contains(cn);
    }

    /** Appends or removes {@code cn}; returns {@code true} if it is pinned afterwards. */
    static boolean toggle(Context context, ComponentName cn) {
        List<ComponentName> pins = get(context);
        boolean pinned = !pins.remove(cn);
        if (pinned) pins.add(cn);
        save(prefs(context), pins);
        return pinned;
    }

    private static void save(SharedPreferences prefs, List<ComponentName> pins) {
        StringBuilder value = new StringBuilder();
        for (ComponentName cn : pins) {
            if (value.length() > 0) value.append('\n');
            value.append(cn.flattenToString());
        }
        prefs.edit().putString(KEY, value.toString()).apply();
    }
}
