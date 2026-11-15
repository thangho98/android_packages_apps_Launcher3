/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.taskbar;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.R;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.taskbar.overlay.TaskbarOverlayContext;
import com.android.launcher3.util.PcModeUtils;
import com.android.launcher3.views.BaseDragLayer;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Compact PC mode Start panel: search, separate pins and an A-Z list. It is a floating view in
 * the taskbar overlay window, docked to the bottom-left corner directly above the 44dp bar.
 */
public final class PcStartPanel extends AbstractFloatingView {
    private static final int MAX_WIDTH_DP = 380;
    private static final int MAX_HEIGHT_DP = 460;
    private static final int MIN_HEIGHT_DP = 200;
    private static final float MAX_WIDTH_FRACTION = 0.45f;
    private static final float MAX_HEIGHT_FRACTION = 0.85f;
    private static final int COLUMNS = 4;

    private final TaskbarOverlayContext mOverlay;
    private final TaskbarControllers mControllers;
    private final PcModeUi mUi;
    private final List<Entry> mApps;
    private final EditText mSearch;
    private final ScrollView mScroll;
    private final LinearLayout mContent;
    private boolean mShowAll;
    private boolean mShowImeOnFocus;
    private int mBaseHeight;
    private int mScreenHeight;
    private int mStatusBar;
    private final ViewTreeObserver.OnGlobalLayoutListener mFollowIme = this::followIme;

    /** An app row; model icons are used when available, otherwise the activity icon. */
    private static final class Entry {
        final AppInfo info;
        final String label;
        final String folded;
        final LauncherActivityInfo activity;

        Entry(AppInfo info, String label, LauncherActivityInfo activity) {
            this.info = info;
            this.label = label;
            this.folded = fold(label);
            this.activity = activity;
        }
    }

    /**
     * Opens Start (never toggles it closed, as in 0.7.7). With {@code focusSearch}, the search
     * field is focused and the keyboard is shown.
     */
    public static void show(TaskbarControllers controllers, boolean focusSearch) {
        controllers.keyboardQuickSwitchController.closeQuickSwitchView();
        controllers.taskbarPopupController.maybeCloseMultiInstanceMenu();
        TaskbarOverlayContext overlay = controllers.taskbarOverlayController.requestWindow();
        AbstractFloatingView open = getOpenView(overlay, TYPE_TASKBAR_ALL_APPS);
        PcStartPanel panel;
        if (open instanceof PcStartPanel existing) {
            panel = existing;
        } else {
            if (open != null) open.close(false);
            panel = new PcStartPanel(overlay, controllers);
            panel.attach();
        }
        if (focusSearch) panel.focusSearch();
    }

    private PcStartPanel(TaskbarOverlayContext overlay, TaskbarControllers controllers) {
        super(overlay, null);
        mOverlay = overlay;
        mControllers = controllers;
        mUi = new PcModeUi(overlay);
        mApps = loadApps();

        setOrientation(VERTICAL);
        setBackgroundColor(mUi.surface);
        // Take initial window focus ourselves so the search field (and IME) only activates on
        // request or tap.
        setFocusable(true);
        setFocusableInTouchMode(true);

        LinearLayout top = new LinearLayout(overlay);
        top.setPadding(mUi.dp(10), mUi.dp(10), mUi.dp(10), mUi.dp(4));
        mSearch = new EditText(overlay);
        mSearch.setHint(R.string.pc_mode_search_hint);
        mSearch.setSingleLine(true);
        mSearch.setTextSize(14);
        mSearch.setTextColor(mUi.onSurface);
        mSearch.setHintTextColor(mUi.onSurfaceDim);
        mSearch.setBackground(mUi.round(mUi.surfaceHigh, 18));
        mSearch.setPadding(mUi.dp(12), mUi.dp(7), mUi.dp(12), mUi.dp(7));
        Drawable searchIcon = overlay.getDrawable(R.drawable.ic_pc_search).mutate();
        searchIcon.setTint(mUi.onSurfaceDim);
        searchIcon.setBounds(0, 0, mUi.dp(18), mUi.dp(18));
        mSearch.setCompoundDrawablesRelative(searchIcon, null, null, null);
        mSearch.setCompoundDrawablePadding(mUi.dp(8));
        // Landscape IMEs otherwise switch to fullscreen extract mode and hide the panel.
        mSearch.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                fill();
            }
        });
        mSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                // Hardware Enter reaches us for DOWN and UP; act once, on the first DOWN.
                if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0) {
                    return true;
                }
            } else if (actionId != EditorInfo.IME_ACTION_GO) {
                return false;
            }
            if (!query().isEmpty()) {
                List<Entry> matches = matches(query());
                if (!matches.isEmpty()) launch(matches.get(0));
            }
            return true;
        });
        top.addView(mSearch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        addView(top, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        mScroll = new ScrollView(overlay);
        mContent = new LinearLayout(overlay);
        mContent.setOrientation(VERTICAL);
        mContent.setPadding(mUi.dp(6), 0, mUi.dp(6), mUi.dp(6));
        mScroll.addView(mContent, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        addView(mScroll, new LayoutParams(MATCH_PARENT, 0, 1f));

        View line = new View(overlay);
        line.setBackgroundColor(PcModeUi.withAlpha(mUi.onSurfaceDim, 0x33));
        addView(line, new LayoutParams(MATCH_PARENT, 1));
        LinearLayout footer = new LinearLayout(overlay);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.setPadding(mUi.dp(8), mUi.dp(4), mUi.dp(8), mUi.dp(4));
        ImageView power = mUi.glyph(R.drawable.ic_pc_mode_exit, mUi.onSurface);
        int inset = mUi.dp(9);
        power.setPadding(mUi.dp(11), inset, mUi.dp(11), inset); // 18dp glyph in 40x36dp
        power.setBackground(mUi.pressable(Color.TRANSPARENT, 12));
        String exit = overlay.getString(R.string.pc_mode_exit);
        power.setContentDescription(exit);
        power.setTooltipText(exit);
        power.setOnClickListener(v -> {
            close(false);
            Settings.Global.putInt(mOverlay.getContentResolver(), PcModeUtils.SETTING, 0);
        });
        footer.addView(power, new LinearLayout.LayoutParams(mUi.dp(40), mUi.dp(36)));
        addView(footer, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        fill();
    }

    private void attach() {
        WindowMetrics metrics =
                mOverlay.getSystemService(WindowManager.class).getCurrentWindowMetrics();
        Rect bounds = metrics.getBounds();
        int statusBar = metrics.getWindowInsets().getInsets(WindowInsets.Type.statusBars()).top;
        int bar = mUi.dp(PcModeUtils.BAR_HEIGHT_DP);
        int width = Math.min(mUi.dp(MAX_WIDTH_DP),
                Math.round(bounds.width() * MAX_WIDTH_FRACTION));
        int height = Math.min(mUi.dp(MAX_HEIGHT_DP),
                Math.round((bounds.height() - statusBar - bar) * MAX_HEIGHT_FRACTION));
        BaseDragLayer.LayoutParams lp = new BaseDragLayer.LayoutParams(width, height);
        lp.gravity = Gravity.BOTTOM | Gravity.LEFT;
        lp.bottomMargin = bar;
        lp.ignoreInsets = true;
        mBaseHeight = height;
        mScreenHeight = bounds.height();
        mStatusBar = statusBar;
        mIsOpen = true;
        mOverlay.getDragLayer().addView(this, lp);
        // Sit above the keyboard instead of under it (the search results would be hidden).
        getViewTreeObserver().addOnGlobalLayoutListener(mFollowIme);
        requestFocus();
    }

    private void followIme() {
        WindowInsets insets = getRootWindowInsets();
        if (insets == null || !(getLayoutParams() instanceof BaseDragLayer.LayoutParams lp)) {
            return;
        }
        int bottom = Math.max(mUi.dp(PcModeUtils.BAR_HEIGHT_DP),
                insets.getInsets(WindowInsets.Type.ime()).bottom);
        int height = Math.max(mUi.dp(MIN_HEIGHT_DP),
                Math.min(mBaseHeight, mScreenHeight - mStatusBar - bottom));
        if (lp.bottomMargin != bottom || lp.height != height) {
            lp.bottomMargin = bottom;
            lp.height = height;
            setLayoutParams(lp);
        }
    }

    private List<Entry> loadApps() {
        List<Entry> apps = new ArrayList<>();
        AppInfo[] model = mControllers.taskbarActivityContext.getActivityComponent()
                .getAppsStore().getApps();
        if (model.length > 0) {
            for (AppInfo info : model) {
                if (info.componentName == null || info.title == null) continue;
                apps.add(new Entry(info, info.title.toString(), null));
            }
        } else {
            // Apps not bound yet; query the system.
            LauncherApps launcherApps = mOverlay.getSystemService(LauncherApps.class);
            for (LauncherActivityInfo activity
                    : launcherApps.getActivityList(null, Process.myUserHandle())) {
                if (activity.getComponentName().getPackageName()
                        .equals(mOverlay.getPackageName())) {
                    continue;
                }
                AppInfo info = new AppInfo(mOverlay, activity, activity.getUser());
                info.title = activity.getLabel();
                apps.add(new Entry(info, info.title.toString(), activity));
            }
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        return apps;
    }

    private String query() {
        return mSearch.getText().toString().trim();
    }

    void focusSearch() {
        mSearch.requestFocus();
        if (hasWindowFocus()) {
            showIme();
        } else {
            mShowImeOnFocus = true;
        }
    }

    private void showIme() {
        mShowImeOnFocus = false;
        mOverlay.getSystemService(InputMethodManager.class).showSoftInput(mSearch, 0);
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && mShowImeOnFocus) showIme();
    }

    private void setShowAll(boolean showAll) {
        mShowAll = showAll;
        fill();
    }

    private void fill() {
        mContent.removeAllViews();
        mScroll.scrollTo(0, 0);
        String query = query();
        if (!query.isEmpty()) {
            List<Entry> matches = matches(query);
            TextView title = mUi.text(mOverlay.getString(matches.isEmpty()
                    ? R.string.pc_mode_no_results : R.string.pc_mode_results), 12, mUi.accent);
            title.setPadding(mUi.dp(8), mUi.dp(8), 0, mUi.dp(4));
            mContent.addView(title);
            grid(matches);
        } else if (mShowAll) {
            mContent.addView(header(R.string.pc_mode_all_apps, R.string.pc_mode_back_button,
                    R.string.pc_mode_back_button_desc, () -> setShowAll(false)));
            alphabetical();
        } else {
            mContent.addView(header(R.string.pc_mode_pinned, R.string.pc_mode_all_button,
                    R.string.pc_mode_all_button_desc, () -> setShowAll(true)));
            List<Entry> pinned = pinned();
            if (pinned.isEmpty()) {
                TextView hint = mUi.text(mOverlay.getString(R.string.pc_mode_pinned_empty), 12,
                        mUi.onSurfaceDim);
                hint.setPadding(mUi.dp(10), 0, 0, mUi.dp(6));
                mContent.addView(hint);
            } else {
                grid(pinned);
            }
        }
    }

    private List<Entry> pinned() {
        List<Entry> pinned = new ArrayList<>();
        for (ComponentName cn : PcModePins.get(mOverlay)) {
            for (Entry entry : mApps) {
                if (cn.equals(entry.info.componentName)) {
                    pinned.add(entry);
                    break;
                }
            }
        }
        return pinned;
    }

    private View header(int title, int action, int description, Runnable onClick) {
        LinearLayout row = new LinearLayout(mOverlay);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(mUi.dp(10), mUi.dp(8), mUi.dp(6), mUi.dp(6));
        TextView label = mUi.text(mOverlay.getString(title), 13, mUi.onSurface);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(label, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
        TextView button = mUi.text(mOverlay.getString(action), 12, mUi.onSurface);
        button.setPadding(mUi.dp(10), mUi.dp(4), mUi.dp(10), mUi.dp(4));
        button.setBackground(mUi.pressable(mUi.surfaceHigh, 8));
        String desc = mOverlay.getString(description);
        button.setContentDescription(desc);
        button.setTooltipText(desc);
        button.setOnClickListener(v -> onClick.run());
        row.addView(button);
        return row;
    }

    private void grid(List<Entry> entries) {
        LinearLayout row = null;
        for (int i = 0; i < entries.size(); i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(mOverlay);
                mContent.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            }
            row.addView(tile(entries.get(i)), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
        }
        for (int k = entries.size() % COLUMNS; row != null && k != 0 && k < COLUMNS; k++) {
            // Keep the columns aligned on the last row.
            row.addView(new View(mOverlay), new LinearLayout.LayoutParams(0, 1, 1f));
        }
    }

    private View tile(Entry entry) {
        LinearLayout cell = new LinearLayout(mOverlay);
        cell.setOrientation(VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(mUi.dp(2), mUi.dp(6), mUi.dp(2), mUi.dp(4));
        cell.setBackground(mUi.pressable(Color.TRANSPARENT, 14));
        cell.addView(icon(entry), new LinearLayout.LayoutParams(mUi.dp(36), mUi.dp(36)));
        TextView label = mUi.text(entry.label, 11, mUi.onSurface);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(0, mUi.dp(4), 0, 0);
        cell.addView(label, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        bind(cell, entry);
        return cell;
    }

    private void alphabetical() {
        List<Entry> sorted = new ArrayList<>(mApps);
        sorted.sort((a, b) -> a.folded.compareTo(b.folded));
        String last = null;
        for (Entry entry : sorted) {
            char first = entry.folded.isEmpty()
                    ? '#' : Character.toUpperCase(entry.folded.charAt(0));
            String letter = Character.isLetter(first) ? String.valueOf(first) : "#";
            if (!letter.equals(last)) {
                last = letter;
                TextView heading = mUi.text(letter, 12, mUi.accent);
                heading.setPadding(mUi.dp(12), mUi.dp(8), 0, mUi.dp(2));
                mContent.addView(heading);
            }
            LinearLayout row = new LinearLayout(mOverlay);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(mUi.dp(10), mUi.dp(5), mUi.dp(10), mUi.dp(5));
            row.setBackground(mUi.pressable(Color.TRANSPARENT, 8));
            row.addView(icon(entry), new LinearLayout.LayoutParams(mUi.dp(26), mUi.dp(26)));
            TextView label = mUi.text(entry.label, 13, mUi.onSurface);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(mUi.dp(12), 0, 0, 0);
            row.addView(label, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
            bind(row, entry);
            mContent.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
    }

    private ImageView icon(Entry entry) {
        ImageView view = new ImageView(mOverlay);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (entry.activity != null || entry.info.bitmap.isLowRes()) {
            LauncherActivityInfo activity = entry.activity;
            if (activity == null) {
                activity = mOverlay.getSystemService(LauncherApps.class).resolveActivity(
                        entry.info.getIntent(), entry.info.user);
            }
            if (activity != null) view.setImageDrawable(activity.getBadgedIcon(0));
        } else {
            view.setImageDrawable(entry.info.newIcon(mOverlay));
        }
        return view;
    }

    /** Tap opens the app as a window; long-press pins or unpins it. */
    private void bind(View view, Entry entry) {
        boolean pinned = PcModePins.contains(mOverlay, entry.info.componentName);
        view.setContentDescription(entry.label);
        view.setTooltipText(mOverlay.getString(pinned
                ? R.string.pc_mode_tile_unpin_hint : R.string.pc_mode_tile_pin_hint, entry.label));
        view.setOnClickListener(v -> launch(entry));
        view.setOnLongClickListener(v -> {
            boolean nowPinned = PcModePins.toggle(mOverlay, entry.info.componentName);
            Toast.makeText(mOverlay, mOverlay.getString(nowPinned
                    ? R.string.pc_mode_pinned_toast : R.string.pc_mode_unpinned_toast,
                    entry.label), Toast.LENGTH_SHORT).show();
            fill();
            return true;
        });
    }

    private void launch(Entry entry) {
        close(false);
        mControllers.taskbarActivityContext.startPcModeApp(entry.info);
    }

    private List<Entry> matches(String query) {
        String folded = fold(query);
        List<Entry> matches = new ArrayList<>();
        for (Entry entry : mApps) {
            // "dong ho" finds "Đồng hồ"; "clock" finds com.android.deskclock.
            if (entry.folded.contains(folded)
                    || entry.info.componentName.getPackageName().contains(folded)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    /** Lowercase without diacritics; đ becomes d. */
    static String fold(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        OnBackInvokedDispatcher dispatcher = findOnBackInvokedDispatcher();
        if (dispatcher != null) {
            dispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        OnBackInvokedDispatcher dispatcher = findOnBackInvokedDispatcher();
        if (dispatcher != null) {
            dispatcher.unregisterOnBackInvokedCallback(this);
        }
        getViewTreeObserver().removeOnGlobalLayoutListener(mFollowIme);
        super.onDetachedFromWindow();
    }

    @Override
    public void onBackInvoked() {
        if (mShowAll) {
            setShowAll(false);
        } else {
            close(true);
        }
    }

    @Override
    protected void handleClose(boolean animate) {
        if (!mIsOpen) return;
        // Mark closed before removal so the overlay window can be released.
        mIsOpen = false;
        mOverlay.getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(mSearch.getWindowToken(), 0);
        mOverlay.getDragLayer().removeView(this);
    }

    @Override
    protected boolean isOfType(int type) {
        return (type & TYPE_TASKBAR_ALL_APPS) != 0;
    }

    @Override
    public boolean canInterceptEventsInSystemGestureRegion() {
        return true;
    }

    @Override
    public boolean onControllerInterceptTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN
                && !mOverlay.getDragLayer().isEventOverView(this, ev)) {
            close(true);
            return true;
        }
        return false;
    }
}
