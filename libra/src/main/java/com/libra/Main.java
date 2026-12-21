package com.libra;

import com.libra.service.DemoData;
import com.libra.service.LibraryContext;
import com.libra.ui.GuiConsole;
import com.libra.ui.MainMenu;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Starts Libra.
 *   double-click Libra.jar        -> opens a window with the menus (data stored in a "data" folder next to the jar)
 *   java -cp out com.libra.Main   -> runs in the terminal (data folder: ./data, or the folder given as an argument)
 *   add --console or --gui to force one mode.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        List<String> list = Arrays.asList(args);
        Path jar = jarPath();
        boolean fromJar = jar != null && jar.toString().endsWith(".jar");
        String dataArg = list.stream().filter(a -> !a.startsWith("--")).findFirst().orElse(null);
        Path dataDir = dataArg != null ? Path.of(dataArg).toAbsolutePath()
                : fromJar ? jar.toAbsolutePath().getParent().resolve("data") : Path.of("data").toAbsolutePath();

        Runnable app = () -> {
            LibraryContext ctx = new LibraryContext(dataDir);
            DemoData.seedIfEmpty(ctx);
            new MainMenu(ctx).run();
        };

        boolean window = list.contains("--gui")
                || (!list.contains("--console") && dataArg == null && fromJar && System.console() == null);
        if (window && !GraphicsEnvironment.isHeadless()) GuiConsole.start(app);
        else app.run();
    }

    private static Path jarPath() {
        try {
            return Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception e) {
            return null;
        }
    }
}
