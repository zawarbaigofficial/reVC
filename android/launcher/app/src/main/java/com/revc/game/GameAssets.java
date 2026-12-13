package com.revc.game;

import android.content.Context;
import android.os.Environment;

import java.io.File;

/**
 * Finds the game data folder on the phone.
 * The APK does not contain the game data. The user copies it to the internal
 * storage root, for example /storage/emulated/0/VCGameData.
 * That folder must contain data/gta_vc.dat and models/gta3.img.
 */
public final class GameAssets {

    /** Name of the folder that the launcher asks the user to make. */
    public static final String DEFAULT_FOLDER = "VCGameData";

    private static final String[] NAMES = {
            "VCGameData", "VCDATA", "ViceCity", "Vice City", "GTAVC",
            "GTA Vice City", "reVC", "gamefiles"
    };

    private static final int MAX_DEPTH = 2;
    private static final int MAX_DIRS = 4000;

    private GameAssets() {
    }

    /** Internal storage root, e.g. /storage/emulated/0. */
    public static File storageRoot() {
        File ext = Environment.getExternalStorageDirectory();
        return ext != null ? ext : new File("/storage/emulated/0");
    }

    /** Path that the launcher shows to the user as an example. */
    public static String suggestedPath() {
        return new File(storageRoot(), DEFAULT_FOLDER).getAbsolutePath();
    }

    /** Returns the folder that holds the game data, or null if it was not found. */
    public static String findRoot(Context context) {
        int[] budget = new int[] { MAX_DIRS };

        for (String name : NAMES) {
            String found = check(new File(storageRoot(), name), 0, budget);
            if (found != null)
                return found;
        }

        // An older install may have put the data into the app folder.
        File app = context.getExternalFilesDir(null);
        String found = check(app, 0, budget);
        if (found != null)
            return found;

        // Files copied from a chat app usually land in Download.
        found = check(new File(storageRoot(), "Download"), 0, budget);
        if (found != null)
            return found;

        // Last try: look into the folders at the storage root.
        File[] children = storageRoot().listFiles();
        if (children != null) {
            for (File child : children) {
                if (!child.isDirectory() || child.getName().startsWith("."))
                    continue;
                if (child.getName().equalsIgnoreCase("Android"))
                    continue;
                found = check(child, 0, budget);
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    private static String check(File dir, int depth, int[] budget) {
        if (dir == null || budget[0]-- <= 0)
            return null;
        if (!dir.isDirectory())
            return null;
        if (isGameDir(dir))
            return dir.getAbsolutePath();
        if (depth >= MAX_DEPTH)
            return null;
        File[] children = dir.listFiles();
        if (children == null)
            return null;
        for (File child : children) {
            if (!child.isDirectory() || child.getName().startsWith("."))
                continue;
            String found = check(child, depth + 1, budget);
            if (found != null)
                return found;
        }
        return null;
    }

    /** True when the folder holds the two files the game needs to start. */
    public static boolean isGameDir(File dir) {
        if (dir == null || !dir.isDirectory())
            return false;
        File data = child(dir, "data");
        File models = child(dir, "models");
        return data != null && models != null
                && childFile(data, "gta_vc.dat") != null
                && childFile(models, "gta3.img") != null;
    }

    private static File child(File dir, String name) {
        File[] children = dir.listFiles();
        if (children == null)
            return null;
        for (File child : children) {
            if (child.getName().equalsIgnoreCase(name))
                return child;
        }
        return null;
    }

    private static File childFile(File dir, String name) {
        File file = child(dir, name);
        return file != null && file.isFile() ? file : null;
    }
}
