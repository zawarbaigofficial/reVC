package com.revc.game;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Unpacks the game data archive that the CI build puts in the APK assets
 * (assets/gamefiles.zip) into app storage on the first start.
 * The game reads its data from STORAGE_ROOT, so the caller passes the
 * returned path to the SDL activity.
 */
public final class GameAssets {

    private static final String ROOT_NAME = "gamefiles";
    private static final String MARKER = ".installed";
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final int MAX_DEPTH = 4;

    public interface ProgressListener {
        void onProgress(int percent, String message);
    }

    private GameAssets() {
    }

    /** Folder where the archive is unpacked (no storage permission needed). */
    public static File rootDir(Context context) {
        File base = context.getExternalFilesDir(null);
        if (base == null)
            base = context.getFilesDir();
        return new File(base, ROOT_NAME);
    }

    /** Returns the game data folder if it is already unpacked, else null. */
    public static String installedRoot(Context context) {
        File marker = new File(rootDir(context), MARKER);
        String path = readLine(marker);
        if (path == null)
            return null;
        File dir = new File(path);
        return isGameDir(dir) ? path : null;
    }

    /**
     * Unpacks the archive from the APK assets and returns the folder that
     * contains data/gta_vc.dat and models/gta3.img.
     */
    public static String install(Context context, ProgressListener listener) throws IOException {
        AssetManager assets = context.getAssets();
        String zipName = findAssetZip(assets);
        if (zipName == null)
            throw new IOException("No game data archive found in the APK");

        File dest = rootDir(context);
        deleteTree(dest);
        if (!dest.exists() && !dest.mkdirs())
            throw new IOException("Cannot create " + dest);

        long total = assetSize(assets, zipName);
        long done = 0;
        int lastPercent = -1;
        byte[] buffer = new byte[BUFFER_SIZE];
        String destPrefix = dest.getCanonicalPath() + File.separator;

        if (listener != null)
            listener.onProgress(0, "Unpacking game files...");

        try (InputStream in = assets.open(zipName);
             ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (name == null || name.isEmpty()) {
                    zip.closeEntry();
                    continue;
                }

                File outFile = new File(dest, name);
                if (!outFile.getCanonicalPath().startsWith(destPrefix)) {
                    // Ignore entries that would escape the target folder.
                    zip.closeEntry();
                    continue;
                }

                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null)
                        parent.mkdirs();
                    try (OutputStream out = new FileOutputStream(outFile)) {
                        int read;
                        while ((read = zip.read(buffer)) > 0) {
                            out.write(buffer, 0, read);
                            done += read;
                            if (total > 0 && listener != null) {
                                int percent = (int) (done * 100 / total);
                                if (percent != lastPercent) {
                                    lastPercent = percent;
                                    listener.onProgress(percent, "Unpacking game files... " + percent + "%");
                                }
                            }
                        }
                    }
                }
                zip.closeEntry();
            }
        }

        File game = findGameDir(dest, 0);
        if (game == null)
            throw new IOException("Archive does not contain the game data (data/gta_vc.dat)");

        String path = game.getAbsolutePath();
        writeLine(new File(dest, MARKER), path);
        return path;
    }

    private static String findAssetZip(AssetManager assets) throws IOException {
        String[] names = assets.list("");
        if (names == null)
            return null;
        for (String name : names) {
            if (name != null && name.toLowerCase().endsWith(".zip"))
                return name;
        }
        return null;
    }

    private static long assetSize(AssetManager assets, String name) {
        try (AssetFileDescriptor fd = assets.openFd(name)) {
            return fd.getLength();
        } catch (IOException e) {
            return -1;
        }
    }

    private static File findGameDir(File dir, int depth) {
        if (isGameDir(dir))
            return dir;
        if (depth >= MAX_DEPTH)
            return null;
        File[] children = dir.listFiles();
        if (children == null)
            return null;
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findGameDir(child, depth + 1);
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    private static boolean isGameDir(File dir) {
        return child(dir, "data") != null
                && child(dir, "models") != null
                && new File(child(dir, "data"), childName(child(dir, "data"), "gta_vc.dat")).isFile()
                && new File(child(dir, "models"), childName(child(dir, "models"), "gta3.img")).isFile();
    }

    private static String childName(File dir, String name) {
        File[] children = dir == null ? null : dir.listFiles();
        if (children == null)
            return name;
        for (File child : children) {
            if (child.getName().equalsIgnoreCase(name))
                return child.getName();
        }
        return name;
    }

    private static File child(File dir, String name) {
        File[] children = dir == null ? null : dir.listFiles();
        if (children == null)
            return null;
        for (File child : children) {
            if (child.getName().equalsIgnoreCase(name))
                return child;
        }
        return null;
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists())
            return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children)
                deleteTree(child);
        }
        file.delete();
    }

    private static String readLine(File file) {
        if (!file.isFile())
            return null;
        try (InputStream in = new FileInputStream(file)) {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = in.read()) > 0 && c != '\n' && sb.length() < 4096)
                sb.append((char) c);
            String line = sb.toString().trim();
            return line.isEmpty() ? null : line;
        } catch (IOException e) {
            return null;
        }
    }

    private static void writeLine(File file, String line) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(line.getBytes("UTF-8"));
            out.write('\n');
        }
    }
}
