package wordflash.ui;

import wordflash.Theme;
import wordflash.ui.Widgets.Btn;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** 一个自绘的小确认框，配色跟着主界面走。点右上角 × 或按 Esc 等于取消。 */
public final class Ask extends JDialog {

    private final String title;
    private final String message;
    private final String[] options;
    private String choice;
    private final List<Rectangle> rects = new ArrayList<>();

    private Ask(Window owner, String title, String message, String[] options) {
        super(owner, Dialog.ModalityType.APPLICATION_MODAL);
        this.title = title;
        this.message = message;
        this.options = options;
        setUndecorated(true);
        setSize(412, 232);
        try {
            setBackground(new Color(0, 0, 0, 0));   // 圆角外要透出去
        } catch (Exception ex) {
            setBackground(Theme.BG);
        }
        setLocationRelativeTo(owner);
        setFocusableWindowState(true);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        getRootPane().getActionMap().put("cancel", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { close(null); }
        });
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "ok");
        getRootPane().getActionMap().put("ok", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { close(options[0]); }
        });

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (rects.size() != options.length) return;
                for (int i = 0; i < rects.size(); i++) {
                    if (rects.get(i).contains(e.getPoint())) {
                        close(options[i]);
                        return;
                    }
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { setCursor(hit(e.getPoint()) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor()); }
        });
    }

    private boolean hit(Point p) {
        for (Rectangle r : rects) if (r.contains(p)) return true;
        return false;
    }

    private void close(String value) {
        choice = value;
        dispose();
    }

    /** 弹出并等待，返回点中的那一项；点 × / Esc 返回 null。 */
    public static String ask(Window owner, String title, String message, String... options) {
        Ask d = new Ask(owner, title, message, options);
        d.setVisible(true);
        return d.choice;
    }

    @Override
    public void paint(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.aa(g);

        for (int i = 8; i >= 1; i--) {
            g.setColor(Theme.alpha(Theme.SHADOW, 6));
            g.fill(new RoundRectangle2D.Double(i, i + 4, getWidth() - i * 2, getHeight() - i * 2, 22, 22));
        }
        g.setColor(Theme.CARD);
        g.fill(new RoundRectangle2D.Double(6, 6, getWidth() - 12, getHeight() - 12, 20, 20));
        g.setColor(Theme.LINE);
        g.draw(new RoundRectangle2D.Double(6.5, 6.5, getWidth() - 13, getHeight() - 13, 20, 20));

        g.setFont(Theme.ui(Font.BOLD, 16f));
        g.setColor(Theme.INK);
        g.drawString(title, 28, 48);

        g.setFont(Theme.ui(Font.PLAIN, 13.5f));
        g.setColor(Theme.INK2);
        int y = 78;
        for (String line : wrap(message, getWidth() - 56)) {
            g.drawString(line, 28, y);
            y += 21;
        }

        // 按钮：从右往左排
        rects.clear();
        int right = getWidth() - 26;
        int by = getHeight() - 26 - 34;
        Font f = Theme.ui(Font.PLAIN, 13.5f);
        for (int i = options.length - 1; i >= 0; i--) {
            String label = options[i];
            FontMetrics fm = g.getFontMetrics(f);
            int w = fm.stringWidth(label) + 34;
            rects.add(0, new Rectangle(right - w, by, w, 34));
            right -= w + 10;
        }
        for (int i = 0; i < options.length; i++) {
            Rectangle r = rects.get(i);
            boolean primary = i == 0;
            g.setColor(primary ? Theme.RED : (i == options.length - 1 ? Theme.CARD2 : Theme.CARD));
            g.fill(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 10, 10));
            if (!primary) {
                g.setColor(i == options.length - 1 ? Theme.LINE2 : Theme.LINE);
                g.draw(new RoundRectangle2D.Double(r.x + 0.5, r.y + 0.5, r.width - 1, r.height - 1, 10, 10));
            }
            g.setFont(f);
            g.setColor(primary ? Color.WHITE : Theme.INK);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(options[i], r.x + (r.width - fm.stringWidth(options[i])) / 2f,
                    r.y + (r.height - fm.getHeight()) / 2f + fm.getAscent());
        }
        g.dispose();
    }

    private static List<String> wrap(String text, int maxW) {
        List<String> out = new ArrayList<>();
        FontMetrics fm = new JLabel().getFontMetrics(Theme.ui(Font.PLAIN, 13.5f));
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (char c : para.toCharArray()) {
                if (fm.stringWidth(line.toString() + c) > maxW && line.length() > 0) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                line.append(c);
            }
            out.add(line.toString());
        }
        return out;
    }
}
