package app.tapshade;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for building screens. */
final class Ui {
    private Ui() {}

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static int color(Context c, int id) { return c.getColor(id); }

    static GradientDrawable shape(Context c, int colorId, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color(c, colorId));
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    private static Drawable ripple(Context c, Drawable base) {
        int tint = (color(c, R.color.accent) & 0x00FFFFFF) | 0x33000000;
        return new RippleDrawable(ColorStateList.valueOf(tint), base, shape(c, R.color.ink, 14));
    }

    static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    static TextView text(Context c, String value, int sp, int colorId) {
        TextView v = new TextView(c);
        v.setText(value);
        v.setTextSize(sp);
        v.setTextColor(color(c, colorId));
        return v;
    }

    static TextView bold(TextView v) {
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    /** A titled white panel added to parent; returns the panel to fill. */
    static LinearLayout card(LinearLayout parent, String title) {
        Context c = parent.getContext();
        LinearLayout card = column(c);
        card.setBackground(shape(c, R.color.card, 20));
        int p = dp(c, 16);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(c, 12);
        parent.addView(card, lp);
        TextView heading = bold(text(c, title, 16, R.color.ink));
        heading.setAccessibilityHeading(true);
        heading.setPadding(0, 0, 0, dp(c, 8));
        card.addView(heading);
        return card;
    }

    static View actionRow(Context c, Action action, boolean selected, Runnable onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(c, 12);
        row.setPadding(p, p, p, p);
        row.setMinimumHeight(dp(c, 64));
        row.setBackground(ripple(c, shape(c, selected ? R.color.selected : R.color.card, 14)));
        row.setSelected(selected);

        ImageView icon = new ImageView(c);
        icon.setImageResource(action.icon);
        icon.setColorFilter(color(c, selected ? R.color.on_accent : R.color.accent));
        icon.setBackground(shape(c, selected ? R.color.accent : R.color.selected, 20));
        int ip = dp(c, 9);
        icon.setPadding(ip, ip, ip, ip);
        row.addView(icon, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)));

        LinearLayout words = column(c);
        words.addView(bold(text(c, action.title, 16, R.color.ink)));
        words.addView(text(c, action.detail, 13, R.color.muted));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginStart(dp(c, 12));
        row.addView(words, lp);
        if (selected) row.addView(bold(text(c, "✓", 18, R.color.accent)));
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    static TextView button(Context c, String label, boolean primary, Runnable onClick) {
        TextView v = bold(text(c, label, 15, primary ? R.color.on_accent : R.color.accent));
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(c, 48));
        v.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        v.setBackground(ripple(c, shape(c, primary ? R.color.accent : R.color.selected, 14)));
        v.setOnClickListener(x -> onClick.run());
        return v;
    }

    interface Pick { void pick(int value); }

    /** Equal-width choices; the chosen one is filled. */
    static LinearLayout chips(Context c, int[] values, int chosen, String suffix, String zero, Pick pick) {
        LinearLayout row = new LinearLayout(c);
        for (int value : values) {
            TextView chip = button(c, value == 0 ? zero : value + suffix, value == chosen, () -> pick.pick(value));
            chip.setTextSize(13);
            chip.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMarginEnd(dp(c, 6));
            row.addView(chip, lp);
        }
        return row;
    }

    static void gap(ViewGroup parent, int height) {
        parent.addView(new View(parent.getContext()), new LinearLayout.LayoutParams(1, dp(parent.getContext(), height)));
    }
}
