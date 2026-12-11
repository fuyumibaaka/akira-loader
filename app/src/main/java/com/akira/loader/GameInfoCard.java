package com.akira.loader;

import android.content.Context;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Game/package information card with dual install mode (Paks / puffer_temp) and install/installed states. */
public class GameInfoCard extends LinearLayout {
    public static final int MODE_PAKS = 0;
    public static final int MODE_PUFFER_TEMP = 1;

    public interface Actions {
        void onInstall(GameInfoCard card);
        void onUninstall(GameInfoCard card);
        void onPlay(GameInfoCard card);
        void onModeChanged(GameInfoCard card, int mode);
    }

    private final String gameTitleText;
    private final String packageNameText;
    private final String assetImageName;
    private RoundedImageView gameImage;
    private TextView gameName, versionValue, statusValue, packageValue;
    private TextView modePaksButton, modePufferButton;
    private TextView installButton, uninstallButton, playButton;
    private LinearLayout actionsRow;
    private ThemeManager.Palette palette;
    private final Actions actions;
    private boolean installed;
    private boolean downloadReady;
    private int selectedMode = MODE_PAKS;

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    public GameInfoCard(Context context, ThemeManager.Palette palette, String title, String packageName, String assetImageName, Actions actions) {
        super(context);
        this.palette = palette;
        this.gameTitleText = title;
        this.packageNameText = packageName;
        this.assetImageName = assetImageName;
        this.actions = actions;
        setOrientation(VERTICAL);
        setPadding(dp(16), dp(16), dp(16), dp(16));
        build();
        applyPalette(palette);
    }

    private void build() {
        LinearLayout details = new LinearLayout(getContext()); details.setOrientation(HORIZONTAL); details.setGravity(Gravity.CENTER_VERTICAL);
        addView(details, new LinearLayout.LayoutParams(-1, -2));
        gameImage = new RoundedImageView(getContext()); gameImage.setCornerRadius(dp(12)); gameImage.setBackgroundColor(0xFF343945);
        boolean loadedGameImage = false;
        if (assetImageName != null && assetImageName.length() > 0) {
            try {
                InputStream imageStream = getContext().getAssets().open(assetImageName);
                gameImage.setImageBitmap(BitmapFactory.decodeStream(imageStream));
                imageStream.close();
                loadedGameImage = true;
            } catch (Exception ignored) { }
        }
        if (!loadedGameImage) {
            int imageId = getResources().getIdentifier("logo", "drawable", getContext().getPackageName());
            if (imageId != 0) gameImage.setImageResource(imageId);
        }
        LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(dp(70), dp(70)); imageLp.rightMargin = dp(16); details.addView(gameImage, imageLp);
        LinearLayout textColumn = new LinearLayout(getContext()); textColumn.setOrientation(VERTICAL); textColumn.setGravity(Gravity.CENTER_VERTICAL);
        details.addView(textColumn, new LinearLayout.LayoutParams(0, -2, 1f));
        gameName = makeText(gameTitleText, 18, true); textColumn.addView(gameName);
        versionValue = makeText(Lang.t(getContext(), "Versi: V32.3", "Version: V32.3"), 13, false); addTopMargin(textColumn, versionValue, 4);
        statusValue = makeText(Lang.t(getContext(), "Status: Belum dipasang", "Status: Not installed"), 13, false); addTopMargin(textColumn, statusValue, 2);
        packageValue = makeText(Lang.t(getContext(), "Paket: ", "Package: ") + packageNameText, 13, false); addTopMargin(textColumn, packageValue, 2);

        LinearLayout modeRow = new LinearLayout(getContext());
        modeRow.setOrientation(HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams modeRowLp = new LinearLayout.LayoutParams(-1, dp(36));
        modeRowLp.topMargin = dp(12);
        addView(modeRow, modeRowLp);

        modePaksButton = makeButton("Mode 1: Paks", 11, true);
        LinearLayout.LayoutParams paksLp = new LinearLayout.LayoutParams(0, -1, 1f);
        paksLp.rightMargin = dp(8);
        modeRow.addView(modePaksButton, paksLp);

        modePufferButton = makeButton("Mode 2: puffer_temp", 11, true);
        modeRow.addView(modePufferButton, new LinearLayout.LayoutParams(0, -1, 1f));

        modePaksButton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { selectMode(MODE_PAKS, true); }
        });
        modePufferButton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { selectMode(MODE_PUFFER_TEMP, true); }
        });

        installButton = makeButton("INSTALL", 13, true);
        LinearLayout.LayoutParams installLp = new LinearLayout.LayoutParams(-1, dp(46)); installLp.topMargin = dp(12); addView(installButton, installLp);
        actionsRow = new LinearLayout(getContext()); actionsRow.setOrientation(HORIZONTAL); actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, dp(50)); rowLp.topMargin = dp(10); addView(actionsRow, rowLp);
        uninstallButton = makeButton("UNINSTALL AKIRA", 11, true);
        LinearLayout.LayoutParams uninstallLp = new LinearLayout.LayoutParams(0, -1, 1f); uninstallLp.rightMargin = dp(8); actionsRow.addView(uninstallButton, uninstallLp);
        playButton = makeButton("START GAME", 12, true); actionsRow.addView(playButton, new LinearLayout.LayoutParams(0, -1, 1f));

        installButton.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { if (actions != null) actions.onInstall(GameInfoCard.this); } });
        uninstallButton.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { if (actions != null) actions.onUninstall(GameInfoCard.this); } });
        playButton.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { if (actions != null) actions.onPlay(GameInfoCard.this); } });
        renderState();
    }

    private void selectMode(int mode, boolean notify) {
        selectedMode = mode == MODE_PUFFER_TEMP ? MODE_PUFFER_TEMP : MODE_PAKS;
        styleModeButtons();
        if (notify && actions != null) actions.onModeChanged(this, selectedMode);
    }

    private void styleModeButtons() {
        if (modePaksButton == null || modePufferButton == null || palette == null) return;
        styleSingleModeButton(modePaksButton, selectedMode == MODE_PAKS);
        styleSingleModeButton(modePufferButton, selectedMode == MODE_PUFFER_TEMP);
    }

    private void styleSingleModeButton(TextView button, boolean active) {
        if (active) {
            button.setTextColor(palette.onPrimary);
            button.setBackground(roundDrawable(palette.primary, dp(10)));
        } else if (palette.dark) {
            button.setTextColor(palette.secondaryText);
            button.setBackground(roundDrawable(Color.argb(14, 255, 255, 255), dp(10), dp(1), Color.argb(30, 255, 255, 255)));
        } else {
            button.setTextColor(palette.secondaryText);
            button.setBackground(roundDrawable(palette.raisedCard, dp(10), dp(1), palette.outline));
        }
    }

    private void renderState() {
        installButton.setVisibility(installed ? GONE : VISIBLE);
        actionsRow.setVisibility(installed ? VISIBLE : GONE);
        installButton.setText(downloadReady ? Lang.t(getContext(), "PASANG", "INSTALL") : "INSTALL");
        statusValue.setText(installed
            ? Lang.t(getContext(), "Status: Terpasang", "Status: Installed")
            : (downloadReady ? Lang.t(getContext(), "Status: Siap dipasang", "Status: Ready to install")
                : Lang.t(getContext(), "Status: Belum dipasang", "Status: Not installed")));
    }

    public String getGameTitle() { return gameTitleText; }
    public String getPackageName() { return packageNameText; }
    public int getSelectedMode() { return selectedMode; }
    public void setSelectedMode(int mode) { selectMode(mode, false); }
    public String getModeLabel() { return selectedMode == MODE_PUFFER_TEMP ? "Paks/puffer_temp" : "Paks"; }

    public String getTargetPath() {
        String base = "/storage/emulated/0/Android/data/" + packageNameText + "/files/UE4Game/ShadowTrackerExtra/ShadowTrackerExtra/Saved/Paks";
        return selectedMode == MODE_PUFFER_TEMP ? (base + "/puffer_temp") : base;
    }

    public void setDownloadReady(boolean ready) { downloadReady = ready; renderState(); }
    public void setInstalled(boolean value) { installed = value; if (value) downloadReady = false; renderState(); }
    public boolean isInstalled() { return installed; }

    private void addTopMargin(LinearLayout parent, TextView view, int marginDp) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(marginDp); parent.addView(view, lp); }
    private TextView makeText(String text, float size, boolean bold) { TextView view = new TextView(getContext()); view.setText(text); view.setTextSize(size); if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return view; }
    private TextView makeButton(String text, float size, boolean bold) { TextView view = makeText(text, size, bold); view.setGravity(Gravity.CENTER); view.setSingleLine(true); view.setPadding(dp(5), 0, dp(5), 0); view.setClickable(true); view.setFocusable(true); return view; }

    public void applyPalette(ThemeManager.Palette newPalette) {
        palette = newPalette; setBackground(glassDrawable(dp(16))); gameImage.setBackground(roundDrawable(palette.raisedCard, dp(12)));
        gameName.setTextColor(palette.text); versionValue.setTextColor(palette.secondaryText); statusValue.setTextColor(palette.secondaryText); packageValue.setTextColor(palette.secondaryText);
        if (palette.dark) {
            installButton.setTextColor(Color.WHITE);
            installButton.setBackground(roundDrawable(Color.argb(26, 255, 255, 255), dp(12), dp(1), Color.argb(51, 255, 255, 255)));
        } else {
            installButton.setTextColor(palette.onPrimary);
            installButton.setBackground(roundDrawable(palette.primary, dp(12), dp(1), palette.primary));
        }
        uninstallButton.setTextColor(palette.error); uninstallButton.setBackground(roundDrawable(palette.dark ? Color.argb(38, 229, 57, 53) : Color.argb(22, 179, 38, 30), dp(12), dp(1), palette.dark ? Color.argb(77, 229, 57, 53) : palette.error));
        playButton.setTextColor(palette.onPrimary); playButton.setBackground(roundDrawable(palette.primary, dp(12)));
        styleModeButtons();
    }

    private GradientDrawable glassDrawable(float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(palette.dark ? Color.argb(13, 255, 255, 255) : Color.argb(220, 255, 255, 255));
        shape.setCornerRadius(radius);
        shape.setStroke(dp(1), palette.dark ? Color.argb(20, 255, 255, 255) : palette.outline);
        return shape;
    }
    private GradientDrawable roundDrawable(int color, float radius) { return roundDrawable(color, radius, 0, Color.TRANSPARENT); }
    private GradientDrawable roundDrawable(int color, float radius, int stroke, int strokeColor) { GradientDrawable shape = new GradientDrawable(); shape.setShape(GradientDrawable.RECTANGLE); shape.setColor(color); shape.setCornerRadius(radius); if (stroke > 0) shape.setStroke(stroke, strokeColor); return shape; }
}
