package com.akira.loader;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;

import rikka.shizuku.Shizuku;

public class SettingsActivity extends Activity {
    private static final int SHIZUKU_REQUEST = 501;
    private static final int STORAGE_REQUEST = 502;
    private static final int NOTIFICATION_REQUEST = 503;
    private SharedPreferences prefs;
    private ThemeManager.Palette palette;
    private String activeLang;
    private TextView shizukuStatus, rootStatus, storageStatus, notificationStatus;
    private Switch shizukuSwitch, rootSwitch;
    private boolean updatingSwitches;
    private boolean rootDetected;
    private boolean shizukuRequestLaunched;
    private final Shizuku.OnBinderReceivedListener binderReceivedListener = new Shizuku.OnBinderReceivedListener() {
        @Override public void onBinderReceived() {
            refreshStatuses();
            autoRequestShizukuIfEnabled();
        }
    };
    private final Shizuku.OnBinderDeadListener binderDeadListener = new Shizuku.OnBinderDeadListener() {
        @Override public void onBinderDead() { refreshStatuses(); }
    };
    private final Shizuku.OnRequestPermissionResultListener permissionListener = new Shizuku.OnRequestPermissionResultListener() {
        @Override public void onRequestPermissionResult(int requestCode, int grantResult) {
            if (requestCode == SHIZUKU_REQUEST) {
                boolean granted = grantResult == PackageManager.PERMISSION_GRANTED;
                prefs.edit().putBoolean("access_shizuku_enabled", granted).apply();
                if (shizukuSwitch != null) shizukuSwitch.setChecked(granted);
                refreshStatuses();
                Toast.makeText(SettingsActivity.this, granted
                    ? Lang.t(SettingsActivity.this, "Izin Shizuku diberikan.", "Shizuku permission granted.")
                    : Lang.t(SettingsActivity.this, "Izin Shizuku ditolak.", "Shizuku permission denied."), Toast.LENGTH_LONG).show();
            }
        }
    };

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private String t(String id, String en) { return Lang.t(this, id, en); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        activeLang = Lang.get(this);
        palette = ThemeManager.get(this);
        ThemeManager.applySystemBars(this, palette);
        prefs = getSharedPreferences("akira_access", MODE_PRIVATE);
        buildUi();
        Shizuku.addRequestPermissionResultListener(permissionListener);
        Shizuku.addBinderReceivedListener(binderReceivedListener);
        Shizuku.addBinderDeadListener(binderDeadListener);
        refreshStatuses();
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        Shizuku.removeBinderReceivedListener(binderReceivedListener);
        Shizuku.removeBinderDeadListener(binderDeadListener);
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        ThemeManager.Palette latest = ThemeManager.get(this);
        if ((palette != null && (palette.background != latest.background || palette.primary != latest.primary))
                || (activeLang != null && !activeLang.equals(Lang.get(this)))) {
            recreate();
            return;
        }
        refreshStatuses();
        autoRequestShizukuIfEnabled();
    }

    private void autoRequestShizukuIfEnabled() {
        if (shizukuRequestLaunched || !prefs.getBoolean("access_shizuku_enabled", false)) return;
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                shizukuRequestLaunched = true;
                Shizuku.requestPermission(SHIZUKU_REQUEST);
            }
        } catch (Throwable ignored) { }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ThemeManager.createScreenBackground(this, palette));
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(18), 0, dp(18), 0);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(58)));
        TextView back = text("‹", 32, palette.text, false);
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(42), -1));
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ finish(); }});
        TextView title = text(t("Pengaturan", "Settings"), 21, palette.text, true);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(28));
        scroll.addView(body);

        addHeading(body, t("Bahasa / Language", "Language / Bahasa"));
        LinearLayout langCard = card(body);
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langCard.addView(langRow, new LinearLayout.LayoutParams(-1, dp(42)));
        boolean isEn = Lang.isEn(this);
        TextView idBtn = text("Indonesia", 13, !isEn ? palette.onPrimary : palette.text, true);
        idBtn.setGravity(Gravity.CENTER);
        idBtn.setBackground(round(!isEn ? palette.primary : palette.raisedCard, dp(12)));
        LinearLayout.LayoutParams idLp = new LinearLayout.LayoutParams(0, -1, 1f);
        idLp.rightMargin = dp(8);
        langRow.addView(idBtn, idLp);
        idBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Lang.isEn(SettingsActivity.this)) { Lang.set(SettingsActivity.this, Lang.ID); recreate(); }
            }
        });
        TextView enBtn = text("English", 13, isEn ? palette.onPrimary : palette.text, true);
        enBtn.setGravity(Gravity.CENTER);
        enBtn.setBackground(round(isEn ? palette.primary : palette.raisedCard, dp(12)));
        langRow.addView(enBtn, new LinearLayout.LayoutParams(0, -1, 1f));
        enBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Lang.isEn(SettingsActivity.this)) { Lang.set(SettingsActivity.this, Lang.EN); recreate(); }
            }
        });

        addHeading(body, t("Tampilan & File", "Appearance & Files"));
        addAction(body, t("Kustomisasi tampilan", "Customize appearance"), t("Ubah tema dan warna aksen", "Change theme and accent color"), t("Buka", "Open"), new Runnable(){
            @Override public void run(){ startActivity(new Intent(SettingsActivity.this, MainActivity.class).putExtra("open_appearance", true)); }
        });
        addAction(body, t("Manajer file", "File Manager"), t("Download, folder OBB, file ZIP dan PAK", "Downloads, OBB folder, ZIP and PAK files"), t("Buka", "Open"), new Runnable(){
            @Override public void run(){ startActivity(new Intent(SettingsActivity.this, FileManagerActivity.class)); }
        });

        addHeading(body, t("Izin akses", "Access Permissions"));
        LinearLayout accessCard = card(body);
        shizukuStatus = addStatus(accessCard, "Shizuku", t("Memeriksa status…", "Checking status…"));
        shizukuSwitch = new Switch(this);
        shizukuSwitch.setText(t("Gunakan Shizuku", "Use Shizuku")); shizukuSwitch.setTextColor(palette.text);
        shizukuSwitch.setChecked(prefs.getBoolean("access_shizuku_enabled", false));
        accessCard.addView(shizukuSwitch, new LinearLayout.LayoutParams(-1, dp(50)));
        shizukuSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                prefs.edit().putBoolean("access_shizuku_enabled", checked).apply();
                if (checked) requestShizukuPermission();
                refreshStatuses();
            }
        });
        addPlainButton(accessCard, t("Buka / pasang Shizuku", "Open / install Shizuku"), new Runnable(){ @Override public void run(){ openShizuku(); }});
        addPlainButton(accessCard, t("Minta izin Shizuku", "Request Shizuku permission"), new Runnable(){ @Override public void run(){ requestShizukuPermission(); }});

        rootStatus = addStatus(accessCard, "Root", t("Belum diperiksa", "Not checked yet"));
        rootSwitch = new Switch(this);
        rootSwitch.setText(t("Gunakan akses Root", "Use Root access")); rootSwitch.setTextColor(palette.text);
        rootSwitch.setChecked(prefs.getBoolean("access_root_enabled", false));
        accessCard.addView(rootSwitch, new LinearLayout.LayoutParams(-1, dp(50)));
        rootSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                if (updatingSwitches) return;
                if (!checked) { prefs.edit().putBoolean("access_root_enabled", false).apply(); refreshStatuses(); }
                else testRootAndSet(true);
            }
        });
        addPlainButton(accessCard, t("Cek akses Root", "Check Root access"), new Runnable(){ @Override public void run(){ testRootAndSet(false); }});

        storageStatus = addStatus(accessCard, t("Akses semua file", "All files access"), t("Memeriksa…", "Checking…"));
        addPlainButton(accessCard, t("Beri akses semua file", "Grant all files access"), new Runnable(){ @Override public void run(){ requestStorageAccess(); }});
        notificationStatus = addStatus(accessCard, t("Notifikasi", "Notifications"), t("Memeriksa…", "Checking…"));
        addPlainButton(accessCard, t("Beri / tes izin notifikasi", "Grant / test notification permission"), new Runnable(){ @Override public void run(){ requestNotificationAccess(); }});

        addHeading(body, t("Folder aplikasi", "App Storage"));
        TextView path = text(t("Folder OBB aplikasi:\n", "App OBB folder:\n") + getObbRoot().getAbsolutePath(), 13, palette.secondaryText, false);
        path.setPadding(dp(16), dp(14), dp(16), dp(14));
        path.setBackground(round(palette.card, dp(18)));
        body.addView(path, new LinearLayout.LayoutParams(-1, -2));
        TextView note = text(t(
            "Shizuku dan root bekerja terpisah. Akses hanya aktif dengan persetujuan pengguna. Akses folder sistem yang dilindungi bergantung pada versi Android.",
            "Shizuku and root work independently. Access is only enabled with user approval. Protected system folder access depends on Android version."
        ), 12, palette.secondaryText, false);
        note.setPadding(dp(4), dp(14), dp(4), 0);
        body.addView(note);
        BottomNavigationBar.attach(this, root, 2, palette);
        setContentView(root);
        ThemeManager.applySystemBars(this, palette);
        BottomNavigationBar.update(root, 2, palette);
    }

    private File getObbRoot() {
        File dir = getObbDir();
        if (dir == null) dir = new File(Environment.getExternalStorageDirectory(), "Android/obb/" + getPackageName());
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void refreshStatuses() {
        boolean shizukuRunning = false, shizukuAllowed = false;
        int uid = -1;
        try {
            shizukuRunning = Shizuku.pingBinder();
            if (shizukuRunning) {
                shizukuAllowed = !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
                if (shizukuAllowed) uid = Shizuku.getUid();
            }
        } catch (Throwable ignored) { }
        if (shizukuStatus != null) {
            String s = !shizukuRunning ? t("Shizuku tidak berjalan", "Shizuku not running")
                : !shizukuAllowed ? t("Terhubung · menunggu izin", "Connected · awaiting permission")
                : (uid == 0 ? t("Siap · Root UID 0", "Ready · Root UID 0") : t("Siap · ADB UID ", "Ready · ADB UID ") + uid);
            shizukuStatus.setText("Shizuku\n" + s);
        }
        if (rootStatus != null) {
            boolean enabled = prefs.getBoolean("access_root_enabled", false);
            rootStatus.setText("Root\n" + (uid == 0 && shizukuAllowed ? t("Root via Shizuku siap", "Root via Shizuku ready")
                : enabled ? t("Akses root aktif", "Standalone root active")
                : rootDetected ? t("su ditemukan · nonaktif", "su found · disabled")
                : t("Akses su nonaktif", "Standalone su disabled")));
        }
        if (rootSwitch != null && rootSwitch.isChecked() != prefs.getBoolean("access_root_enabled", false)) {
            updatingSwitches = true;
            rootSwitch.setChecked(prefs.getBoolean("access_root_enabled", false));
            updatingSwitches = false;
        }
        if (storageStatus != null) storageStatus.setText(t("Akses semua file\n", "All files access\n") + (hasStorageAccess() ? t("Diizinkan", "Granted") : t("Perlu izin", "Permission required")));
        if (notificationStatus != null) notificationStatus.setText(t("Notifikasi\n", "Notifications\n") + (hasNotificationAccess() ? t("Diizinkan", "Granted") : t("Perlu izin", "Permission required")));
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        if (Build.VERSION.SDK_INT >= 23) return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        return true;
    }
    private boolean hasNotificationAccess() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorageAccess() {
        if (hasStorageAccess()) { toast(t("Akses semua file sudah aktif.", "All files access already granted.")); return; }
        if (Build.VERSION.SDK_INT >= 30) {
            try { startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())), STORAGE_REQUEST); }
            catch (Exception e) { startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), STORAGE_REQUEST); }
        } else if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_REQUEST);
        }
    }

    private void requestNotificationAccess() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_REQUEST);
            return;
        }
        showTestNotification();
    }

    private void showTestNotification() {
        if (!hasNotificationAccess()) { toast(t("Izin notifikasi belum diberikan.", "Notification permission not granted.")); return; }
        NotificationManager nm = (NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("akira_status", "Akira Loader", NotificationManager.IMPORTANCE_DEFAULT));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "akira_status") : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_notify_more).setContentTitle("Akira Loader").setContentText(t("Izin notifikasi berfungsi.", "Notification permission is working.")).setAutoCancel(true);
        nm.notify(1103, b.build());
        toast(t("Notifikasi tes dikirim.", "Test notification sent."));
    }

    private void requestShizukuPermission() {
        shizukuRequestLaunched = false;
        try {
            if (!Shizuku.pingBinder()) { openShizuku(); toast(t("Jalankan layanan di aplikasi Shizuku terlebih dahulu.", "Start the service in Shizuku app first.")); return; }
            if (Shizuku.isPreV11()) { toast(t("Butuh Shizuku API v11 atau lebih baru.", "Shizuku API v11 or newer required.")); return; }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) { prefs.edit().putBoolean("access_shizuku_enabled", true).apply(); refreshStatuses(); toast(t("Izin Shizuku sudah diberikan.", "Shizuku permission already granted.")); }
            else { shizukuRequestLaunched = true; Shizuku.requestPermission(SHIZUKU_REQUEST); }
        } catch (Throwable e) { toast(t("Gagal terhubung ke Shizuku: ", "Shizuku connection failed: ") + e.getMessage()); }
    }

    private void openShizuku() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (launch != null) startActivity(launch);
            else startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")));
        } catch (Exception e) { toast(t("Gagal membuka Shizuku.", "Could not open Shizuku.")); }
    }

    private void testRootAndSet(final boolean enableWhenGranted) {
        if (rootStatus != null) rootStatus.setText("Root\n" + t("Memeriksa…", "Checking…"));
        new Thread(new Runnable(){ @Override public void run(){
            boolean granted = false; String output = "";
            try {
                Process p = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
                BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                String line; StringBuilder b = new StringBuilder(); while ((line = r.readLine()) != null) b.append(line).append('\n');
                int code = p.waitFor(); output = b.toString(); granted = code == 0 && output.contains("uid=0");
            } catch (Exception ignored) { }
            final boolean ok = granted; final String result = output;
            runOnUiThread(new Runnable(){ @Override public void run(){
                rootDetected = ok;
                if (enableWhenGranted && ok) prefs.edit().putBoolean("access_root_enabled", true).apply();
                else if (enableWhenGranted) { prefs.edit().putBoolean("access_root_enabled", false).apply(); rootSwitch.setChecked(false); }
                rootStatus.setText("Root\n" + (ok ? t("Akses root diberikan (UID 0)", "Root access granted (UID 0)") : t("Tidak ada izin root / su tidak tersedia", "No root access / su unavailable")));
                if (!ok && result.length() > 0) toast(t("Akses root ditolak.", "Root access denied."));
                refreshStatuses();
            }});
        }}).start();
    }

    private void addHeading(LinearLayout parent, String value) {
        TextView t = text(value, 16, palette.text, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(20); lp.bottomMargin = dp(10);
        parent.addView(t, lp);
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(16), dp(12), dp(16), dp(12)); c.setBackground(round(palette.card, dp(22)));
        parent.addView(c, new LinearLayout.LayoutParams(-1, -2)); return c;
    }
    private TextView addStatus(LinearLayout parent, String heading, String value) {
        TextView t = text(heading + "\n" + value, 14, palette.text, true); t.setPadding(0, dp(8), 0, dp(8)); parent.addView(t, new LinearLayout.LayoutParams(-1, -2)); return t;
    }
    private void addPlainButton(LinearLayout parent, String value, final Runnable action) {
        TextView t = text(value, 14, palette.primary, true); t.setGravity(Gravity.CENTER_VERTICAL); t.setPadding(0, dp(11), 0, dp(11)); t.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ action.run(); }}); parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }
    private void addAction(LinearLayout parent, String heading, String sub, String action, final Runnable run) {
        LinearLayout c = card(parent); TextView h = text(heading, 15, palette.text, true); c.addView(h); TextView d = text(sub, 12, palette.secondaryText, false); LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2); dl.topMargin = dp(4); c.addView(d, dl); addPlainButton(c, action, run);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams)c.getLayoutParams(); lp.bottomMargin = dp(8); c.setLayoutParams(lp);
    }
    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); t.setIncludeFontPadding(true); return t;
    }
    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d;
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        refreshStatuses();
        if (requestCode == NOTIFICATION_REQUEST && hasNotificationAccess()) showTestNotification();
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) { super.onActivityResult(requestCode, resultCode, data); refreshStatuses(); }
}
