package dev.melodyselector.util;

import dev.melodyselector.MelodySelector;

import java.awt.Desktop;
import java.nio.file.Path;

/** Opens a folder in the OS file manager with a couple of fallbacks. */
public final class FileOpener {
    private FileOpener() {
    }

    public static void openFolder(Path path) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(path.toFile());
                return;
            }
        } catch (Throwable ignored) {
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            ProcessBuilder builder;
            if (os.contains("win")) {
                builder = new ProcessBuilder("explorer.exe", path.toString());
            } else if (os.contains("mac")) {
                builder = new ProcessBuilder("open", path.toString());
            } else {
                builder = new ProcessBuilder("xdg-open", path.toString());
            }
            builder.start();
        } catch (Throwable t) {
            MelodySelector.LOG.warn("[MelodySelector] Could not open folder {}", path, t);
        }
    }
}
