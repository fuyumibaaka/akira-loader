package com.akira.loader;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Simple credits screen opened from the Emeği Geçenler dashboard card. */
public class ContributorsActivity extends Activity {
    private ThemeManager.Palette palette;
    private LinearLayout root;
    private TextView title;
    private LinearLayout profileCard;
    private RoundedImageView profileImage;
    private TextView initials;
    private GoldNameView contributorName;
    private TextView subtitle;

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        palette = ThemeManager.get(this);
        ThemeManager.applySystemBars(this, palette);
        build();
        applyPalette();
    }

    @Override protected void onResume() {
        super.onResume();
        if (root != null) applyPalette();
    }

    private void build() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(14), 0, dp(16), 0);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(56)));
        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(36);
        back.setGravity(Gravity.CENTER);
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(42), -1));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { finish(); }
        });
        title = new TextView(this);
        title.setText(Lang.t(this, "Kontributor", "Contributors"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        profileCard = new LinearLayout(this);
        profileCard.setOrientation(LinearLayout.HORIZONTAL);
        profileCard.setGravity(Gravity.CENTER_VERTICAL);
        profileCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.setMargins(dp(16), dp(14), dp(16), 0);
        root.addView(profileCard, cardLp);

        FrameLayout avatarFrame = new FrameLayout(this);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(dp(58), dp(58));
        avatarLp.rightMargin = dp(16);
        profileCard.addView(avatarFrame, avatarLp);

        initials = new TextView(this);
        initials.setText("AK");
        initials.setTextSize(17);
        initials.setTypeface(null, android.graphics.Typeface.BOLD);
        initials.setGravity(Gravity.CENTER);
        avatarFrame.addView(initials, new FrameLayout.LayoutParams(-1, -1));

        profileImage = new RoundedImageView(this);
        profileImage.setCornerRadius(dp(40));
        int profileId = getResources().getIdentifier("patron_pubg_beysa", "drawable", getPackageName());
        if (profileId != 0) {
            profileImage.setImageResource(profileId);
            avatarFrame.addView(profileImage, new FrameLayout.LayoutParams(-1, -1));
        }

        LinearLayout textColumn = new LinearLayout(this);
        textColumn.setOrientation(LinearLayout.VERTICAL);
        profileCard.addView(textColumn, new LinearLayout.LayoutParams(0, -2, 1f));
        contributorName = new GoldNameView(this);
        contributorName.setText("Akira Loader");
        contributorName.setTextSize(18);
        contributorName.setTypeface(null, android.graphics.Typeface.BOLD);
        textColumn.addView(contributorName, new LinearLayout.LayoutParams(-1, -2));
        subtitle = new TextView(this);
        subtitle.setText(Lang.t(this, "Kontributor", "Contributor"));
        subtitle.setTextSize(13);
        textColumn.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));

        BottomNavigationBar.attach(this, root, 0, palette);
        setContentView(root);
    }

    private void applyPalette() {
        palette = ThemeManager.get(this);
        root.setBackground(ThemeManager.createScreenBackground(this, palette));
        title.setTextColor(palette.text);
        profileCard.setBackground(roundDrawable(palette.card, dp(20)));
        initials.setTextColor(palette.primary);
        initials.setBackground(roundDrawable(palette.raisedCard, dp(40)));
        subtitle.setTextColor(palette.secondaryText);
        ThemeManager.applySystemBars(this, palette);
        BottomNavigationBar.update(root, 0, palette);
    }

    private android.graphics.drawable.GradientDrawable roundDrawable(int color, float radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }
}
