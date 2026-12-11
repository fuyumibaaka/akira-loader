package com.akira.loader;

interface IPrivilegedFileService {
    void destroy();
    void exit();
    String[] list(String path);
    boolean isDirectory(String path);
    boolean mkdir(String path);
    boolean rename(String path, String newName);
    boolean delete(String path);
    boolean move(String source, String destinationDirectory);
    String extractZip(String zipPath, String destinationDirectory);
    boolean exists(String path);
    String readTextFile(String path);
    String findFile(String root, String name, int maxDepth);
    long getFileSize(String path);
    long getZipPakSize(String zipPath);
    String findZipWithSum(String root, int maxDepth);
    String readZipEntryText(String zipPath, String entryName);
    String installFromZip(String downloadPath, String obbZipPath, String manifestPath);
    String installFromZipToTarget(String downloadPath, String obbZipPath, String manifestPath, String targetDirOverride);
    String uninstallFromManifest(String manifestPath);
}
