package com.akira.loader;
//PatronPubgBeysa 
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Environment;
import rikka.shizuku.Shizuku;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.MenuItem;
import android.view.View;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;

/** Instance details screen. The complete layout is built in Java (no activity XML inflation). */
public class MainActivity extends Activity {
    private static final String[] ACCENT_NAMES = {"Vine", "Ocean", "Teal", "Violet", "Rose", "Sunset", "Gold", "Ocean Glass"};
    private static final String[] ACCENT_KEYS = {"VINE", "OCEAN", "TEAL", "VIOLET", "ROSE", "SUNSET", "GOLD", "OCEAN_GLASS"};

    private SharedPreferences preferences;
    private LinearLayout rootLayout;
    private LinearLayout toolbar;
    private LinearLayout infoCard;
    private LinearLayout snapshotsCard;
    private TextView toolbarTitle;
    private TextView backButton;
    private TextView instanceName;
    private TextView instanceStatus;
    private TextView snapshotsTitle;
    private TextView snapshotHint;
    private TextView snapshotsEmpty;
    private TextView startButton;
    private TextView settingsButton;
    private TextView deleteButton;
    private TextView createSnapshotButton;
    private TextView moreButton;
    private RoundedImageView statusIndicator;
    private TextView[] labels = new TextView[5];
    private TextView[] values = new TextView[5];
    private static final String OBB_DIR = "/storage/emulated/0/Android/obb/com.akira.loader/Akira";
    private static final String MANIFEST_PATH = OBB_DIR + "/LuaSafe.sum";
    private IPrivilegedFileService privileged;
    private Shizuku.UserServiceArgs infoServiceArgs;
    private String currentLog = "-";
    private String infoZipPath = "";
    private final ServiceConnection infoConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) { privileged = IPrivilegedFileService.Stub.asInterface(binder); loadLuaSafeInfo(); }
        @Override public void onServiceDisconnected(ComponentName name) { privileged = null; }
    };
    private boolean darkTheme;
    private boolean amoledTheme;
    private ThemeManager.Palette palette;
    private String activeLang;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeLang = Lang.get(this);
        palette = ThemeManager.get(this);
        ThemeManager.applySystemBars(this, palette);
        preferences = getSharedPreferences(ThemeManager.PREFS, MODE_PRIVATE);
        buildLayout();
        bindInfoService();
        loadLuaSafeInfo();
        applyAppearance();
        bindActions();
        if (getIntent().getBooleanExtra("open_appearance", false)) {
            rootLayout.post(new Runnable() { @Override public void run() { showAppearanceDialog(); } });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (activeLang != null && !activeLang.equals(Lang.get(this))) {
            recreate();
            return;
        }
        if (rootLayout != null) { applyAppearance(); if (privileged == null) bindInfoService(); else loadLuaSafeInfo(); }
    }

    @Override protected void onDestroy() {
        if (infoServiceArgs != null) { try { Shizuku.unbindUserService(infoServiceArgs, infoConnection, true); } catch (Throwable ignored) { } }
        super.onDestroy();
    }

    private void buildLayout() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);

        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(14), 0, dp(12), 0);
        rootLayout.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(58)));

        backButton = makeText("‹", 38, false);
        backButton.setGravity(Gravity.CENTER);
        toolbar.addView(backButton, new LinearLayout.LayoutParams(dp(42), -1));

        toolbarTitle = makeText("NLB", 21, true);
        toolbarTitle.setSingleLine(true);
        toolbarTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, -2, 1f);
        toolbar.addView(toolbarTitle, titleLp);

        moreButton = makeText("⋮", 27, false);
        moreButton.setGravity(Gravity.CENTER);
        toolbar.addView(moreButton, new LinearLayout.LayoutParams(dp(42), -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        rootLayout.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(20), dp(16), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        LinearLayout identityRow = new LinearLayout(this);
        identityRow.setOrientation(LinearLayout.HORIZONTAL);
        identityRow.setGravity(Gravity.CENTER_VERTICAL);
        identityRow.setPadding(dp(8), dp(2), dp(8), dp(12));
        content.addView(identityRow, new LinearLayout.LayoutParams(-1, -2));

        statusIndicator = new RoundedImageView(this);
        statusIndicator.setCornerRadius(dp(21));
        statusIndicator.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int logoId = getResources().getIdentifier("logo", "drawable", getPackageName());
        if (logoId != 0) statusIndicator.setImageResource(logoId);
        identityRow.addView(statusIndicator, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout identityText = new LinearLayout(this);
        identityText.setOrientation(LinearLayout.VERTICAL);
        identityText.setPadding(dp(15), 0, 0, 0);
        identityRow.addView(identityText, new LinearLayout.LayoutParams(0, -2, 1f));

        instanceName = makeText("AKIRA LUA", 17, true);
        identityText.addView(instanceName, new LinearLayout.LayoutParams(-1, -2));
        instanceStatus = makeText("Config", 15, false);
        identityText.addView(instanceStatus, new LinearLayout.LayoutParams(-1, -2));

        infoCard = new LinearLayout(this);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        infoCard.setPadding(dp(20), dp(13), dp(20), dp(13));
        content.addView(infoCard, new LinearLayout.LayoutParams(-1, -2));

        addInfoRow("Lua", "-", 0);
        addInfoRow("Version", "-", 1);
        addInfoRow(Lang.t(this, "Status", "Status"), "-", 2);
        addInfoRow(Lang.t(this, "Pembaruan", "Updated"), "-", 3);
        addInfoRow(Lang.t(this, "Pembuat", "Creator"), "-", 4);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(-1, dp(52));
        actionLp.topMargin = dp(17);
        content.addView(actionRow, actionLp);

        startButton = makeButton(Lang.t(this, "Periksa", "Check"), 15, true);
        settingsButton = makeButton(Lang.t(this, "Muat ulang", "Reload"), 14, true);
        deleteButton = makeButton("", 1, false);
        actionRow.addView(startButton, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(0, -1, 1f);
        settingsLp.leftMargin = dp(10);
        actionRow.addView(settingsButton, settingsLp);
        deleteButton.setVisibility(View.GONE);

        snapshotsTitle = makeText(Lang.t(this, "Catatan Pembaruan", "Changelog"), 16, true);
        snapshotsTitle.setPadding(dp(8), 0, 0, 0);
        LinearLayout.LayoutParams snapshotsTitleLp = new LinearLayout.LayoutParams(-1, -2);
        snapshotsTitleLp.topMargin = dp(35);
        snapshotsTitleLp.bottomMargin = dp(12);
        content.addView(snapshotsTitle, snapshotsTitleLp);

        snapshotsCard = new LinearLayout(this);
        snapshotsCard.setOrientation(LinearLayout.VERTICAL);
        snapshotsCard.setPadding(dp(17), dp(18), dp(17), dp(16));
        content.addView(snapshotsCard, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout snapshotTop = new LinearLayout(this);
        snapshotTop.setOrientation(LinearLayout.HORIZONTAL);
        snapshotTop.setGravity(Gravity.CENTER_VERTICAL);
        snapshotsCard.addView(snapshotTop, new LinearLayout.LayoutParams(-1, -2));
        snapshotHint = makeText(Lang.t(this, "Log LuaSafe.sum", "LuaSafe.sum log"), 15, true);
        snapshotTop.addView(snapshotHint, new LinearLayout.LayoutParams(0, -2, 1f));
        createSnapshotButton = makeButton(Lang.t(this, "Segarkan", "Refresh"), 14, false);
        snapshotTop.addView(createSnapshotButton, new LinearLayout.LayoutParams(dp(90), dp(42)));
        snapshotsEmpty = makeText(Lang.t(this, "Catatan pembaruan tidak ditemukan.", "No changelog found."), 13, false);
        LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(-1, -2);
        emptyLp.topMargin = dp(14);
        snapshotsCard.addView(snapshotsEmpty, emptyLp);


        BottomNavigationBar.attach(this, rootLayout, 1, ThemeManager.get(this));
        setContentView(rootLayout);
    }

    private void addInfoRow(String label, String value, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        infoCard.addView(row, new LinearLayout.LayoutParams(-1, dp(35)));

        TextView labelView = makeText(label, 16, false);
        row.addView(labelView, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView valueView = makeText(value, 16, true);
        valueView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        row.addView(valueView, new LinearLayout.LayoutParams(-2, -2));
        labels[index] = labelView;
        values[index] = valueView;
    }

    private TextView makeText(String value, float sizeSp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setIncludeFontPadding(true);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView makeButton(String value, float sizeSp, boolean bold) {
        TextView view = makeText(value, sizeSp, bold);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private void bindActions() {
        backButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { finish(); }
        });
        moreButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showOverflowMenu(view); }
        });
        startButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { loadLuaSafeInfo(); Toast.makeText(MainActivity.this, Lang.t(MainActivity.this, "LuaSafe.sum diperiksa", "LuaSafe.sum checked"), Toast.LENGTH_SHORT).show(); }
        });
        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { checkRemoteUpdate(); }
        });
        createSnapshotButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { loadLuaSafeInfo(); }
        });
    }

    private void showOverflowMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(Lang.t(this, "Tampilan", "Appearance"));
        menu.getMenu().add(Lang.t(this, "Pengaturan", "Settings"));
        menu.getMenu().add(Lang.t(this, "Manajer File", "File Manager"));
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem item) {
                String title = item.getTitle().toString();
                if (title.equals(Lang.t(MainActivity.this, "Tampilan", "Appearance"))) showAppearanceDialog();
                else if (title.equals(Lang.t(MainActivity.this, "Pengaturan", "Settings"))) startActivity(new android.content.Intent(MainActivity.this, SettingsActivity.class));
                else if (title.equals(Lang.t(MainActivity.this, "Manajer File", "File Manager"))) startActivity(new android.content.Intent(MainActivity.this, FileManagerActivity.class));
                return true;
            }
        });
        menu.show();
    }

    private void showBackendUnavailable(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void bindInfoService() {
        try {
            if (privileged != null || !getSharedPreferences("akira_access", MODE_PRIVATE).getBoolean("access_shizuku_enabled", false)) return;
            if (!Shizuku.pingBinder() || Shizuku.isPreV11() || Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            infoServiceArgs = new Shizuku.UserServiceArgs(new ComponentName(this, PrivilegedFileService.class)).tag("akira-info").version(8).processNameSuffix("info").daemon(false);
            Shizuku.bindUserService(infoServiceArgs, infoConnection);
        } catch (Throwable ignored) { privileged = null; }
    }

    private void loadLuaSafeInfo() {
        if (privileged == null) { for (int i = 0; i < values.length; i++) values[i].setText("-"); snapshotsEmpty.setText(Lang.t(this, "Izinkan Shizuku untuk membaca LuaSafe.sum.", "Grant Shizuku permission to read LuaSafe.sum.")); return; }
        new Thread(new Runnable() { @Override public void run() {
            String path = MANIFEST_PATH;
            String text = null;
            String archivePath = null;
            try {
                text = privileged.readTextFile(path);
                if (text == null) {
                    String found = privileged.findFile(OBB_DIR, "*.sum", 3);
                    if (found == null) found = privileged.findFile("/storage/emulated/0/Android/obb", "LuaSafe.sum", 10);
                    if (found == null) found = privileged.findFile("/storage/emulated/0/Download", "LuaSafe.sum", 10);
                    if (found == null) found = privileged.findFile("/storage/emulated/0/Downloads", "LuaSafe.sum", 10);
                    if (found == null) found = privileged.findFile("/storage/emulated/0/PAKS PUBG", "LuaSafe.sum", 10);
                    if (found != null) { path = found; text = privileged.readTextFile(path); }
                }
                if (text == null) {
                    String archive = privileged.findZipWithSum("/storage/emulated/0/Android/obb", 10);
                    if (archive == null) archive = privileged.findZipWithSum("/storage/emulated/0/Download", 10);
                    if (archive == null) archive = privileged.findZipWithSum("/storage/emulated/0/Downloads", 10);
                    if (archive == null) archive = privileged.findZipWithSum("/storage/emulated/0/PAKS PUBG", 10);
                    if (archive != null) { archivePath = archive; text = privileged.readZipEntryText(archive, "LuaSafe.sum"); }
                }
            } catch (Exception ignored) { }
            final String content = text;
            final String sourceArchive = archivePath;
            runOnUiThread(new Runnable() { @Override public void run() { infoZipPath = sourceArchive == null ? "" : sourceArchive; applySumText(content); } });
        }}).start();
    }

    private void applySumText(String content) {
        for (int i = 0; i < values.length; i++) values[i].setText("-");
        if (content == null || content.trim().length() == 0) { snapshotsEmpty.setText(Lang.t(this, "LuaSafe.sum tidak ditemukan. Pastikan ZIP di Download/OBB/PAKS PUBG berisi LuaSafe.sum.", "LuaSafe.sum not found. Make sure your ZIP in Download/OBB/PAKS PUBG contains LuaSafe.sum.")); return; }
        Map<String, String> metadata = new HashMap<String, String>();
        String[] lines = content.split("\\r?\\n");
        StringBuilder log = new StringBuilder();
        boolean inLog = false;
        String target = null;
        boolean inYol = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0) { if (inLog) log.append('\n'); continue; }
            if (line.startsWith("[")) {
                int sectionEnd = line.indexOf(']');
                if (sectionEnd > 0) {
                    inLog = false;
                    inYol = line.substring(1, sectionEnd).trim().equalsIgnoreCase("Yol");
                    String inlinePath = line.substring(sectionEnd + 1).trim();
                    if (inYol && inlinePath.length() > 0 && target == null) { target = inlinePath; inYol = false; }
                    continue;
                }
            }
            if (line.startsWith("{")) {
                int close = line.indexOf('}');
                if (close > 1) {
                    String key = normalizeMetaKey(line.substring(1, close));
                    String value = line.substring(close + 1).trim();
                    metadata.put(key, value);
                    inLog = key.equals("gunluk") || key.equals("changelog") || key.equals("log") || key.equals("catatan");
                    if (inLog && value.length() > 0) log.append(value);
                    continue;
                }
            }
            if (inLog) { if (log.length() > 0) log.append('\n'); log.append(line); }
            else if (inYol && target == null) { target = line; inYol = false; }
        }
        // {Lua} is a size display, not a filename. Find a .pak file automatically
        // inside the [Yol] target and show its actual on-disk size in MB.
        values[0].setText(Lang.t(this, "Menghitung…", "Calculating…"));
        values[1].setText(firstMeta(metadata, "version", "versi", "surum", "lua_version"));
        values[2].setText(firstMeta(metadata, "status", "durum", "root", "type", "edition"));
        values[3].setText(firstMeta(metadata, "updated", "update", "pembaruan", "guncelleme", "created", "release_date"));
        values[4].setText(firstMeta(metadata, "creator", "pembuat", "author", "developer", "made_by", "olusturucu"));
        currentLog = log.length() == 0 ? Lang.t(this, "Tidak ada catatan.", "No log entries.") : log.toString();
        snapshotsEmpty.setText(currentLog);
        if (privileged != null && target != null && target.length() > 0) {
            final String root = target;
            new Thread(new Runnable() { @Override public void run() {
                try {
                    long zipSize = -1L;
                    if (infoZipPath != null && infoZipPath.length() > 0) zipSize = privileged.getZipPakSize(infoZipPath);
                    if (zipSize >= 0L) {
                        final long size = zipSize;
                        runOnUiThread(new Runnable() { @Override public void run() { values[0].setText(formatBytes(size)); }});
                        return;
                    }
                    String found = privileged.findFile(root, "*.pak", 20);
                    final long size = found == null ? -1L : privileged.getFileSize(found);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        values[0].setText(size >= 0 ? formatBytes(size) : "-");
                    }});
                } catch (Exception ignored) {
                    runOnUiThread(new Runnable() { @Override public void run() { values[0].setText("-"); }});
                }
            }}).start();
        } else {
            values[0].setText("-");
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private void checkRemoteUpdate() {
        loadLuaSafeInfo();
        instanceStatus.setText(Lang.t(this, "Mode Lokal", "Local Mode"));
        Toast.makeText(this, Lang.t(this, "LuaSafe.sum lokal diperbarui", "Local LuaSafe.sum refreshed"), Toast.LENGTH_SHORT).show();
    }

    private String normalizeMetaKey(String key) {
        return key.toLowerCase(Locale.US).replace("ğ", "g").replace("ü", "u")
            .replace("ş", "s").replace("ı", "i").replace("ö", "o").replace("ç", "c")
            .replace(" ", "").replace("_", "").replace("-", "");
    }

    private String firstMeta(Map<String, String> map, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            String value = map.get(normalizeMetaKey(keys[i]));
            if (value != null && value.trim().length() > 0) return value;
        }
        return "-";
    }

    private String formatFileSize(long bytes) {
        if (bytes <= 0) return "-";
        if (bytes >= 1024L * 1024L) return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
        if (bytes >= 1024L) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return bytes + " B";
    }

    private void applyAppearance() {
        palette = ThemeManager.get(this);
        darkTheme = palette.dark;
        amoledTheme = palette.amoled;

        rootLayout.setBackground(ThemeManager.createScreenBackground(this, palette));
        rootLayout.animate().cancel();
        rootLayout.setAlpha(0.84f);
        rootLayout.animate().alpha(1f).setDuration(220).start();
        toolbar.setBackgroundColor(Color.TRANSPARENT);
        infoCard.setBackground(roundDrawable(palette.card, dp(28), 0, Color.TRANSPARENT));
        snapshotsCard.setBackground(roundDrawable(palette.card, dp(28), 0, Color.TRANSPARENT));
        statusIndicator.setBackground(roundDrawable(palette.raisedCard, dp(50), 0, Color.TRANSPARENT));

        toolbarTitle.setTextColor(palette.text);
        backButton.setTextColor(palette.text);
        moreButton.setTextColor(palette.secondaryText);
        instanceName.setTextColor(palette.text);
        instanceStatus.setTextColor(palette.secondaryText);
        snapshotHint.setTextColor(palette.text);
        snapshotsEmpty.setTextColor(palette.secondaryText);
        snapshotsTitle.setTextColor(palette.primary);
        for (int i = 0; i < labels.length; i++) {
            labels[i].setTextColor(palette.secondaryText);
            values[i].setTextColor(palette.text);
        }

        startButton.setTextColor(palette.onPrimary);
        startButton.setBackground(roundDrawable(palette.primary, dp(28), 0, Color.TRANSPARENT));
        settingsButton.setTextColor(darkTheme ? palette.primary : ThemeManager.blend(palette.primary, palette.text, 0.32f));
        settingsButton.setBackground(roundDrawable(palette.tonalButton, dp(28), 0, Color.TRANSPARENT));
        deleteButton.setTextColor(palette.error);
        deleteButton.setBackground(roundDrawable(Color.TRANSPARENT, dp(28), dp(1), palette.outline));
        createSnapshotButton.setTextColor(palette.secondaryText);
        createSnapshotButton.setBackground(roundDrawable(Color.TRANSPARENT, dp(22), dp(1), palette.outline));

        ThemeManager.applySystemBars(this, palette);
        BottomNavigationBar.update(rootLayout, 1, palette);
    }

    private GradientDrawable roundDrawable(int color, float radius, int strokeWidth, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) drawable.setStroke(strokeWidth, strokeColor);
        return drawable;
    }

    private void saveAppearanceSelection(String mode, boolean amoled,
                                          boolean dynamic, String accent) {
        boolean dark = "DARK".equals(mode) ||
            ("SYSTEM".equals(mode) && isSystemDarkNow());
        preferences.edit()
            .putString(ThemeManager.KEY_THEME, mode)
            .putBoolean(ThemeManager.KEY_AMOLED, dark && amoled)
            .putBoolean(ThemeManager.KEY_DYNAMIC, dynamic && Build.VERSION.SDK_INT >= 31)
            .putString(ThemeManager.KEY_ACCENT, accent)
            .apply();
        applyAppearance();
    }

    private void showAppearanceDialog() {
        final String savedMode = preferences.getString(ThemeManager.KEY_THEME, "DARK");
        final boolean savedAmoled = preferences.getBoolean(ThemeManager.KEY_AMOLED, false);
        final boolean savedDynamic = preferences.getBoolean(ThemeManager.KEY_DYNAMIC, false);
        final String savedAccent = preferences.getString(ThemeManager.KEY_ACCENT, "GOLD");
        final int[] selectedAccent = {1};
        for (int i = 0; i < ACCENT_KEYS.length; i++) {
            if (ACCENT_KEYS[i].equals(savedAccent)) selectedAccent[0] = i;
        }
        final int[] accentColors = {
            Color.rgb(176, 205, 149), Color.rgb(169, 196, 232),
            Color.rgb(143, 202, 198), Color.rgb(207, 184, 232),
            Color.rgb(232, 173, 198), Color.rgb(232, 185, 158),
            Color.rgb(210, 201, 155), Color.rgb(92, 196, 210)
        };

        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(20), dp(24), dp(18));
        page.setBackgroundColor(palette.background);

        TextView title = new TextView(this);
        title.setText(Lang.t(this, "Kustomisasi tampilan", "Customize appearance"));
        title.setTextColor(palette.text);
        title.setTextSize(29);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(Lang.t(this, "Pilih tema dan warna aksen.", "Choose theme and accent color."));
        subtitle.setTextColor(palette.secondaryText);
        subtitle.setTextSize(16);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(12);
        subParams.bottomMargin = dp(28);
        page.addView(subtitle, subParams);

        final String[] modes = {"SYSTEM", "LIGHT", "DARK"};
        final String[] modeLabels = {"Follow", "Light", "Dark"};
        final LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView[] modeViews = new TextView[3];
        final String[] selectedMode = {savedMode};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            TextView choice = new TextView(this);
            choice.setText(modeLabels[i]);
            choice.setTextSize(15);
            choice.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(5), dp(14), dp(5), dp(14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            themeRow.addView(choice, lp);
            modeViews[i] = choice;
            choice.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectedMode[0] = modes[index]; }
            });
        }
        updateThemeChoices(modeViews, modes, selectedMode[0]);
        LinearLayout.LayoutParams themeParams = new LinearLayout.LayoutParams(-1, -2);
        themeParams.bottomMargin = dp(18);
        page.addView(themeRow, themeParams);

        LinearLayout optionsCard = new LinearLayout(this);
        optionsCard.setOrientation(LinearLayout.VERTICAL);
        optionsCard.setPadding(dp(20), dp(15), dp(20), dp(15));
        optionsCard.setBackground(roundDrawable(palette.card, dp(26), 0, Color.TRANSPARENT));

        final Switch dynamicSwitch = new Switch(this);
        dynamicSwitch.setText("Material You colors\nUse the colors of your wallpaper");
        dynamicSwitch.setTextSize(15);
        dynamicSwitch.setTextColor(palette.text);
        dynamicSwitch.setLineSpacing(dp(3), 1f);
        dynamicSwitch.setChecked(savedDynamic && Build.VERSION.SDK_INT >= 31);
        dynamicSwitch.setEnabled(Build.VERSION.SDK_INT >= 31);
        optionsCard.addView(dynamicSwitch, new LinearLayout.LayoutParams(-1, dp(76)));

        View divider = new View(this);
        divider.setBackgroundColor(ThemeManager.blend(palette.outline, palette.card, 0.35f));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.topMargin = dp(9);
        dividerParams.bottomMargin = dp(9);
        optionsCard.addView(divider, dividerParams);

        final Switch amoledSwitch = new Switch(this);
        amoledSwitch.setText("AMOLED black\nTurn dark mode on to use this");
        amoledSwitch.setTextSize(15);
        amoledSwitch.setTextColor(palette.text);
        amoledSwitch.setLineSpacing(dp(3), 1f);
        amoledSwitch.setChecked(savedAmoled);
        amoledSwitch.setEnabled(isDarkMode(savedMode) ||
            ("SYSTEM".equals(savedMode) && isSystemDarkNow()));
        optionsCard.addView(amoledSwitch, new LinearLayout.LayoutParams(-1, dp(76)));
        amoledSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton button, boolean checked) {
                saveAppearanceSelection(selectedMode[0], checked,
                    dynamicSwitch.isChecked(), ACCENT_KEYS[selectedAccent[0]]);
            }
        });
        for (int i = 0; i < modeViews.length; i++) {
            final int index = i;
            modeViews[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectedMode[0] = modes[index];
                    updateThemeChoices(modeViews, modes, selectedMode[0]);
                    boolean dark = isDarkMode(selectedMode[0]) ||
                        ("SYSTEM".equals(selectedMode[0]) && isSystemDarkNow());
                    amoledSwitch.setEnabled(dark);
                    if (!dark) amoledSwitch.setChecked(false);
                    saveAppearanceSelection(selectedMode[0], amoledSwitch.isChecked(),
                        dynamicSwitch.isChecked(), ACCENT_KEYS[selectedAccent[0]]);
                }
            });
        }

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(20);
        page.addView(optionsCard, cardParams);

        final TextView accentHeading = new TextView(this);
        accentHeading.setText("Vurgu rengi: " + ACCENT_NAMES[selectedAccent[0]]);
        accentHeading.setTextColor(palette.text);
        accentHeading.setTextSize(17);
        accentHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.bottomMargin = dp(12);
        page.addView(accentHeading, headingParams);

        final LinearLayout swatchRow = new LinearLayout(this);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView[] swatches = new TextView[ACCENT_KEYS.length];
        for (int i = 0; i < ACCENT_KEYS.length; i++) {
            final int index = i;
            TextView swatch = new TextView(this);
            swatch.setGravity(Gravity.CENTER);
            swatch.setTextSize(18);
            swatch.setTextColor(Color.WHITE);
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
            if (i > 0) swatchParams.leftMargin = dp(7);
            swatchRow.addView(swatch, swatchParams);
            swatches[i] = swatch;
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectedAccent[0] = index;
                    accentHeading.setText("Vurgu rengi: " + ACCENT_NAMES[selectedAccent[0]]);
                    updateAccentSwatches(swatches, accentColors, selectedAccent[0]);
                    dynamicSwitch.setChecked(false);
                    saveAppearanceSelection(selectedMode[0], amoledSwitch.isChecked(),
                        false, ACCENT_KEYS[selectedAccent[0]]);
                }
            });
        }
        updateAccentSwatches(swatches, accentColors, selectedAccent[0]);
        page.addView(swatchRow);
        for (int i = 0; i < swatches.length; i++) {
            swatches[i].setEnabled(!dynamicSwitch.isChecked());
            swatches[i].setAlpha(dynamicSwitch.isChecked() ? 0.45f : 1f);
        }
        dynamicSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton button, boolean checked) {
                for (int i = 0; i < swatches.length; i++) {
                    swatches[i].setEnabled(!checked);
                    swatches[i].setAlpha(checked ? 0.45f : 1f);
                }
                saveAppearanceSelection(selectedMode[0], amoledSwitch.isChecked(),
                    checked, ACCENT_KEYS[selectedAccent[0]]);
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.addView(page);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(palette.background);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, -1));

        dialog.setContentView(shell);
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(-1, -1);
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(-1, -1);
        }
    }

    private void updateThemeChoices(TextView[] views, String[] modes, String selected) {
        for (int i = 0; i < views.length; i++) {
            boolean active = modes[i].equals(selected);
            views[i].setText((active ? "✓  " : "") + ("SYSTEM".equals(modes[i]) ? "Follow" : modes[i].substring(0, 1) + modes[i].substring(1).toLowerCase(Locale.US)));
            views[i].setTextColor(active ? palette.primary : palette.text);
            views[i].setBackground(roundDrawable(active ? ThemeManager.blend(palette.primary, palette.card, 0.16f) : palette.card,
                dp(24), 0, Color.TRANSPARENT));
        }
    }

    private void updateAccentSwatches(TextView[] views, int[] colors, int selected) {
        for (int i = 0; i < views.length; i++) {
            views[i].setText(i == selected ? "✓" : "");
            views[i].setBackground(roundDrawable(colors[i], dp(24), i == selected ? dp(3) : 0,
                i == selected ? palette.primary : Color.TRANSPARENT));
        }
    }

    private TextView sectionHeading(ContextThemeWrapper context, String value) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(14f);
        view.setTextColor(palette.primary);
        view.setPadding(0, dp(17), 0, dp(5));
        return view;
    }

    private TextView description(ContextThemeWrapper context, String value) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(12f);
        view.setTextColor(palette.secondaryText);
        view.setPadding(0, 0, 0, dp(8));
        return view;
    }

    private boolean isDarkMode(String mode) {
        return ThemeManager.isDark(this, mode);
    }

    private boolean isSystemDarkNow() {
        if (Build.VERSION.SDK_INT >= 29) {
            int mask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mask == Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }
}
