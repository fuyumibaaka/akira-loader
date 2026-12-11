package com.akira.loader;

import android.os.RemoteException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Runs inside the user-approved Shizuku process (ADB shell or root identity). */
public class PrivilegedFileService extends IPrivilegedFileService.Stub {
    @Override public void destroy() { System.exit(0); }
    @Override public void exit() { destroy(); }

    @Override public String[] list(String path) throws RemoteException {
        File dir = new File(path);
        File[] files = dir.listFiles();
        if (files == null) return new String[0];
        List<File> sorted = new ArrayList<File>();
        Collections.addAll(sorted, files);
        Collections.sort(sorted, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        String[] result = new String[sorted.size()];
        for (int i = 0; i < sorted.size(); i++) {
            File f = sorted.get(i);
            result[i] = (f.isDirectory() ? "D" : "F") + "\u0001" + f.getAbsolutePath();
        }
        return result;
    }

    @Override public boolean isDirectory(String path) throws RemoteException {
        return new File(path).isDirectory();
    }

    @Override public boolean mkdir(String path) throws RemoteException {
        File dir = new File(path);
        return dir.isDirectory() || dir.mkdirs();
    }

    @Override public boolean rename(String path, String newName) throws RemoteException {
        if (newName == null || newName.trim().length() == 0 || newName.contains("/") || newName.contains("\\")) return false;
        File source = new File(path);
        File parent = source.getParentFile();
        if (parent == null) return false;
        File target = new File(parent, newName.trim());
        return !target.exists() && source.renameTo(target);
    }

    @Override public boolean delete(String path) throws RemoteException {
        return deleteRecursive(new File(path));
    }

    private boolean deleteRecursive(File f) {
        if (!f.exists()) return true;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File child : children) if (!deleteRecursive(child)) return false;
        }
        return f.delete();
    }

    @Override public boolean move(String sourcePath, String destinationDirectory) throws RemoteException {
        File source = new File(sourcePath);
        File destDir = new File(destinationDirectory);
        if (!source.exists() || !destDir.isDirectory()) return false;
        File dest = new File(destDir, source.getName());
        try {
            if (dest.exists() || dest.getCanonicalPath().startsWith(source.getCanonicalPath() + File.separator)) return false;
        } catch (Exception e) { return false; }
        if (source.renameTo(dest)) return true;
        if (source.isDirectory()) {
            if (!copyDirectory(source, dest)) return false;
        } else if (!copyFile(source, dest)) return false;
        return deleteRecursive(source);
    }

    private boolean copyDirectory(File source, File destination) {
        if (!destination.mkdirs() && !destination.isDirectory()) return false;
        File[] children = source.listFiles();
        if (children == null) return false;
        for (File child : children) {
            File target = new File(destination, child.getName());
            if (child.isDirectory()) { if (!copyDirectory(child, target)) return false; }
            else if (!copyFile(child, target)) return false;
        }
        return true;
    }

    private boolean copyFile(File source, File destination) {
        try {
            FileInputStream in = new FileInputStream(source);
            FileOutputStream out = new FileOutputStream(destination);
            byte[] buffer = new byte[32768]; int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            in.close(); out.flush(); out.close(); return true;
        } catch (Exception e) { return false; }
    }

    @Override public String extractZip(String zipPath, String destinationDirectory) throws RemoteException {
        File zip = new File(zipPath);
        File destination = new File(destinationDirectory);
        if (!zip.isFile() || !destination.exists() && !destination.mkdirs()) return "ERROR";
        int extracted = 0, pak = 0;
        byte[] buffer = new byte[32768];
        try {
            String canonicalRoot = destination.getCanonicalPath() + File.separator;
            ZipInputStream in = new ZipInputStream(new FileInputStream(zip));
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                File outFile = new File(destination, entry.getName());
                String canonicalOut = outFile.getCanonicalPath();
                if (!canonicalOut.startsWith(canonicalRoot) && !canonicalOut.equals(destination.getCanonicalPath())) {
                    in.closeEntry(); continue;
                }
                if (entry.isDirectory()) outFile.mkdirs();
                else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream out = new FileOutputStream(outFile);
                    int n; while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                    out.flush(); out.close(); extracted++;
                    if (outFile.getName().toLowerCase(java.util.Locale.US).endsWith(".pak")) pak++;
                }
                in.closeEntry();
            }
            in.close();
            return extracted + "|" + pak;
        } catch (Exception e) { return "ERROR"; }
    }

    @Override public boolean exists(String path) throws RemoteException {
        return path != null && new File(path).exists();
    }

    @Override public String readTextFile(String path) throws RemoteException {
        if (path == null) return null;
        File file = new File(path);
        if (!file.isFile()) return null;
        try {
            FileInputStream in = new FileInputStream(file);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int count;
            while ((count = in.read(buffer)) > 0) out.write(buffer, 0, count);
            in.close();
            return new String(out.toByteArray(), java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) { return null; }
    }

    @Override public String findFile(String root, String name, int maxDepth) throws RemoteException {
        return findFileRecursive(new File(root), name, maxDepth);
    }

    @Override public long getFileSize(String path) throws RemoteException {
        if (path == null) return -1L;
        File file = new File(path);
        return file.isFile() ? file.length() : -1L;
    }

    /** Returns the uncompressed size of the first .pak entry in the selected ZIP. */
    @Override public long getZipPakSize(String zipPath) throws RemoteException {
        if (zipPath == null) return -1L;
        java.util.zip.ZipFile zip = null;
        try {
            zip = new java.util.zip.ZipFile(new File(zipPath));
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                java.util.zip.ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().toLowerCase(java.util.Locale.US).endsWith(".pak")) {
                    return entry.getSize();
                }
            }
            return -1L;
        } catch (Exception e) {
            return -1L;
        } finally {
            if (zip != null) try { zip.close(); } catch (Exception ignored) { }
        }
    }

    /** Finds only ZIP archives that actually contain LuaSafe.sum at any archive depth. */
    @Override public String findZipWithSum(String root, int maxDepth) throws RemoteException {
        return findZipWithSumRecursive(new File(root), maxDepth);
    }

    private String findZipWithSumRecursive(File dir, int depth) {
        if (dir == null || depth < 0 || !dir.isDirectory()) return null;
        File[] children = dir.listFiles();
        if (children == null) return null;
        for (File child : children) {
            if (child.isFile() && child.getName().toLowerCase(java.util.Locale.US).endsWith(".zip") && zipContainsSum(child)) return child.getAbsolutePath();
        }
        for (File child : children) if (child.isDirectory()) {
            String found = findZipWithSumRecursive(child, depth - 1);
            if (found != null) return found;
        }
        return null;
    }

    private boolean zipContainsSum(File file) {
        java.util.zip.ZipFile zip = null;
        try {
            zip = new java.util.zip.ZipFile(file);
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (new File(name).getName().equalsIgnoreCase("LuaSafe.sum")) return true;
            }
        } catch (Exception ignored) {
        } finally { if (zip != null) try { zip.close(); } catch (Exception ignored) { } }
        return false;
    }

    @Override public String readZipEntryText(String zipPath, String entryName) throws RemoteException {
        if (zipPath == null || entryName == null) return null;
        java.util.zip.ZipFile zip = null;
        try {
            zip = new java.util.zip.ZipFile(new File(zipPath));
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            java.util.zip.ZipEntry match = null;
            while (entries.hasMoreElements()) {
                java.util.zip.ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && new File(entry.getName()).getName().equalsIgnoreCase(entryName)) { match = entry; break; }
            }
            if (match == null) return null;
            InputStream in = zip.getInputStream(match);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            in.close();
            return new String(out.toByteArray(), java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) { return null; }
        finally { if (zip != null) try { zip.close(); } catch (Exception ignored) { } }
    }

    private String findFileRecursive(File dir, String name, int depth) {
        if (dir == null || depth < 0 || !dir.isDirectory()) return null;
        File[] children = dir.listFiles();
        if (children == null) return null;
        for (File child : children) if (child.isFile() && (name.startsWith("*.") ? child.getName().toLowerCase(java.util.Locale.US).endsWith(name.substring(1).toLowerCase(java.util.Locale.US)) : child.getName().equalsIgnoreCase(name))) return child.getAbsolutePath();
        for (File child : children) if (child.isDirectory()) {
            String found = findFileRecursive(child, name, depth - 1);
            if (found != null) return found;
        }
        return null;
    }

    /** Installs only an archive containing its own LuaSafe.sum. */
    @Override public String installFromZip(String sourceZipPath, String obbZipPath, String manifestPath) throws RemoteException {
        return installFromZipToTarget(sourceZipPath, obbZipPath, manifestPath, null);
    }

    /** Installs an archive containing LuaSafe.sum into targetDirOverride (or [Yol] when override is empty). */
    @Override public String installFromZipToTarget(String sourceZipPath, String obbZipPath, String manifestPath, String targetDirOverride) throws RemoteException {
        File sourceZip = new File(sourceZipPath);
        File obbZip = new File(obbZipPath);
        File manifestOut = new File(manifestPath);
        if (!sourceZip.isFile()) return "ERROR:ZIP_MISSING";
        if (manifestOut.isFile()) {
            String oldManifest = readTextFile(manifestPath);
            if (oldManifest != null && oldManifest.contains("[YolC]")) return "ERROR:ALREADY_INSTALLED";
        }
        java.util.List<String> installed = new java.util.ArrayList<String>();
        java.util.zip.ZipFile zip = null;
        try {
            File parent = obbZip.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) return "ERROR:OBB_FOLDER";
            if (!sourceZip.getCanonicalPath().equals(obbZip.getCanonicalPath())) {
                if (obbZip.exists() && !obbZip.delete()) return "ERROR:OBB_TEMP_EXISTS";
                if (!copyFile(sourceZip, obbZip)) return "ERROR:OBB_COPY";
            }

            zip = new java.util.zip.ZipFile(obbZip);
            java.util.zip.ZipEntry sumEntry = null;
            java.util.Enumeration<? extends java.util.zip.ZipEntry> scan = zip.entries();
            while (scan.hasMoreElements()) {
                java.util.zip.ZipEntry candidate = scan.nextElement();
                if (!candidate.isDirectory() && new File(candidate.getName()).getName().equalsIgnoreCase("LuaSafe.sum")) { sumEntry = candidate; break; }
            }
            // Crucial: never borrow a stale .sum from another OBB folder or a previous install.
            if (sumEntry == null) { zip.close(); zip = null; obbZip.delete(); return "ERROR:SUM_MISSING"; }
            InputStream sumIn = zip.getInputStream(sumEntry);
            java.io.ByteArrayOutputStream sumBytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[32768]; int count;
            while ((count = sumIn.read(buffer)) > 0) sumBytes.write(buffer, 0, count);
            sumIn.close();
            String sumText = new String(sumBytes.toByteArray(), java.nio.charset.Charset.forName("UTF-8"));
            String targetDir = (targetDirOverride != null && targetDirOverride.trim().length() > 0)
                ? targetDirOverride.trim()
                : readSectionFirstValue(sumText, "Yol");
            if (targetDir == null || targetDir.trim().length() == 0) { zip.close(); zip = null; obbZip.delete(); return "ERROR:YOL_MISSING"; }
            targetDir = targetDir.trim();
            File targetRoot = new File(targetDir);
            if (!targetRoot.isAbsolute() || targetRoot.getCanonicalPath().equals("/")) { zip.close(); zip = null; obbZip.delete(); return "ERROR:YOL_INVALID"; }
            if (!targetRoot.exists() && !targetRoot.mkdirs()) { zip.close(); zip = null; obbZip.delete(); return "ERROR:TARGET_FOLDER"; }
            String rootCanonical = targetRoot.getCanonicalPath();
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                java.util.zip.ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || new File(entry.getName()).getName().equalsIgnoreCase("LuaSafe.sum")) continue;
                String cleanName = entry.getName().replace('\\', '/');
                while (cleanName.startsWith("/")) cleanName = cleanName.substring(1);
                File out = new File(targetRoot, cleanName);
                String canonical = out.getCanonicalPath();
                if (!canonical.startsWith(rootCanonical + File.separator)) { zip.close(); zip = null; rollbackInstalled(installed); obbZip.delete(); return "ERROR:ZIP_PATH"; }
                File outParent = out.getParentFile();
                if (outParent != null && !outParent.exists() && !outParent.mkdirs()) { zip.close(); zip = null; rollbackInstalled(installed); obbZip.delete(); return "ERROR:TARGET_FOLDER"; }
                if (out.exists()) { zip.close(); zip = null; rollbackInstalled(installed); obbZip.delete(); return "ERROR:FILE_EXISTS"; }
                InputStream in = zip.getInputStream(entry);
                FileOutputStream outStream = new FileOutputStream(out);
                try { while ((count = in.read(buffer)) > 0) outStream.write(buffer, 0, count); outStream.flush(); }
                finally { try { in.close(); } catch (Exception ignored) { } try { outStream.close(); } catch (Exception ignored) { } }
                installed.add(out.getAbsolutePath());
            }
            zip.close(); zip = null;
            if (installed.isEmpty()) { obbZip.delete(); return "ERROR:NO_PAYLOAD_FILES"; }
            StringBuilder updated = new StringBuilder(sumText.trim());
            if (!sumText.contains("[Yol]")) {
                updated.append("\n\n[Yol]\n").append(targetDir);
            }
            updated.append("\n\n[YolC]\n");
            for (String path : installed) updated.append(path).append('\n');
            File manifestParent = manifestOut.getParentFile();
            if (manifestParent != null && !manifestParent.exists() && !manifestParent.mkdirs()) { rollbackInstalled(installed); obbZip.delete(); return "ERROR:MANIFEST_FOLDER"; }
            FileOutputStream manifestStream = new FileOutputStream(manifestOut);
            manifestStream.write(updated.toString().getBytes(java.nio.charset.Charset.forName("UTF-8")));
            manifestStream.flush(); manifestStream.close();
            if (!sourceZip.getCanonicalPath().equals(obbZip.getCanonicalPath())) {
                obbZip.delete();
            }
            return "OK|" + installed.size();
        } catch (Exception e) {
            rollbackInstalled(installed);
            return "ERROR:" + e.getClass().getSimpleName();
        } finally { if (zip != null) try { zip.close(); } catch (Exception ignored) { } }
    }

    @Override public String uninstallFromManifest(String manifestPath) throws RemoteException {
        File manifest = new File(manifestPath);
        if (!manifest.isFile()) return "ERROR:MANIFEST_MISSING";
        try {
            FileInputStream in = new FileInputStream(manifest);
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) > 0) bytes.write(buffer, 0, n);
            in.close();
            String text = new String(bytes.toByteArray(), java.nio.charset.Charset.forName("UTF-8"));
            java.util.List<String> paths = readSectionValues(text, "YolC");
            int deleted = 0;
            for (String path : paths) {
                File file = new File(path.trim());
                if (!file.isAbsolute()) continue;
                if (file.isFile() && file.delete()) deleted++;
            }
            manifest.delete();
            // Remove only the Akira-managed temporary archive, never parent folders or unrelated files.
            File archive = new File(manifest.getParentFile(), "AkiraLua.zip");
            if (archive.isFile()) archive.delete();
            return "OK|" + deleted;
        } catch (Exception e) { return "ERROR:" + e.getClass().getSimpleName() + ":" + String.valueOf(e.getMessage()); }
    }

    private String readSectionFirstValue(String content, String section) {
        java.util.List<String> values = readSectionValues(content, section);
        return values.isEmpty() ? null : values.get(0);
    }

    private java.util.List<String> readSectionValues(String content, String section) {
        java.util.List<String> result = new java.util.ArrayList<String>();
        boolean active = false;
        if (content == null) return result;
        String cleaned = content.replace("\\uFEFF", "");
        String[] lines = cleaned.split("\\r?\\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("[") ) {
                int close = line.indexOf(']');
                if (close > 0) {
                    String sectionName = line.substring(1, close).trim();
                    active = sectionName.equalsIgnoreCase(section);
                    String inlineValue = line.substring(close + 1).trim();
                    if (active && inlineValue.length() > 0) result.add(inlineValue);
                    continue;
                }
            }
            if (!active || line.length() == 0 || line.startsWith("{") || line.startsWith("#") || line.startsWith(";")) continue;
            result.add(line);
        }
        return result;
    }

    private void rollbackInstalled(java.util.List<String> paths) {
        for (String path : paths) { try { File f = new File(path); if (f.isFile()) f.delete(); } catch (Exception ignored) {} }
    }

}
