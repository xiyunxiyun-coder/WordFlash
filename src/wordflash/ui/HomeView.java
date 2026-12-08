package wordflash.ui;

import wordflash.App;
import wordflash.Progress;
import wordflash.Session;
import wordflash.Theme;
import wordflash.ui.Widgets.Btn;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;

/** 主页：大字招牌、两个入口、右下角导入。 */
public final class HomeView extends JComponent {

    private final App app;
    private final Card allCard;
    private final Card bookCard;
    private final Btn importBtn;
    private Image deco;
    private boolean decoTried;
    private String hint = "小提示：过的时候按 1 认识、按 2 不认识，答完随便按一个键跳到下一个";

    public HomeView(App app) {
        this.app = app;
        setLayout(null);

        allCard = new Card(this, "全过一遍", "从头到尾扫一遍，认识的划掉，不认识的进生词本",
                () -> app.startAll());
        bookCard = new Card(this, "生词本", "只过还没记住的词，会了就出本",
                () -> app.startBook());
        importBtn = new Btn("导入词库", app::importWords)
                .colors(Theme.RED, Color.WHITE)
                .font(Theme.ui(Font.BOLD, 14f))
                .pad(20)
                .radius(12);

        add(allCard);
        add(bookCard);
        add(importBtn);

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ENTER"), "go");
        getActionMap().put("go", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (allCard.ready) allCard.action.run();
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control I"), "import");
        getActionMap().put("import", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                app.importWords();
            }
        });
        // R = 重头开始这一遍。怕手滑，先问一句；数字键和字母键的两种事件都收
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_R, 0), "restart");
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke('r'), "restart");
        getActionMap().put("restart", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (app.vocab().isEmpty()) return;
                String pick = Ask.ask(SwingUtilities.getWindowAncestor(HomeView.this),
                        "重头开始？", "这一遍会从第一个词重新洗牌，之前走到哪儿就不记了。",
                        "重头开始", "算了");
                if ("重头开始".equals(pick)) app.restartAll();
            }
        });
    }

    public void refresh() {
        int vocab = app.vocab().size();
        int book = app.book().size();

        Progress pAll = vocab > 0 ? app.savedProgress(Session.Mode.ALL) : null;
        boolean resumeAll = pAll != null && pAll.index > 0;
        Progress pBook = book > 0 ? app.savedProgress(Session.Mode.BOOK) : null;
        boolean resumeBook = pBook != null && pBook.index > 0;

        allCard.ready = vocab > 0;
        allCard.right = vocab > 0 ? vocab + "" : "—";
        allCard.rightLabel = vocab > 0 ? "个单词" : "待导入";
        allCard.progress = resumeAll ? pAll.index / (double) Math.max(1, pAll.order.size()) : 0;
        allCard.sub = vocab == 0
                ? "先点右下角「导入词库」，导进来就亮了"
                : resumeAll
                ? "上次停在第 " + (pAll.index + 1) + " 个，点进来接着往下过"
                : "从头到尾扫一遍，认识的划掉，不认识的进生词本";

        bookCard.ready = book > 0;
        bookCard.right = book > 0 ? book + "" : "—";
        bookCard.rightLabel = book > 0 ? "个生词" : "还空着";
        bookCard.progress = resumeBook ? pBook.index / (double) Math.max(1, pBook.order.size()) : 0;
        bookCard.sub = book == 0
                ? "过一遍时把不认识的收进来"
                : resumeBook
                ? "上次停在第 " + (pBook.index + 1) + " 个生词，点进来接着过"
                : "只过还没记住的词，会了就出本";

        hint = "小提示：按 1 认识、按 2 不认识；答完看释义，按 2 还能改判成不认识"
                + (resumeAll || resumeBook ? "；按 R 重头开始" : "");

        allCard.repaint();
        bookCard.repaint();
        repaint();
    }

    @Override
    public void doLayout() {
        int w = getWidth(), h = getHeight();
        int pad = 64;
        int cw = Math.max(320, w - pad * 2);
        int cardH = 112;
        int y = 322;
        allCard.setBounds(pad, y, cw, cardH);
        bookCard.setBounds(pad, y + cardH + 16, cw, cardH);
        importBtn.setBounds(w - pad - 168, h - 76 - 42, 168, 42);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.aa(g);
        int W = getWidth(), H = getHeight();
        int pad = 64;

        g.setColor(Theme.BG);
        g.fillRect(0, 0, W, H);

        // 右上角日期
        g.setFont(Theme.ui(Font.PLAIN, 12.5f));
        g.setColor(Theme.INK3);
        String date = app.today();
        g.drawString(date, W - pad - g.getFontMetrics().stringWidth(date), 64);

        // 招牌
        g.setFont(Theme.ui(Font.BOLD, 30f));
        g.setColor(Theme.INK);
        g.drawString("汐匀背单词", pad, 70);

        g.setFont(Theme.ui(Font.PLAIN, 13.5f));
        g.setColor(Theme.INK2);
        g.drawString("每天过一遍，眼熟它就行", pad, 100);

        // 装饰贴纸，只在主页露脸
        Image img = deco();
        if (img != null) {
            int dw = img.getWidth(null), dh = img.getHeight(null);
            int dx = W - pad - dw - 10;
            int dy = 118;
            for (int i = 6; i >= 1; i--) {
                g.setColor(Theme.alpha(Theme.SHADOW, 5));
                g.fillOval(dx + i, dy + dh - 26 + i / 2, dw - i * 2, 22);
            }
            g.drawImage(img, dx, dy, null);
        }

        // 词库概况
        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK3);
        g.drawString("词  库", pad, 196);

        int vocab = app.vocab().size();
        String num = String.valueOf(vocab);
        g.setFont(Theme.num(Font.BOLD, 54f));
        g.setColor(vocab > 0 ? Theme.RED : Theme.INK3);
        FontMetrics nfm = g.getFontMetrics();
        g.drawString(num, pad, 254);
        g.setFont(Theme.ui(Font.PLAIN, 13.5f));
        g.setColor(Theme.INK2);
        g.drawString("个单词", pad + nfm.stringWidth(num) + 10, 252);

        String src = app.sourceName();
        g.setFont(Theme.ui(Font.PLAIN, 12.5f));
        g.setColor(Theme.INK3);
        g.drawString(vocab > 0 ? "上次导入 · " + src : "还没导入词库", pad, 288);

        // 底部提示
        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK3);
        g.drawString(hint, pad, H - 84);
        g.dispose();
    }

    private Image deco() {
        if (!decoTried) {
            decoTried = true;
            try {
                deco = Theme.sticker("听歌_14.png", 160);
            } catch (Exception ignore) {
                deco = null;
            }
        }
        return deco;
    }

    // ---------------------------------------------------------------- 大卡片

    private static final class Card extends JComponent {
        private final String title;
        private final String sub0;
        private final Runnable action;
        private String sub;
        private String right = "—";
        private String rightLabel = "";
        private boolean ready;
        private boolean hover;
        private boolean press;
        /** 这一遍走了多少（0~1），有进度才画那条细线 */
        private double progress;

        Card(HomeView owner, String title, String sub, Runnable action) {
            this.title = title;
            this.sub0 = sub;
            this.sub = sub;
            this.action = action;
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; press = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { press = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { press = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) {
                    if (ready) action.run();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, 112);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            int lift = press ? 1 : 0;

            if (ready) {
                for (int i = 7; i >= 1; i--) {
                    g.setColor(Theme.alpha(Theme.SHADOW, hover ? 9 : 6));
                    g.fill(new RoundRectangle2D.Double(i, i + 2 - lift, w - i * 2, h - i * 2, 20, 20));
                }
            }
            Color fill = ready ? Theme.CARD : Theme.mix(Theme.CARD, Theme.BG, 0.45);
            if (ready && hover) fill = Theme.CARD2;
            if (press) fill = Theme.mix(Theme.CARD, Theme.RED, 0.05);
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Double(0, -lift, w, h, 20, 20));
            g.setColor(ready && hover ? Theme.RED : Theme.LINE);
            g.draw(new RoundRectangle2D.Double(0.5, 0.5 - lift, w - 1, h - 1, 20, 20));

            // 左侧小红条
            g.setColor(ready ? Theme.RED : Theme.LINE);
            g.fill(new RoundRectangle2D.Double(26, h / 2.0 - 20, 6, 40, 6, 6));

            g.setFont(Theme.ui(Font.BOLD, 21f));
            g.setColor(ready ? Theme.INK : Theme.INK3);
            g.drawString(title, 50, h / 2f - 2);

            g.setFont(Theme.ui(Font.PLAIN, 12.5f));
            g.setColor(ready ? Theme.INK2 : Theme.INK3);
            g.drawString(sub, 50, h / 2f + 24);

            // 上次走到哪儿：一条细进度线，比纯文字更直观
            if (ready && progress > 0) {
                int bx = 50, by = (int) (h / 2f + 36), bw = 220;
                g.setColor(Theme.LINE2);
                g.fill(new RoundRectangle2D.Double(bx, by, bw, 4, 4, 4));
                g.setColor(Theme.RED);
                g.fill(new RoundRectangle2D.Double(bx, by, Math.max(4, bw * Math.min(1, progress)), 4, 4, 4));
            }

            // 右边数字
            Font nf = Theme.num(Font.BOLD, 28f);
            FontMetrics fm = g.getFontMetrics(nf);
            int rx = w - 52;
            g.setFont(nf);
            g.setColor(ready ? Theme.RED : Theme.INK3);
            g.drawString(right, rx - fm.stringWidth(right), h / 2f + 6);

            g.setFont(Theme.ui(Font.PLAIN, 11.5f));
            FontMetrics sm = g.getFontMetrics();
            g.setColor(Theme.INK3);
            g.drawString(rightLabel, rx - sm.stringWidth(rightLabel), h / 2f + 26);

            // 右边的小箭头
            g.setColor(ready ? Theme.INK3 : Theme.LINE);
            int ax = w - 26, ay = h / 2;
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(ax - 5, ay - 6, ax, ay);
            g.drawLine(ax, ay, ax - 5, ay + 6);
            g.dispose();
        }
    }
}
