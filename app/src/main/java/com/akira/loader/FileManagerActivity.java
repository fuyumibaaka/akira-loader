package com.akira.loader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import rikka.shizuku.Shizuku;

public class FileManagerActivity extends Activity {
    private LinearLayout root, list;
    private TextView pathText, pasteButton;
    private File currentDir, downloadsDir, obbDir, storageRoot;
    private String pendingMovePath;
    private IPrivilegedFileService privileged;
    private Shizuku.UserServiceArgs userServiceArgs;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            privileged = IPrivilegedFileService.Stub.asInterface(binder); refreshList();
        }
        @Override public void onServiceDisconnected(ComponentName name) { privileged = null; refreshList(); }
    };

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ThemeManager.Palette startupPalette = ThemeManager.get(this);
        ThemeManager.applySystemBars(this, startupPalette);
        storageRoot = Environment.getExternalStorageDirectory();
        downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        obbDir = getObbDir(); if (obbDir == null) obbDir = new File(storageRoot, "Android/obb/" + getPackageName());
        if (!obbDir.exists()) obbDir.mkdirs();
        currentDir = downloadsDir;
        buildUi();
        bindPrivilegedService();
        refreshList();
    }

    @Override protected void onDestroy() {
        if (userServiceArgs != null) {
            try { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }

    private void buildUi() {
        ThemeManager.Palette p = ThemeManager.get(this);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackground(ThemeManager.createScreenBackground(this, p));
        LinearLayout toolbar = new LinearLayout(this); toolbar.setGravity(Gravity.CENTER_VERTICAL); toolbar.setPadding(dp(14), 0, dp(14), 0);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(56)));
        TextView back = text("‹", 32, p.text, false); back.setGravity(Gravity.CENTER); toolbar.addView(back, new LinearLayout.LayoutParams(dp(40), -1));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        TextView title = text(Lang.t(this, "Manajer File", "File Manager"), 19, p.text, true); toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView refresh = text("↻", 24, p.primary, true); refresh.setGravity(Gravity.CENTER); toolbar.addView(refresh, new LinearLayout.LayoutParams(dp(42), -1)); refresh.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { refreshList(); } });

        LinearLayout quick = new LinearLayout(this); quick.setPadding(dp(12), dp(6), dp(12), dp(6));
        root.addView(quick, new LinearLayout.LayoutParams(-1, dp(48)));
        addQuick(quick, Lang.t(this, "Download", "Downloads"), new Runnable() { @Override public void run() { navigate(downloadsDir); } });
        addQuick(quick, "Akira OBB", new Runnable() { @Override public void run() { navigate(obbDir); } });
        addQuick(quick, Lang.t(this, "Penyimpanan", "Storage"), new Runnable() { @Override public void run() { navigate(storageRoot); } });
        addQuick(quick, Lang.t(this, "+ Folder", "+ Folder"), new Runnable() { @Override public void run() { createFolder(); } });
        pathText = text("", 12, p.secondaryText, false); pathText.setPadding(dp(16), dp(8), dp(16), dp(8)); root.addView(pathText, new LinearLayout.LayoutParams(-1, -2));
        pasteButton = text(Lang.t(this, "Pindah ke sini", "Move here"), 14, p.onPrimary, true); pasteButton.setGravity(Gravity.CENTER); pasteButton.setBackground(round(p.primary, dp(22))); pasteButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams pasteLp = new LinearLayout.LayoutParams(-1, dp(42)); pasteLp.setMargins(dp(14), dp(3), dp(14), dp(6)); root.addView(pasteButton, pasteLp);
        pasteButton.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pastePendingMove(); } });
        ScrollView scroll = new ScrollView(this); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(dp(12), dp(4), dp(12), dp(24)); scroll.addView(list);
        BottomNavigationBar.attach(this, root, 2, p);
        setContentView(root);
    }

    private void bindPrivilegedService() {
        try {
            if (getSharedPreferences("akira_access", MODE_PRIVATE).getBoolean("access_shizuku_enabled", false)
                    && Shizuku.pingBinder() && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                userServiceArgs = new Shizuku.UserServiceArgs(new ComponentName(this, PrivilegedFileService.class)).tag("akira-file-ops").version(1).processNameSuffix("fileops").daemon(false);
                Shizuku.bindUserService(userServiceArgs, serviceConnection);
            }
        } catch (Throwable ignored) { privileged = null; }
    }

    private void refreshList() {
        if (list == null) return;
        list.removeAllViews(); pathText.setText(currentDir.getAbsolutePath());
        String[] entries = null;
        if (privileged != null) {
            try { entries = privileged.list(currentDir.getAbsolutePath()); } catch (Exception ignored) { privileged = null; }
        }
        if (entries != null) {
            if (entries.length == 0) addEmpty(Lang.t(this, "Folder ini kosong.", "This folder is empty."));
            for (String entry : entries) {
                if (entry == null) continue;
                int sep = entry.indexOf('\u0001'); if (sep < 1) continue;
                addEntry(new File(entry.substring(sep + 1)), entry.charAt(0) == 'D');
            }
            return;
        }
        File[] files = currentDir.listFiles();
        if (files == null && getSharedPreferences("akira_access", MODE_PRIVATE).getBoolean("access_root_enabled", false)) {
            String[] rootEntries = RootFileAccess.list(currentDir.getAbsolutePath());
            if (rootEntries != null) {
                for (String entry : rootEntries) {
                    int sep = entry.indexOf('\u0001');
                    if (sep > 0) addEntry(new File(entry.substring(sep + 1)), entry.charAt(0) == 'D');
                }
                return;
            }
        }
        if (files == null) { addEmpty(Lang.t(this, "Folder tidak bisa dibaca. Beri izin akses semua file atau aktifkan Shizuku di Pengaturan.", "Cannot read this folder. Grant all files access or enable Shizuku in Settings.")); return; }
        List<File> sorted = new ArrayList<File>(); Collections.addAll(sorted, files);
        Collections.sort(sorted, new Comparator<File>() { @Override public int compare(File a, File b) { if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1; return a.getName().compareToIgnoreCase(b.getName()); }});
        if (sorted.isEmpty()) addEmpty(Lang.t(this, "Folder ini kosong.", "This folder is empty."));
        for (File f : sorted) addEntry(f, f.isDirectory());
    }

    private void addEntry(final File file, final boolean directory) {
        ThemeManager.Palette p = ThemeManager.get(this);
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12), dp(10), dp(10), dp(10)); row.setBackground(round(p.card, dp(15)));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2); rowLp.bottomMargin = dp(7); list.addView(row, rowLp);
        TextView icon = text(directory ? "▰" : (file.getName().toLowerCase().endsWith(".zip") ? "▣" : file.getName().toLowerCase().endsWith(".pak") ? "◆" : "▤"), 20, p.primary, true);
        row.addView(icon, new LinearLayout.LayoutParams(dp(32), -2));
        LinearLayout words = new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL); row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = text(file.getName(), 14, p.text, true); name.setMaxLines(2); words.addView(name);
        String hint = directory ? Lang.t(this, "Folder", "Folder") : file.getName().toLowerCase().endsWith(".pak") ? Lang.t(this, "File PAK", "PAK file") : file.getName().toLowerCase().endsWith(".zip") ? Lang.t(this, "Arsip ZIP · Bisa diekstrak", "ZIP archive · Extractable") : sizeHint(file.length());
        TextView detail = text(hint, 11, p.secondaryText, false); words.addView(detail);
        row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (directory) navigate(file); else showFileActions(file, false); } });
        row.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { showFileActions(file, directory); return true; } });
    }

    private void showFileActions(final File file, final boolean directory) {
        final List<String> actions = new ArrayList<String>();
        actions.add(Lang.t(this, "Buka / masuk folder", "Open / enter folder")); actions.add(Lang.t(this, "Ubah nama", "Rename")); actions.add(Lang.t(this, "Pindah ke folder lain", "Move to another folder")); actions.add(Lang.t(this, "Pindah ke Akira OBB", "Move to Akira OBB"));
        if (!directory && file.getName().toLowerCase().endsWith(".zip")) actions.add(Lang.t(this, "Ekstrak ZIP ke Akira OBB", "Extract ZIP to Akira OBB"));
        actions.add(Lang.t(this, "Hapus", "Delete"));
        new AlertDialog.Builder(this).setTitle(file.getName()).setItems(actions.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface dialog, int which) {
                String action = actions.get(which);
                if (which == 0) { if (directory) navigate(file); else Toast.makeText(FileManagerActivity.this, Lang.t(FileManagerActivity.this, "Jenis file ini tidak bisa dibuka di dalam aplikasi.", "This file type cannot be opened inside the app."), Toast.LENGTH_SHORT).show(); }
                else if (action.equals(Lang.t(FileManagerActivity.this, "Ubah nama", "Rename"))) renameFile(file);
                else if (action.equals(Lang.t(FileManagerActivity.this, "Pindah ke folder lain", "Move to another folder"))) { pendingMovePath = file.getAbsolutePath(); pasteButton.setVisibility(View.VISIBLE); Toast.makeText(FileManagerActivity.this, Lang.t(FileManagerActivity.this, "Buka folder tujuan lalu ketuk 'Pindah ke sini'.", "Open the target folder and tap 'Move here'."), Toast.LENGTH_LONG).show(); }
                else if (action.equals(Lang.t(FileManagerActivity.this, "Pindah ke Akira OBB", "Move to Akira OBB"))) moveFile(file, obbDir);
                else if (action.contains("ZIP")) extractZip(file, obbDir);
                else if (action.equals(Lang.t(FileManagerActivity.this, "Hapus", "Delete"))) confirmDelete(file);
            }
        }).show();
    }

    private void createFolder() {
        final EditText input = new EditText(this); input.setSingleLine(true); input.setHint(Lang.t(this, "Nama folder", "Folder name"));
        new AlertDialog.Builder(this).setTitle(Lang.t(this, "Folder baru", "New folder")).setView(input).setNegativeButton(Lang.t(this, "Batal", "Cancel"), null).setPositiveButton(Lang.t(this, "Buat", "Create"), new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                String name = input.getText().toString().trim(); if (name.length() == 0 || name.contains("/") || name.contains("\\")) { toast(Lang.t(FileManagerActivity.this, "Masukkan nama folder yang valid.", "Enter a valid folder name.")); return; }
                File target = new File(currentDir, name); boolean ok = false;
                try { ok = privileged != null ? privileged.mkdir(target.getAbsolutePath()) : target.mkdirs(); } catch (Exception ignored) { }
                if (!ok && rootEnabled()) ok = RootFileAccess.mkdir(target.getAbsolutePath());
                toast(ok ? Lang.t(FileManagerActivity.this, "Folder dibuat.", "Folder created.") : Lang.t(FileManagerActivity.this, "Gagal membuat folder.", "Failed to create folder.")); refreshList();
            }
        }).show();
    }

    private void renameFile(final File file) {
        final EditText input = new EditText(this); input.setSingleLine(true); input.setText(file.getName());
        new AlertDialog.Builder(this).setTitle(Lang.t(this, "Ubah nama", "Rename")).setView(input).setNegativeButton(Lang.t(this, "Batal", "Cancel"), null).setPositiveButton(Lang.t(this, "Simpan", "Save"), new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                boolean ok = false; String newName = input.getText().toString().trim();
                try { ok = privileged != null ? privileged.rename(file.getAbsolutePath(), newName) : renameLocal(file, newName); } catch (Exception ignored) { }
                if (!ok && rootEnabled()) ok = RootFileAccess.rename(file.getAbsolutePath(), newName);
                toast(ok ? Lang.t(FileManagerActivity.this, "Nama diubah.", "Renamed.") : Lang.t(FileManagerActivity.this, "Gagal mengubah nama.", "Failed to rename.")); refreshList();
            }
        }).show();
    }

    private boolean renameLocal(File file, String name) {
        if (name.length() == 0 || name.contains("/") || name.contains("\\")) return false;
        File dest = new File(file.getParentFile(), name); return !dest.exists() && file.renameTo(dest);
    }

    private void confirmDelete(final File file) {
        new AlertDialog.Builder(this).setTitle(Lang.t(this, "Hapus?", "Delete?")).setMessage(file.getName() + Lang.t(this, " akan dihapus permanen.", " will be permanently deleted.")).setNegativeButton(Lang.t(this, "Batal", "Cancel"), null).setPositiveButton(Lang.t(this, "Hapus", "Delete"), new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                boolean ok = false; try { ok = privileged != null ? privileged.delete(file.getAbsolutePath()) : deleteLocal(file); } catch (Exception ignored) { }
                if (!ok && rootEnabled()) ok = RootFileAccess.delete(file.getAbsolutePath());
                toast(ok ? Lang.t(FileManagerActivity.this, "Dihapus.", "Deleted.") : Lang.t(FileManagerActivity.this, "Gagal menghapus.", "Failed to delete.")); refreshList();
            }
        }).show();
    }

    private boolean deleteLocal(File file) {
        if (file.isDirectory()) { File[] children = file.listFiles(); if (children != null) for (File child : children) if (!deleteLocal(child)) return false; }
        return file.delete();
    }

    private void pastePendingMove() {
        if (pendingMovePath == null) return;
        File source = new File(pendingMovePath); moveFile(source, currentDir); pendingMovePath = null; pasteButton.setVisibility(View.GONE);
    }

    private void moveFile(File source, File destination) {
        if (source.getAbsolutePath().equals(destination.getAbsolutePath()) || destination.getAbsolutePath().startsWith(source.getAbsolutePath() + File.separator)) { toast(Lang.t(this, "Folder tidak bisa dipindah ke dalam dirinya sendiri.", "Cannot move a folder into itself.")); return; }
        boolean ok = false;
        try { ok = privileged != null ? privileged.move(source.getAbsolutePath(), destination.getAbsolutePath()) : moveLocal(source, destination); } catch (Exception ignored) { }
        if (!ok && rootEnabled()) ok = RootFileAccess.move(source.getAbsolutePath(), destination.getAbsolutePath());
        toast(ok ? Lang.t(this, "Pemindahan selesai.", "Move completed.") : Lang.t(this, "Gagal memindahkan. Periksa izin.", "Move failed. Check permissions.")); refreshList();
    }

    private boolean moveLocal(File source, File destinationDirectory) {
        if (!destinationDirectory.exists() && !destinationDirectory.mkdirs()) return false;
        File dest = new File(destinationDirectory, source.getName()); if (dest.exists()) return false;
        if (source.renameTo(dest)) return true;
        if (source.isDirectory()) return false;
        try {
            FileInputStream in = new FileInputStream(source); FileOutputStream out = new FileOutputStream(dest); byte[] b = new byte[32768]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n); in.close(); out.close(); return source.delete();
        } catch (Exception e) { if (dest.exists()) dest.delete(); return false; }
    }

    private void extractZip(final File zip, final File destination) {
        toast(Lang.t(this, "Mengekstrak ZIP…", "Extracting ZIP…"));
        new android.os.AsyncTask<Void, Void, String>() {
            @Override protected String doInBackground(Void... ignored) {
                try {
                    if (privileged != null) return privileged.extractZip(zip.getAbsolutePath(), destination.getAbsolutePath());
                    return extractLocal(zip, destination);
                } catch (Exception e) { return "ERROR"; }
            }
            @Override protected void onPostExecute(String result) {
                if (result == null || result.equals("ERROR")) { toast(Lang.t(FileManagerActivity.this, "Gagal mengekstrak ZIP.", "Failed to extract ZIP.")); return; }
                String[] values = result.split("\\|");
                int count = values.length > 0 ? parseInt(values[0]) : 0;
                int pak = values.length > 1 ? parseInt(values[1]) : 0;
                toast(Lang.t(FileManagerActivity.this, "ZIP diekstrak. File: ", "ZIP extracted. Files: ") + count + " · PAK: " + pak + "\n" + destination.getAbsolutePath());
                postExtractionNotification(count, pak);
                refreshList();
            }
        }.execute();
    }

    private String extractLocal(File zip, File destination) {
        int count = 0, pak = 0; byte[] buffer = new byte[32768];
        try {
            if (!destination.exists()) destination.mkdirs();
            String root = destination.getCanonicalPath() + File.separator;
            ZipInputStream in = new ZipInputStream(new FileInputStream(zip)); ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                File outFile = new File(destination, entry.getName()); String out = outFile.getCanonicalPath();
                if (!out.startsWith(root) && !out.equals(destination.getCanonicalPath())) { in.closeEntry(); continue; }
                if (entry.isDirectory()) outFile.mkdirs();
                else {
                    File parent = outFile.getParentFile(); if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream stream = new FileOutputStream(outFile); int n; while ((n = in.read(buffer)) > 0) stream.write(buffer, 0, n); stream.flush(); stream.close(); count++;
                    if (outFile.getName().toLowerCase().endsWith(".pak")) pak++;
                }
                in.closeEntry();
            }
            in.close(); return count + "|" + pak;
        } catch (Exception e) { return "ERROR"; }
    }

    private boolean rootEnabled() {
        return getSharedPreferences("akira_access", MODE_PRIVATE).getBoolean("access_root_enabled", false);
    }

    private void postExtractionNotification(int files, int pak) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        android.app.NotificationManager manager = (android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new android.app.NotificationChannel("akira_status", "Akira Loader", android.app.NotificationManager.IMPORTANCE_DEFAULT));
        }
        android.app.Notification.Builder builder = android.os.Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, "akira_status")
                : new android.app.Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle(Lang.t(this, "Ekstraksi ZIP selesai", "ZIP extraction complete"))
                .setContentText(files + Lang.t(this, " file diekstrak · ", " files extracted · ") + pak + Lang.t(this, " file PAK ditemukan", " PAK files found"))
                .setAutoCancel(true);
        manager.notify((int)(System.currentTimeMillis() & 0x7fffffff), builder.build());
    }

    private int parseInt(String value) { try { return Integer.parseInt(value); } catch (Exception e) { return 0; } }
    private void navigate(File directory) {
        if (directory == null) { toast(Lang.t(this, "Gagal membuka folder.", "Could not open folder.")); return; }
        boolean isDir = directory.isDirectory();
        try { if (!isDir && privileged != null) isDir = privileged.isDirectory(directory.getAbsolutePath()); } catch (Exception ignored) { }
        if (!isDir && rootEnabled()) isDir = RootFileAccess.isDirectory(directory.getAbsolutePath());
        if (isDir) { currentDir = directory; refreshList(); }
        else toast(Lang.t(this, "Gagal membuka folder.", "Could not open folder."));
    }
    @Override public void onBackPressed() {
        if (pendingMovePath != null) { pendingMovePath = null; pasteButton.setVisibility(View.GONE); }
        else if (currentDir != null && !currentDir.equals(storageRoot)) { File parent = currentDir.getParentFile(); if (parent != null) currentDir = parent; else currentDir = storageRoot; refreshList(); }
        else super.onBackPressed();
    }

    private void addQuick(LinearLayout row, String title, final Runnable action) {
        TextView v = text(title, 12, ThemeManager.get(this).primary, true); v.setGravity(Gravity.CENTER); v.setPadding(dp(6), 0, dp(6), 0); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); row.addView(v, lp); v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View view) { action.run(); } });
    }
    private void addEmpty(String message) {
        TextView t = text(message + Lang.t(this, "\n\nKetuk untuk Izin / Pengaturan.", "\n\nTap for Permissions / Settings."), 13, ThemeManager.get(this).secondaryText, false);
        t.setPadding(dp(10), dp(18), dp(10), dp(18));
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(FileManagerActivity.this, SettingsActivity.class)); } });
        list.addView(t);
    }
    private String sizeHint(long bytes) { if (bytes >= 1048576) return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0); if (bytes >= 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0); return bytes + " B"; }
    private TextView text(String s, float size, int color, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t; }
    private android.graphics.drawable.GradientDrawable round(int color, int radius) { android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d; }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
