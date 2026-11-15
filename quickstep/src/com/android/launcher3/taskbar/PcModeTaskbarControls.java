/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher3.R;
import com.android.launcher3.Utilities;
import com.android.launcher3.util.PcModeUtils;

import java.text.NumberFormat;
import java.util.Date;

/** Small system tray which shares the native taskbar's visibility and lifecycle. */
final class PcModeTaskbarControls extends LinearLayout {
    private final View mIcons;
    private final TextView mBattery;
    private final TextView mClock;
    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) {
                    mBattery.setText(NumberFormat.getPercentInstance().format((double) level / scale));
                }
            }
            updateClock();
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
        setGravity(Gravity.CENTER_VERTICAL);
        setOrientation(HORIZONTAL);
        setPadding(0, 0, dp(4), 0);
        mBattery = label(11);
        addView(mBattery, new LayoutParams(dp(40), LayoutParams.MATCH_PARENT));
        mClock = label(11);
        addView(mClock, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));

        ImageButton exit = new ImageButton(context);
        exit.setImageResource(R.drawable.ic_pc_mode_exit);
        exit.setImageTintList(ColorStateList.valueOf(context.getColor(R.color.all_apps_button_color)));
        exit.setPadding(dp(12), dp(12), dp(12), dp(12));
        exit.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), null,
                new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        exit.setContentDescription(context.getString(R.string.pc_mode_exit));
        exit.setTooltipText(context.getString(R.string.pc_mode_exit));
        exit.setOnClickListener(v -> Settings.Global.putInt(context.getContentResolver(),
                PcModeUtils.SETTING, 0));
        addView(exit, new LayoutParams(dp(44), LayoutParams.MATCH_PARENT));
    }

    private int dp(int value) {
        return Utilities.dpToPx(value, getContext());
    }

    private TextView label(int size) {
        TextView view = new TextView(getContext());
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(getContext().getColor(R.color.all_apps_button_color));
        return view;
    }

    private void updateClock() {
        Date now = new Date();
        mClock.setText(DateFormat.getTimeFormat(getContext()).format(now) + "\n"
                + DateFormat.format("dd/MM", now));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(mReceiver, filter, null,
                new Handler(Looper.myLooper()), Context.RECEIVER_EXPORTED);
        getViewTreeObserver().addOnPreDrawListener(mSyncVisibility);
        updateClock();
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mSyncVisibility);
        getContext().unregisterReceiver(mReceiver);
        super.onDetachedFromWindow();
    }
}
