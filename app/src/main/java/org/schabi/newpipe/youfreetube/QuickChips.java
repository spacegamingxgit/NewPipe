package org.schabi.newpipe.youfreetube;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import org.schabi.newpipe.util.NavigationHelper;
import org.schabi.newpipe.util.ServiceHelper;

/** One-tap searches shown at the top of Home. */
public final class QuickChips extends HorizontalScrollView {
    public QuickChips(final Context context, final AttributeSet attrs) {
        super(context, attrs);
        setHorizontalScrollBarEnabled(false);
        final LinearLayout row = new LinearLayout(context);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        addView(row);
        add(row, "\u266B Music", "new music");
        add(row, "Shorts", "#shorts");
        add(row, "Gaming", "gaming");
        add(row, "News", "news today");
        add(row, "Learning", "tutorial");
        add(row, "Cooking", "easy recipes");
        add(row, "Sports", "sports highlights");
    }

    private void add(final LinearLayout row, final String label, final String query) {
        final TextView chip = new TextView(getContext());
        chip.setText(label);
        chip.setTextSize(14);
        chip.setTextColor(0xffffffff);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(16), dp(8), dp(16), dp(8));
        final GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[] {0xff29b6f6, 0xff0278d4});
        shape.setCornerRadius(dp(20));
        chip.setBackground(shape);
        chip.setFocusable(true);
        chip.setOnClickListener(v -> {
            final FragmentActivity activity = (FragmentActivity) getActivity();
            if (activity != null) {
                NavigationHelper.openSearchFragment(activity.getSupportFragmentManager(),
                        ServiceHelper.getSelectedServiceId(activity), query);
            }
        });
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(chip, params);
    }

    private android.app.Activity getActivity() {
        Context context = getContext();
        while (context instanceof android.content.ContextWrapper) {
            if (context instanceof android.app.Activity) {
                return (android.app.Activity) context;
            }
            context = ((android.content.ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    private int dp(final int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
