/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import com.android.launcher3.R;
import com.android.launcher3.util.PcModeUtils;

/** Small system tray which shares the native taskbar's visibility and lifecycle. */
final class PcModeTaskbarControls extends LinearLayout {
    private final View mIcons;
    private final TextView mBattery;
    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level < 0 || scale <= 0) return;
            boolean plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            mBattery.setText((plugged ? "⚡ " : "") + Math.round(level * 100f / scale) + "%");
        }
    };
    private final ViewTreeObserver.OnPreDrawListener mSyncVisibility;

    PcModeTaskbarControls(TaskbarActivityContext context, View icons) {
        super(context);
        mIcons = icons;
        mSyncVisibility = () -> {
            setAlpha(mIcons.getAlpha());
            setTranslationY(mIcons.getTranslationY());
            setVisibility(mIcons.getVisibility());
            return true;
        };
        PcModeUi ui = new PcModeUi(context);
        setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        setOrientation(HORIZONTAL);
        setPadding(0, 0, ui.dp(4), 0);

        View divider = new View(context);
        divider.setBackgroundColor(PcModeUi.withAlpha(ui.onSurfaceDim, 0x55));
        LayoutParams dividerParams = new LayoutParams(1, ui.dp(22));
        dividerParams.leftMargin = ui.dp(6);
        dividerParams.rightMargin = ui.dp(6);
        addView(divider, dividerParams);

        mBattery = ui.text("", 12, ui.onSurface);
        mBattery.setSingleLine(true);
        mBattery.setPadding(ui.dp(8), 0, ui.dp(10), 0);
        addView(mBattery, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        LinearLayout clock = new LinearLayout(context);
        clock.setOrientation(VERTICAL);
        clock.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        clock.setPadding(ui.dp(4), 0, ui.dp(10), 0);
        clock.addView(clockLine(ui, "HH:mm", 13, ui.onSurface));
        // "Th 7, 15/11" in Vietnamese.
        clock.addView(clockLine(ui, "EEE, dd/MM", 10, ui.onSurfaceDim));
        addView(clock, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));

        ImageView exit = ui.glyph(R.drawable.ic_pc_mode_exit, ui.accent);
        int padding = ui.dp(12); // 20dp glyph in a 44dp square
        exit.setPadding(padding, padding, padding, padding);
        exit.setBackground(ui.pressable(Color.TRANSPARENT, 12));
        exit.setContentDescription(context.getString(R.string.pc_mode_exit));
        exit.setTooltipText(context.getString(R.string.pc_mode_exit));
        exit.setOnClickListener(v -> Settings.Global.putInt(context.getContentResolver(),
                PcModeUtils.SETTING, 0));
        addView(exit, new LayoutParams(ui.dp(44), ui.dp(44)));
    }

    private static TextClock clockLine(PcModeUi ui, String format, float sp, int color) {
        TextClock line = new TextClock(ui.context);
        line.setFormat12Hour(format);
        line.setFormat24Hour(format);
        line.setTextSize(sp);
        line.setTextColor(color);
        line.setSingleLine(true);
        line.setGravity(Gravity.END);
        return line;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Sticky broadcast: delivers the current level immediately.
        getContext().registerReceiver(mReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED), null,
                new Handler(Looper.myLooper()), Context.RECEIVER_EXPORTED);
        getViewTreeObserver().addOnPreDrawListener(mSyncVisibility);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mSyncVisibility);
        getContext().unregisterReceiver(mReceiver);
        super.onDetachedFromWindow();
    }
}
