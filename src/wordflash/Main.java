package wordflash;

import javax.swing.*;

/** 入口。 */
public final class Main {

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        javax.imageio.ImageIO.setUseCache(false);

        SwingUtilities.invokeLater(() -> new App().setVisible(true));
    }
}
