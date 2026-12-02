package wordflash.ui;

import wordflash.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** 自己画的几个零件：普通按钮、带快捷键键帽的大按钮。 */
public final class Widgets {

    private Widgets() {
    }

    // ---------------------------------------------------------------- 普通按钮

    /** 圆角按钮：填充 / 描边两种形态。 */
    public static class Btn extends JComponent {
        private String text;
        private Runnable action;
        private Color bg = Theme.CARD;
        private Color fg = Theme.INK;
        private Color borderColor = Theme.LINE;
        private Font font = Theme.ui(Font.PLAIN, 13.5f);
        private int radius = 12;
        private int padX = 18;
        private boolean hover;
        private boolean press;

        public Btn(String text, Runnable action) {
            this.text = text;
            this.action = action;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; press = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { press = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { press = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) {
                    if (isEnabled() && Btn.this.action != null) Btn.this.action.run();
                }
            });
        }

        public Btn text(String t) { text = t; repaint(); return this; }
        public Btn font(Font f) { font = f; repaint(); return this; }
        public Btn colors(Color b, Color f) { bg = b; fg = f; repaint(); return this; }
        public Btn border(Color c) { borderColor = c; repaint(); return this; }
        public Btn radius(int r) { radius = r; repaint(); return this; }
        public Btn pad(int p) { padX = p; repaint(); return this; }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(font);
            return new Dimension(fm.stringWidth(text) + padX * 2, fm.getHeight() + 14);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            Color f = bg;
            Color ink = fg;
            Color edge = borderColor;
            if (!isEnabled()) {
                f = Theme.mix(bg, Theme.BG, 0.55);
                ink = Theme.INK3;
                edge = Theme.LINE2;
            } else {
                if (hover) f = Theme.mix(bg, fg, 0.07);
                if (press) f = Theme.mix(bg, fg, 0.14);
                if (hover && edge != null) edge = Theme.RED;
            }
            g.setColor(f);
            g.fill(new RoundRectangle2D.Double(0, 0, w, h, radius, radius));
            if (edge != null) {
                g.setColor(edge);
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, radius, radius));
            }
            g.setFont(font);
            g.setColor(ink);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (w - fm.stringWidth(text)) / 2f, (h - fm.getHeight()) / 2f + fm.getAscent());
            g.dispose();
        }
    }

    // ---------------------------------------------------------------- 作答按钮

    /** 「认识 / 不认识」这种大按钮：左边一个小键帽，写着 1 / 2。 */
    public static class KeyBtn extends JComponent {
        private final String text;
        private final String key;
        private final boolean primary;
        private Runnable action;
        private boolean hover;
        private boolean press;

        public KeyBtn(String text, String key, boolean primary, Runnable action) {
            this.text = text;
            this.key = key;
            this.primary = primary;
            this.action = action;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; press = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { press = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { press = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) {
                    if (isEnabled() && KeyBtn.this.action != null) KeyBtn.this.action.run();
                }
            });
        }

        public void onClick(Runnable r) { action = r; }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(230, 58);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();

            Color fill = primary ? Theme.RED : Theme.CARD;
            Color fg = primary ? Color.WHITE : Theme.INK;
            Color edge = primary ? null : Theme.LINE;
            if (!isEnabled()) {
                fill = Theme.mix(fill, Theme.BG, 0.6);
                fg = Theme.INK3;
                edge = Theme.LINE2;
            } else {
                if (hover) {
                    fill = primary ? Theme.mix(fill, Color.WHITE, 0.12) : Theme.mix(fill, Theme.RED, 0.05);
                    if (!primary) edge = Theme.RED;
                }
                if (press) fill = primary ? Theme.RED_D : Theme.mix(fill, Theme.RED, 0.10);
            }

            // 底下垫一点影子，按钮看着是浮的
            for (int i = 5; i >= 1; i--) {
                g.setColor(Theme.alpha(Theme.SHADOW, 5));
                g.fill(new RoundRectangle2D.Double(i / 2.0, i + 2, w - i, h - i, 18, 18));
            }
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Double(0, 0, w, h, 18, 18));
            if (edge != null) {
                g.setColor(edge);
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 18, 18));
            }

            Font tf = Theme.ui(Font.BOLD, 17f);
            FontMetrics fm = g.getFontMetrics(tf);
            int cap = 24, gap = 11;
            int tw = fm.stringWidth(text);
            int group = cap + gap + tw;
            int gx = (w - group) / 2;
            int cy = h / 2;

            // 键帽
            Color capBg = primary ? Theme.alpha(Color.WHITE, 46) : Theme.LINE2;
            Color capFg = primary ? Color.WHITE : Theme.INK2;
            g.setColor(capBg);
            g.fill(new RoundRectangle2D.Double(gx, cy - cap / 2.0, cap, cap, 7, 7));
            Font kf = Theme.num(Font.BOLD, 12f);
            g.setFont(kf);
            g.setColor(capFg);
            FontMetrics kfm = g.getFontMetrics();
            g.drawString(key, gx + (cap - kfm.stringWidth(key)) / 2f,
                    cy - kfm.getHeight() / 2f + kfm.getAscent());

            g.setFont(tf);
            g.setColor(fg);
            g.drawString(text, gx + cap + gap, cy - fm.getHeight() / 2f + fm.getAscent());
            g.dispose();
        }
    }
}
