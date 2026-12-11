package com.akira.loader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import rikka.shizuku.Shizuku;

/** Main Akira Loader dashboard with multi-PUBG (Global, Korea, Flash) and dual-mode (Paks / puffer_temp) offline ZIP installer. */
public class DashboardActivity extends Activity {
    private static final String OBB_DIR = "/storage/emulated/0/Android/obb/com.akira.loader/Akira";
    private static final String OBB_ZIP = OBB_DIR + "/AkiraLua.zip";
    private static final String PREFS_ACCESS = "akira_access";
    private static final String PREFS_INSTALL = "akira_install";

    private static final String PKG_GLOBAL = "com.tencent.ig";
    private static final String PKG_KOREA = "com.pubg.krmobile";
    private static final String PKG_FLASH = "com.tencent.igfit";

    private LinearLayout root;
    private TextView settingsShortcut;
    private String activeLang;

    private GameInfoCard globalCard;
    private GameInfoCard koreaCard;
    private GameInfoCard flashCard;
    private GameInfoCard[] gameCards;

    private LinearLayout filterRow;
    private TextView[] filterButtons;
    private int currentFilterIndex = 0;
    private TextView activeBadge;
    private TextView activeHint;
    private TextView howToButton;

    private ThemeManager.Palette palette;
    private IPrivilegedFileService privileged;
    private Shizuku.UserServiceArgs userServiceArgs;
    private String pendingLocalZipPath = "";

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            privileged = IPrivilegedFileService.Stub.asInterface(binder);
            refreshInstallState();
        }
        @Override public void onServiceDisconnected(ComponentName name) { privileged = null; }
    };

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String t(String id, String en) {
        return Lang.t(this, id, en);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            activeLang = Lang.get(this);
            palette = ThemeManager.get(this);
            ThemeManager.applySystemBars(this, palette);
            buildDashboard();
            bindPrivilegedService();
        } catch (Throwable error) {
            showStartupError(error);
        }
    }

    /** Shows the actual startup exception on-screen so Logcat is not required. */
    private void showStartupError(Throwable error) {
        StringBuilder report = new StringBuilder();
        report.append(error.getClass().getName()).append("\n");
        if (error.getMessage() != null) report.append(error.getMessage()).append("\n\n");
        StackTraceElement[] frames = error.getStackTrace();
        int limit = Math.min(frames.length, 18);
        for (int i = 0; i < limit; i++) report.append("at ").append(frames[i].toString()).append("\n");

        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(24), dp(20), dp(24));
        panel.setBackgroundColor(Color.rgb(20, 20, 24));
        TextView heading = new TextView(this);
        heading.setText(t("Akira Loader gagal dibuka", "Akira Loader startup error"));
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(20);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        TextView details = new TextView(this);
        details.setText(report.toString());
        details.setTextColor(Color.rgb(255, 190, 180));
        details.setTextSize(13);
        details.setTextIsSelectable(true);
        LinearLayout.LayoutParams detailsLp = new LinearLayout.LayoutParams(-1, -2);
        detailsLp.topMargin = dp(16);
        panel.addView(details, detailsLp);
        TextView hint = new TextView(this);
        hint.setText(t("Kirim screenshot error ini. Tidak perlu Logcat.", "Send a screenshot of this error. Logcat not required."));
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(13);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, -2);
        hintLp.topMargin = dp(18);
        panel.addView(hint, hintLp);
        scroll.addView(panel);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        if (activeLang != null && !activeLang.equals(Lang.get(this))) {
            recreate();
            return;
        }
        if (root != null) applyPalette();
        updateShizukuStatus();
        if (privileged == null) bindPrivilegedService();
        else refreshInstallState();
    }

    private void updateShizukuStatus() {
        if (activeBadge == null) return;
        boolean shizukuReady = isShizukuConnected();
        boolean rootReady = false;
        try {
            boolean rootEnabled = getSharedPreferences(PREFS_ACCESS, MODE_PRIVATE).getBoolean("access_root_enabled", false);
            if (rootEnabled) { String rootId = RootFileAccess.run("id"); rootReady = rootId != null && rootId.contains("uid=0"); }
        } catch (Throwable ignored) { }
        boolean online = shizukuReady || rootReady;
        int badgeColor = online ? Color.rgb(52, 199, 89) : Color.rgb(229, 57, 53);
        activeBadge.setText(online ? t("Aktif", "Online") : t("Offline", "Offline"));
        activeBadge.setTextColor(badgeColor);
        activeBadge.setBackground(roundDrawable(Color.argb(38, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)), dp(18), dp(1), Color.argb(77, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor))));
        if (activeHint != null) {
            activeHint.setText(online
                ? (shizukuReady ? t("Shizuku terhubung", "Shizuku connected") : t("Akses root", "Root access"))
                : t("Tidak ada Shizuku/root", "No Shizuku or root"));
            activeHint.setTextColor(online ? palette.secondaryText : palette.error);
        }
    }

    private void buildDashboard() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ThemeManager.createScreenBackground(this, palette));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(20), dp(8), dp(20), dp(10));
        root.addView(topBar, new LinearLayout.LayoutParams(-1, dp(62)));
        LinearLayout brand = buildPngBrandTitle();
        topBar.addView(brand, new LinearLayout.LayoutParams(0, dp(30), 1f));

        LinearLayout statusColumn = new LinearLayout(this); statusColumn.setOrientation(LinearLayout.VERTICAL); statusColumn.setGravity(Gravity.CENTER);
        activeBadge = makeText(t("Memeriksa…", "Checking…"), 11, palette.secondaryText, true);
        activeBadge.setGravity(Gravity.CENTER); activeBadge.setPadding(dp(11), dp(6), dp(11), dp(6));
        statusColumn.addView(activeBadge, new LinearLayout.LayoutParams(-2, -2));
        activeHint = makeText("", 9, palette.secondaryText, false); activeHint.setGravity(Gravity.CENTER);
        statusColumn.addView(activeHint, new LinearLayout.LayoutParams(-2, -2));
        topBar.addView(statusColumn, new LinearLayout.LayoutParams(-2, -2));

        settingsShortcut = makeText("⚙", 23, palette.text, false); settingsShortcut.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(dp(40), dp(40)); gearLp.leftMargin = dp(8); topBar.addView(settingsShortcut, gearLp);
        settingsShortcut.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ startActivity(new Intent(DashboardActivity.this, SettingsActivity.class)); overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out); }});

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(4), dp(20), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams filtersLp = new LinearLayout.LayoutParams(-1, -2);
        filtersLp.bottomMargin = dp(20);
        content.addView(filterRow, filtersLp);
        filterButtons = new TextView[4];
        addFilterButton(t("Semua", "All"), 0);
        addFilterButton("Global", 1);
        addFilterButton("Korea", 2);
        addFilterButton("Flash", 3);

        howToButton = makeText(t("ⓘ  CARA PAKAI", "ⓘ  HOW TO USE"), 13, palette.text, true);
        howToButton.setGravity(Gravity.CENTER);
        howToButton.setPadding(dp(12), dp(13), dp(12), dp(13));
        howToButton.setBackground(glassDrawable(12));
        LinearLayout.LayoutParams howLp = new LinearLayout.LayoutParams(-1, -2);
        howLp.bottomMargin = dp(20);
        content.addView(howToButton, howLp);
        howToButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(DashboardActivity.this)
                    .setTitle(t("Cara pakai", "How to use"))
                    .setMessage(t(
                        "1. Taruh file ZIP (berisi LuaSafe.sum dan file .pak) di folder Download atau PAKS PUBG.\n\n2. Pilih versi PUBG (Global / Korea / Flash) dan mode (Mode 1: Paks atau Mode 2: puffer_temp).\n\n3. Tekan INSTALL untuk mengekstrak ZIP ke folder tujuan.\n\n4. Setelah terpasang, tekan START GAME untuk membuka PUBG.",
                        "1. Place your ZIP package (containing LuaSafe.sum and .pak file) in Download or PAKS PUBG folder.\n\n2. Select PUBG version (Global / Korea / Flash) and mode (Mode 1: Paks or Mode 2: puffer_temp).\n\n3. Tap INSTALL to extract the local ZIP to the target folder.\n\n4. After installation, tap START GAME to launch PUBG."
                    ))
                    .setPositiveButton("OK", null).show();
            }
        });

        LinearLayout gameList = new LinearLayout(this);
        gameList.setOrientation(LinearLayout.VERTICAL);
        content.addView(gameList, new LinearLayout.LayoutParams(-1, -2));

        GameInfoCard.Actions cardActions = new GameInfoCard.Actions() {
            @Override public void onInstall(GameInfoCard card) {
                if (card.isInstalled()) return;
                scanAndBeginInstall(card);
            }
            @Override public void onUninstall(GameInfoCard card) { confirmUninstall(card); }
            @Override public void onPlay(GameInfoCard card) { launchGamePackage(card.getPackageName()); }
            @Override public void onModeChanged(GameInfoCard card, int mode) {
                getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE).edit().putInt("mode_" + keyForCard(card), mode).apply();
            }
        };

        globalCard = new GameInfoCard(this, palette, "PUBG GLOBAL", PKG_GLOBAL, "Game.png", cardActions);
        koreaCard = new GameInfoCard(this, palette, "PUBG KOREA", PKG_KOREA, "Game.png", cardActions);
        flashCard = new GameInfoCard(this, palette, "PUBG FLASH", PKG_FLASH, "Flash.png", cardActions);
        gameCards = new GameInfoCard[] { globalCard, koreaCard, flashCard };

        SharedPreferences installPrefs = getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE);
        pendingLocalZipPath = installPrefs.getString("local_zip_path", "");
        boolean savedReady = installPrefs.getBoolean("download_ready", false);
        if (!savedReady) pendingLocalZipPath = "";

        for (int i = 0; i < gameCards.length; i++) {
            GameInfoCard card = gameCards[i];
            String key = keyForCard(card);
            card.setSelectedMode(installPrefs.getInt("mode_" + key, GameInfoCard.MODE_PAKS));
            boolean isInstalled = installPrefs.getBoolean("installed_" + key, false);
            card.setInstalled(isInstalled);
            if (!isInstalled) card.setDownloadReady(savedReady);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) cardLp.topMargin = dp(16);
            gameList.addView(card, cardLp);
        }

        BottomNavigationBar.attach(this, root, 0, palette);

        setContentView(root);
        root.setAlpha(0f);
        root.setTranslationY(dp(8));
        root.animate().alpha(1f).translationY(0f).setDuration(240).start();
        applyPalette();
        selectFilter(0);
    }

    private String keyForCard(GameInfoCard card) {
        if (card == koreaCard) return "korea";
        if (card == flashCard) return "flash";
        return "global";
    }

    private String manifestPathForCard(GameInfoCard card) {
        return OBB_DIR + "/LuaSafe_" + keyForCard(card) + ".sum";
    }

    private LinearLayout buildPngBrandTitle() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String[] akira = {
            "AKIRA/Akira/A.png", "AKIRA/Akira/K.png", "AKIRA/Akira/I.png",
            "AKIRA/Akira/R.png", "AKIRA/Akira/A.png"
        };
        String[] loader = {
            "AKIRA/Loader/L.png", "AKIRA/Loader/O.png", "AKIRA/Loader/Aa.png",
            "AKIRA/Loader/D.png", "AKIRA/Loader/Ee.png", "AKIRA/Loader/R.png"
        };
        addBrandLetters(row, akira);
        View wordGap = new View(this);
        int screenWidthDp = (int)(getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density);
        row.addView(wordGap, new LinearLayout.LayoutParams(dp(screenWidthDp < 380 ? 4 : 6), 1));
        addBrandLetters(row, loader);
        return row;
    }

    private void addBrandLetters(LinearLayout row, String[] files) {
        int screenWidthDp = (int)(getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density);
        int letterWidth = screenWidthDp < 340 ? 12 : (screenWidthDp < 380 ? 15 : 17);
        int letterHeight = Math.round(letterWidth * 1.47f);
        for (String file : files) {
            ImageView letter = new ImageView(this);
            letter.setScaleType(ImageView.ScaleType.FIT_XY);
            letter.setAdjustViewBounds(false);
            letter.setBackgroundColor(Color.TRANSPARENT);
            try {
                java.io.InputStream stream = getAssets().open(file);
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 4;
                android.graphics.Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
                stream.close();
                if (bitmap != null) letter.setImageBitmap(bitmap);
            } catch (Exception ignored) { }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(letterWidth), dp(letterHeight));
            row.addView(letter, lp);
        }
    }

    private void addFilterButton(String label, final int index) {
        TextView button = makeText(label, 12, palette.text, false);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        if (index > 0) lp.leftMargin = dp(6);
        filterRow.addView(button, lp);
        filterButtons[index] = button;
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectFilter(index); }
        });
    }

    private void selectFilter(int index) {
        currentFilterIndex = index;
        if (filterButtons == null) return;
        for (int i = 0; i < filterButtons.length; i++) {
            boolean selected = i == index;
            if (palette.dark) {
                filterButtons[i].setTextColor(Color.WHITE);
                int fill = selected ? Color.argb(38, 255, 255, 255) : Color.argb(13, 255, 255, 255);
                int border = selected ? Color.argb(77, 255, 255, 255) : Color.argb(20, 255, 255, 255);
                filterButtons[i].setBackground(roundDrawable(fill, dp(20), dp(1), border));
            } else {
                filterButtons[i].setTextColor(selected ? palette.onPrimary : palette.secondaryText);
                int fill = selected ? palette.primary : palette.card;
                filterButtons[i].setBackground(roundDrawable(fill, dp(20), dp(1), selected ? palette.primary : palette.outline));
            }
        }
        if (globalCard != null) globalCard.setVisibility(index == 0 || index == 1 ? View.VISIBLE : View.GONE);
        if (koreaCard != null) koreaCard.setVisibility(index == 0 || index == 2 ? View.VISIBLE : View.GONE);
        if (flashCard != null) flashCard.setVisibility(index == 0 || index == 3 ? View.VISIBLE : View.GONE);
    }

    private void bindPrivilegedService() {
        try {
            if (privileged != null || !getSharedPreferences(PREFS_ACCESS, MODE_PRIVATE).getBoolean("access_shizuku_enabled", false)) return;
            if (!Shizuku.pingBinder() || Shizuku.isPreV11() || Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            userServiceArgs = new Shizuku.UserServiceArgs(new ComponentName(this, PrivilegedFileService.class)).tag("akira-installer").version(8).processNameSuffix("installer").daemon(false);
            Shizuku.bindUserService(userServiceArgs, serviceConnection);
        } catch (Throwable error) { privileged = null; }
    }

    private String findLocalZip() {
        if (privileged == null) return null;
        try {
            String found = privileged.findZipWithSum("/storage/emulated/0/Android/obb", 10);
            if (found == null) found = privileged.findZipWithSum("/storage/emulated/0/Download", 10);
            if (found == null) found = privileged.findZipWithSum("/storage/emulated/0/Downloads", 10);
            if (found == null) found = privileged.findZipWithSum("/storage/emulated/0/PAKS PUBG", 10);
            return found;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void refreshInstallState() {
        if (privileged == null || gameCards == null) return;
        new Thread(new Runnable() { @Override public void run() {
            final boolean[] installedStates = new boolean[gameCards.length];
            String foundZip = null;
            try {
                for (int i = 0; i < gameCards.length; i++) {
                    String manifest = privileged.readTextFile(manifestPathForCard(gameCards[i]));
                    installedStates[i] = manifest != null && manifest.contains("[YolC]");
                }
                foundZip = findLocalZip();
            } catch (Exception ignored) { }
            final String zipPath = foundZip;
            runOnUiThread(new Runnable() { @Override public void run() {
                SharedPreferences.Editor editor = getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE).edit();
                if (zipPath != null) {
                    pendingLocalZipPath = zipPath;
                    editor.putBoolean("download_ready", true).putString("local_zip_path", zipPath);
                } else {
                    pendingLocalZipPath = "";
                    editor.putBoolean("download_ready", false).remove("local_zip_path");
                }
                for (int i = 0; i < gameCards.length; i++) {
                    GameInfoCard card = gameCards[i];
                    boolean isInstalled = installedStates[i];
                    editor.putBoolean("installed_" + keyForCard(card), isInstalled);
                    card.setInstalled(isInstalled);
                    if (!isInstalled) card.setDownloadReady(zipPath != null);
                }
                editor.apply();
            }});
        }}).start();
    }

    private void scanAndBeginInstall(final GameInfoCard card) {
        if (privileged == null) {
            Toast.makeText(this, t("Aktifkan layanan Shizuku dan berikan izin terlebih dahulu.", "Start Shizuku service and grant permission first."), Toast.LENGTH_LONG).show();
            bindPrivilegedService();
            return;
        }
        if (!getSharedPreferences(PREFS_ACCESS, MODE_PRIVATE).getBoolean("access_shizuku_enabled", false)) {
            Toast.makeText(this, t("Aktifkan akses Shizuku di menu Pengaturan.", "Enable Shizuku access in Settings."), Toast.LENGTH_LONG).show();
            return;
        }
        new Thread(new Runnable() { @Override public void run() {
            final String found = findLocalZip();
            runOnUiThread(new Runnable() { @Override public void run() {
                if (found != null) {
                    pendingLocalZipPath = found;
                    getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE).edit().putBoolean("download_ready", true).putString("local_zip_path", found).apply();
                    for (GameInfoCard c : gameCards) {
                        if (!c.isInstalled()) c.setDownloadReady(true);
                    }
                    beginInstallFlow(card, found);
                } else {
                    new AlertDialog.Builder(DashboardActivity.this)
                        .setTitle("AKIRA LOADER")
                        .setMessage(t(
                            "File ZIP lokal tidak ditemukan.\n\nTaruh file ZIP yang berisi LuaSafe.sum dan .pak di folder Download atau PAKS PUBG lalu coba lagi.",
                            "Local ZIP not found.\n\nPlace a ZIP containing LuaSafe.sum and .pak in Download or PAKS PUBG folder and try again."
                        ))
                        .setPositiveButton("OK", null)
                        .show();
                }
            }});
        }}).start();
    }

    private void beginInstallFlow(final GameInfoCard card, final String zipPath) {
        final String targetPath = card.getTargetPath();
        new AlertDialog.Builder(this).setTitle(t("PASANG AKIRA • ", "INSTALL AKIRA • ") + card.getGameTitle())
            .setMessage("ZIP: " + zipPath + "\n\nMode: " + card.getModeLabel() + "\n" + t("Tujuan:\n", "Target:\n") + targetPath + "\n\n" + t("Lanjutkan pemasangan?", "Start installation?"))
            .setNegativeButton(t("Batal", "Cancel"), null)
            .setPositiveButton(t("Pasang", "Install"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    runInstall(card, zipPath, targetPath);
                }
            }).show();
    }

    private void runInstall(final GameInfoCard card, final String zipPath, final String targetPath) {
        final String manifestPath = manifestPathForCard(card);
        final ProgressBar bar = new ProgressBar(this);
        final AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(t("Memasang Akira…", "Installing Akira…"))
            .setMessage(card.getGameTitle() + " (" + card.getModeLabel() + ") " + t("sedang diproses. Mohon tunggu.", "is being processed. Please wait."))
            .setView(bar)
            .setCancelable(false)
            .create();
        dialog.show();
        new Thread(new Runnable() { @Override public void run() {
            String result;
            try { result = privileged.installFromZipToTarget(zipPath, OBB_ZIP, manifestPath, targetPath); }
            catch (Exception e) { result = "ERROR:" + e.getMessage(); }
            final String outcome = result;
            runOnUiThread(new Runnable() { @Override public void run() {
                dialog.dismiss();
                if (outcome != null && outcome.startsWith("OK|")) {
                    getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE).edit().putBoolean("installed_" + keyForCard(card), true).apply();
                    card.setInstalled(true);
                    Toast.makeText(DashboardActivity.this, card.getGameTitle() + t(" berhasil dipasang.", " installed successfully."), Toast.LENGTH_LONG).show();
                } else {
                    String reason = outcome == null ? t("Error tidak dikenal", "Unknown error") : outcome;
                    if (reason.contains("SUM_MISSING")) reason = t("LuaSafe.sum tidak ditemukan di dalam ZIP.", "LuaSafe.sum not found inside ZIP.");
                    else if (reason.contains("YOL_MISSING")) reason = t("Folder tujuan tidak ditemukan.", "Target folder not found.");
                    else if (reason.contains("FILE_EXISTS")) reason = t("File dengan nama sama sudah ada di folder tujuan. Hapus pemasangan lama dulu.", "A file with the same name already exists in target folder. Uninstall previous install first.");
                    else if (reason.contains("ZIP_MISSING")) reason = t("File ZIP tidak ditemukan.", "ZIP file not found.");
                    else if (reason.contains("NO_PAYLOAD_FILES")) reason = t("Tidak ada file payload di dalam ZIP.", "No payload files found inside ZIP.");
                    Toast.makeText(DashboardActivity.this, t("Pemasangan gagal: ", "Install failed: ") + reason, Toast.LENGTH_LONG).show();
                }
            }});
        }}).start();
    }

    private void confirmUninstall(final GameInfoCard card) {
        new AlertDialog.Builder(this).setTitle("UNINSTALL AKIRA • " + card.getGameTitle())
            .setMessage(t(
                "File Akira yang terpasang akan dihapus. File game lainnya tidak disentuh. Lanjutkan?",
                "Installed Akira files will be removed. Other game files will not be touched. Continue?"
            ))
            .setNegativeButton(t("Batal", "Cancel"), null)
            .setPositiveButton(t("Hapus", "Uninstall"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    runUninstall(card);
                }
            }).show();
    }

    private void runUninstall(final GameInfoCard card) {
        if (privileged == null) { Toast.makeText(this, t("Layanan Shizuku belum terhubung.", "Shizuku service not connected."), Toast.LENGTH_LONG).show(); return; }
        final String manifestPath = manifestPathForCard(card);
        new Thread(new Runnable() { @Override public void run() {
            String result;
            try { result = privileged.uninstallFromManifest(manifestPath); } catch (Exception e) { result = "ERROR:" + e.getMessage(); }
            final String outcome = result;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (outcome != null && outcome.startsWith("OK|")) {
                    card.setInstalled(false);
                    card.setDownloadReady(pendingLocalZipPath.length() > 0);
                    getSharedPreferences(PREFS_INSTALL, MODE_PRIVATE).edit().putBoolean("installed_" + keyForCard(card), false).apply();
                    Toast.makeText(DashboardActivity.this, card.getGameTitle() + t(" berhasil dihapus.", " uninstalled."), Toast.LENGTH_LONG).show();
                } else Toast.makeText(DashboardActivity.this, t("Gagal menghapus: ", "Uninstall failed: ") + outcome, Toast.LENGTH_LONG).show();
            }});
        }}).start();
    }

    private void launchGamePackage(String pkg) {
        try {
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.setComponent(new ComponentName(pkg, "com.epicgames.ue4.SplashActivity"));
            try {
                startActivity(launch);
            } catch (Exception missingUe4Activity) {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(pkg);
                if (fallback != null) startActivity(fallback);
                else Toast.makeText(DashboardActivity.this, t("Game tidak ditemukan: ", "Game not found: ") + pkg, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(DashboardActivity.this, t("Gagal membuka game: ", "Could not launch game: ") + pkg, Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onDestroy() {
        if (userServiceArgs != null) { try { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true); } catch (Throwable ignored) {} }
        super.onDestroy();
    }

    private GradientDrawable glassDrawable(int radiusDp) {
        int fill = palette.dark ? Color.argb(13, 255, 255, 255) : Color.argb(220, 255, 255, 255);
        int stroke = palette.dark ? Color.argb(20, 255, 255, 255) : palette.outline;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(fill);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private void applyPalette() {
        palette = ThemeManager.get(this);
        if (root == null) return;
        root.animate().cancel();
        root.setAlpha(0.82f);
        root.animate().alpha(1f).setDuration(220).start();
        root.setBackground(ThemeManager.createScreenBackground(this, palette));
        ThemeManager.applySystemBars(this, palette);
        if (activeBadge != null) updateShizukuStatus();
        if (settingsShortcut != null) settingsShortcut.setTextColor(palette.text);
        if (activeHint != null && activeBadge == null) activeHint.setTextColor(palette.secondaryText);
        if (howToButton != null) {
            howToButton.setTextColor(palette.text);
            howToButton.setBackground(glassDrawable(12));
        }
        BottomNavigationBar.update(root, 0, palette);
        if (gameCards != null) {
            for (GameInfoCard card : gameCards) card.applyPalette(palette);
        }
        if (filterButtons != null) selectFilter(currentFilterIndex);
    }

    private boolean isShizukuConnected() {
        try {
            return Shizuku.pingBinder()
                    && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private TextView makeText(String value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable roundDrawable(int color, float radiusPx) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(color);
        shape.setCornerRadius(radiusPx);
        return shape;
    }

    private GradientDrawable roundDrawable(int color, float radiusPx,
                                           int strokeWidthPx, int strokeColor) {
        GradientDrawable shape = roundDrawable(color, radiusPx);
        if (strokeWidthPx > 0) {
            shape.setStroke(strokeWidthPx, strokeColor);
        }
        return shape;
    }
}
