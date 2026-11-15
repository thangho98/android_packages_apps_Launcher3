/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.android.launcher3.R;
import com.android.launcher3.util.PcModeUtils;

/**
 * Search and show-desktop buttons plus a divider, placed in the gap TaskbarView leaves after
 * Start in PC mode. Shares the icon row's visibility like the tray.
 */
final class PcModeTaskbarLeftControls extends LinearLayout {
    private final View mIcons;
    private final ViewTreeObserver.OnPreDrawListener mSyncVisibility;

    PcModeTaskbarLeftControls(TaskbarActivityContext context, View icons) {
        super(context);
        mIcons = icons;
        mSyncVisibility = () -> {
            setAlpha(mIcons.getAlpha());
            setTranslationY(mIcons.getTranslationY());
            setVisibility(mIcons.getVisibility());
            return true;
        };
        PcModeUi ui = new PcModeUi(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);

        addView(button(ui, R.drawable.ic_pc_search, R.string.pc_mode_search_button,
                v -> PcStartPanel.show(context.getControllers(), /* focusSearch= */ true)));
        addView(button(ui, R.drawable.ic_pc_home, R.string.pc_mode_show_desktop,
                v -> context.showPcModeDesktop()));

        View divider = new View(context);
        divider.setBackgroundColor(PcModeUi.withAlpha(ui.onSurfaceDim, 0x55));
        LayoutParams lp = new LayoutParams(1, ui.dp(22));
        lp.leftMargin = ui.dp(6);
        lp.rightMargin = ui.dp(6);
        addView(divider, lp);
    }

    private ImageView button(PcModeUi ui, int icon, int description, OnClickListener onClick) {
        ImageView button = ui.glyph(icon, ui.onSurface);
        int size = ui.dp(PcModeUtils.BAR_HEIGHT_DP);
        int padding = (size - ui.dp(20)) / 2; // 20dp glyph
        button.setPadding(padding, padding, padding, padding);
        button.setBackground(ui.pressable(Color.TRANSPARENT, 12));
        String text = getContext().getString(description);
        button.setContentDescription(text);
        button.setTooltipText(text);
        button.setOnClickListener(onClick);
        button.setLayoutParams(new LayoutParams(size, size));
        return button;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(mSyncVisibility);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mSyncVisibility);
        super.onDetachedFromWindow();
    }
}
