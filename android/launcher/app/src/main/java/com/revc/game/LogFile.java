package com.revc.game;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Writes short launcher notes into log.txt in the game folder.
 * The native logger opens the same file, so one file holds the whole start.
 */
public final class LogFile {

    private LogFile() {
    }

    public static void append(String gameDir, String text) {
        if (gameDir == null || gameDir.isEmpty() || text == null)
            return;

        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        try (FileWriter writer = new FileWriter(new File(gameDir, "log.txt"), true)) {
            writer.write("[" + stamp + "] LAUNCHER: " + text + "\n");
        } catch (IOException ignored) {
        }
    }
}
