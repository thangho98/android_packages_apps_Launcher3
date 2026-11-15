/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import android.content.ComponentName;
import android.view.View;
import android.widget.Toast;

import com.android.launcher3.R;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.popup.SystemShortcut;

/** Pins or unpins an app in the separate PC mode pin list (never the Home hotseat). */
final class PcModePinShortcut extends SystemShortcut<BaseTaskbarContext> {
    private final ComponentName mComponent;

    PcModePinShortcut(BaseTaskbarContext target, ItemInfo itemInfo, View originalView) {
        this(target, itemInfo, originalView, itemInfo.getTargetComponent(),
                PcModePins.contains(target, itemInfo.getTargetComponent()));
    }

    private PcModePinShortcut(BaseTaskbarContext target, ItemInfo itemInfo, View originalView,
            ComponentName component, boolean pinned) {
        super(pinned ? R.drawable.ic_unpin : R.drawable.ic_pin,
                pinned ? R.string.pc_mode_unpin : R.string.pc_mode_pin,
                target, itemInfo, originalView);
        mComponent = component;
    }

    @Override
    public void onClick(View view) {
        dismissTaskMenuView();
        boolean pinned = PcModePins.toggle(mTarget, mComponent);
        CharSequence title = mItemInfo.title != null ? mItemInfo.title : "";
        Toast.makeText(mTarget, mTarget.getString(pinned
                ? R.string.pc_mode_pinned_toast : R.string.pc_mode_unpinned_toast, title),
                Toast.LENGTH_SHORT).show();
    }
}
