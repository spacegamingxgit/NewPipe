package org.schabi.newpipe.youfreetube;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;

import org.schabi.newpipe.R;
import org.schabi.newpipe.util.NavigationHelper;
import org.schabi.newpipe.util.ThemeHelper;

/** Floating navigation bar that slides away while the player is expanded. */
public final class BottomBar extends FrameLayout {
    private static final int BLUE = 0xff039be5;

    public BottomBar(final Context context, final AttributeSet attrs) {
        super(context, attrs);
    }

    public void setup(final AppCompatActivity activity, final View playerSheet) {
        final int background = ThemeHelper.resolveColorFromAttr(activity,
                android.R.attr.windowBackground);
        setBackgroundColor(background);

        final LinearLayout pill = new LinearLayout(activity);
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(31));
        shape.setStroke(dp(1), 0x33039be5);
        pill.setBackground(shape);
        pill.setElevation(dp(8));
        final LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, dp(62));
        params.setMargins(dp(12), dp(8), dp(12), dp(10));
        addView(pill, params);

        final FragmentManager fm = activity.getSupportFragmentManager();
        add(pill, "Home", R.drawable.ic_home, () -> NavigationHelper.gotoMainFragment(fm));
        add(pill, "Subs", R.drawable.ic_tv, () -> {
            NavigationHelper.gotoMainFragment(fm);
            NavigationHelper.openSubscriptionFragment(fm);
        });
        add(pill, "Music", R.drawable.ic_headset,
                () -> activity.startActivity(new Intent(activity, MusicActivity.class)));
        add(pill, "Saved", R.drawable.ic_file_download,
                () -> NavigationHelper.openDownloads(activity));
        add(pill, "Library", R.drawable.ic_bookmark, () -> {
            NavigationHelper.gotoMainFragment(fm);
            NavigationHelper.openBookmarksFragment(fm);
        });
        add(pill, "Tools", R.drawable.ic_settings,
                () -> activity.startActivity(new Intent(activity, ToolsActivity.class)));

        BottomSheetBehavior.from(playerSheet).addBottomSheetCallback(
                new BottomSheetBehavior.BottomSheetCallback() {
                    @Override
                    public void onStateChanged(@NonNull final View sheet, final int state) {
                        if (state == BottomSheetBehavior.STATE_EXPANDED) {
                            setVisibility(GONE);
                        } else if (state == BottomSheetBehavior.STATE_COLLAPSED
                                || state == BottomSheetBehavior.STATE_HIDDEN) {
                            setVisibility(VISIBLE);
                            setTranslationY(0);
                        }
                    }

                    @Override
                    public void onSlide(@NonNull final View sheet, final float offset) {
                        setVisibility(offset >= 1 ? GONE : VISIBLE);
                        setTranslationY(Math.max(0, Math.min(1, offset)) * getHeight());
                    }
                });
        if (BottomSheetBehavior.from(playerSheet).getState()
                == BottomSheetBehavior.STATE_EXPANDED) {
            setVisibility(GONE);
        }
    }

    private void add(final LinearLayout pill, final String label, final int icon,
                     final Runnable action) {
        final TextView item = new TextView(getContext());
        item.setText(label);
        item.setTextSize(11);
        item.setTextColor(BLUE);
        item.setGravity(Gravity.CENTER);
        item.setPadding(0, dp(8), 0, dp(4));
        item.setCompoundDrawablesRelativeWithIntrinsicBounds(null,
                AppCompatResources.getDrawable(getContext(), icon), null, null);
        TextViewCompat.setCompoundDrawableTintList(item, ColorStateList.valueOf(BLUE));
        item.setFocusable(true);
        item.setOnClickListener(v -> action.run());
        pill.addView(item, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }

    private int dp(final int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
