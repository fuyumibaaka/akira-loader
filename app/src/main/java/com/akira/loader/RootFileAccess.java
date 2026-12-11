package com.akira.loader;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Optional direct-su fallback. It is used only after the user enabled root in Settings. */
final class RootFileAccess {
    private RootFileAccess() { }
    static String quote(String value) { return "'" + value.replace("'", "'\\''") + "'"; }
    static String run(String command) {
        try {
            Process process = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            StringBuilder result = new StringBuilder(); String line;
            while ((line = reader.readLine()) != null) result.append(line).append('\n');
            reader.close();
            return process.waitFor() == 0 ? result.toString() : null;
        } catch (Exception e) { return null; }
    }
    static String[] list(String path) {
        String raw = run("ls -1A " + quote(path));
        if (raw == null) return null;
        List<String> rows = new ArrayList<String>();
        for (String name : raw.split("\\n")) {
            if (name.length() == 0 || name.equals(".") || name.equals("..")) continue;
            String full = new File(path, name).getAbsolutePath();
            String test = run("[ -d " + quote(full) + " ] && echo D || echo F");
            rows.add((test != null && test.trim().startsWith("D") ? "D" : "F") + "\u0001" + full);
        }
        return rows.toArray(new String[0]);
    }
    static boolean isDirectory(String path) { return run("[ -d " + quote(path) + " ] && echo yes") != null; }
    static boolean mkdir(String path) { return run("mkdir -p " + quote(path)) != null; }
    static boolean rename(String path, String newName) {
        if (newName == null || newName.trim().length() == 0 || newName.contains("/") || newName.contains("\\")) return false;
        File src = new File(path); File parent = src.getParentFile();
        return parent != null && run("mv " + quote(path) + " " + quote(new File(parent, newName.trim()).getAbsolutePath())) != null;
    }
    static boolean delete(String path) { return run("rm -rf " + quote(path)) != null; }
    static boolean move(String source, String destination) {
        File src = new File(source);
        File destDir = new File(destination);
        File target = new File(destDir, src.getName());
        if (target.exists() || target.getAbsolutePath().startsWith(src.getAbsolutePath() + File.separator)) return false;
        String exists = run("[ -e " + quote(target.getAbsolutePath()) + " ] && echo yes");
        if (exists != null && exists.trim().equals("yes")) return false;
        return run("mv " + quote(source) + " " + quote(destination)) != null;
    }
}
