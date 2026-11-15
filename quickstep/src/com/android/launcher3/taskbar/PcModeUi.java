/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.ImageView;
import android.widget.TextView;

/** Dynamic-color palette and small view helpers shared by the PC mode Start panel and bar. */
final class PcModeUi {
    final Context context;
    final int surface;
    final int surfaceHigh;
    final int onSurface;
    final int onSurfaceDim;
    final int accent;
    private final float mDensity;

    PcModeUi(Context context) {
        this.context = context;
        mDensity = context.getResources().getDisplayMetrics().density;
        surface = context.getColor(android.R.color.system_neutral1_900);
        surfaceHigh = context.getColor(android.R.color.system_neutral1_800);
        onSurface = context.getColor(android.R.color.system_neutral1_50);
        onSurfaceDim = context.getColor(android.R.color.system_neutral2_300);
        accent = context.getColor(android.R.color.system_accent1_200);
    }

    int dp(float value) {
        return Math.round(value * mDensity);
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    /** Rounded background with an onSurface ripple. */
    Drawable pressable(int color, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(onSurface, 0x33)),
                round(color, radiusDp), round(Color.WHITE, radiusDp));
    }

    TextView text(CharSequence value, float sp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    ImageView glyph(int res, int tint) {
        ImageView view = new ImageView(context);
        view.setImageResource(res);
        view.setImageTintList(ColorStateList.valueOf(tint));
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return view;
    }
}
