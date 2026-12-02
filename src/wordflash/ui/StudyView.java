package wordflash.ui;

import wordflash.App;
import wordflash.Session;
import wordflash.Theme;
import wordflash.Word;
import wordflash.ui.Widgets.Btn;
import wordflash.ui.Widgets.KeyBtn;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** 背单词界面：一个词，两个按钮，答完给答案。 */
public final class StudyView extends JComponent {

    private static final int PAD = 64;
    private static final long FLASH_MS = 560;
    private static final long PLUS_MS = 950;
    private static final long FADE_MS = 200;

    private final App app;
    private final Session session;
    private final KeyBtn knownBtn;
    private final KeyBtn unknownBtn;
    private final Btn homeBtn;
    private final Btn againBtn;

    private boolean revealed;
    private boolean finished;
    private long flashStart;
    private long flashEnd;
    private long ignoreKeysUntil;
    private final java.awt.KeyEventDispatcher keyDispatch = this::handleKey;
    private long showAt = System.currentTimeMillis();
    private final List<Plus> plusList = new ArrayList<>();
    private final Timer anim;

    public StudyView(App app, Session session) {
        this.app = app;
        this.session = session;
        setLayout(null);
        setFocusable(true);

        knownBtn = new KeyBtn("认识", "1", true, () -> answer(true));
        unknownBtn = new KeyBtn("不认识", "2", false, () -> answer(false));
        homeBtn = new Btn("回主页", app::goHome).colors(Theme.RED, Color.WHITE).font(Theme.ui(Font.BOLD, 13.5f));
        againBtn = new Btn("再过一遍", this::again).font(Theme.ui(Font.PLAIN, 13.5f));
        homeBtn.setVisible(false);
        againBtn.setVisible(false);

        add(knownBtn);
        add(unknownBtn);
        add(homeBtn);
        add(againBtn);

        // 键盘全走 KeyEventDispatcher：不挑焦点、不挑键，答完随便按一下就能下一个
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyDispatch);

        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                requestFocusInWindow();
            }
        });

        anim = new Timer(28, e -> tick());
        // 淡入要等这一页真显示了再开始计时，不然窗口还没画出来计时就过头了，
        // 屏幕上会留下一个「半透明」的单词再也不刷（踩过）
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) {
                startFade();
            }
        });
    }

    /** 从这一刻起算淡入，并让动画跑起来。 */
    private void startFade() {
        showAt = System.currentTimeMillis();
        anim.restart();
        repaint();
    }

    /** 同一次按键会先来 KEY_PRESSED 再来 KEY_TYPED，处理完一个就把后半截吃掉。 */
    private boolean handleKey(KeyEvent e) {
        if (!isShowing()) return false;
        Window focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow();
        if (focused == null || focused != SwingUtilities.getWindowAncestor(this)) return false;
        if (e.isControlDown() || e.isAltDown() || e.isMetaDown()) return false;

        long now = System.currentTimeMillis();
        if (now < ignoreKeysUntil) {
            return e.getID() == KeyEvent.KEY_TYPED || e.getID() == KeyEvent.KEY_PRESSED;
        }

        if (e.getID() == KeyEvent.KEY_PRESSED) {
            int k = e.getKeyCode();
            if (k == KeyEvent.VK_ESCAPE) {
                app.goHome();
                return true;
            }
            if (k == KeyEvent.VK_SHIFT || k == KeyEvent.VK_CONTROL || k == KeyEvent.VK_ALT
                    || k == KeyEvent.VK_WINDOWS || k == KeyEvent.VK_CAPS_LOCK) {
                return false;
            }
            if (finished) return false;   // 结算页别一按就跑，点按钮去
            if (revealed) {          // 答完了：按什么都行，下一个
                next();
                ignoreKeysUntil = now + 160;
                return true;
            }
            if (k == KeyEvent.VK_1 || k == KeyEvent.VK_NUMPAD1) {
                answer(true);
                ignoreKeysUntil = now + 160;
                return true;
            }
            if (k == KeyEvent.VK_2 || k == KeyEvent.VK_NUMPAD2) {
                answer(false);
                ignoreKeysUntil = now + 160;
                return true;
            }
            if (k == KeyEvent.VK_SPACE) {
                answer(true);
                ignoreKeysUntil = now + 160;
                return true;
            }
            return false;            // 还没作答时，别的键不动它
        }

        // KEY_TYPED：合成输入（VK_PACKET）只给得到这个，keyCode 是 0
        char c = e.getKeyChar();
        if (c == KeyEvent.CHAR_UNDEFINED || c < ' ') return false;
        if (finished) return true;
        if (revealed) {
            next();
            ignoreKeysUntil = now + 160;
            return true;
        }
        if (c == '1') {
            answer(true);
            ignoreKeysUntil = now + 160;
            return true;
        }
        if (c == '2') {
            answer(false);
            ignoreKeysUntil = now + 160;
            return true;
        }
        if (c == ' ') {
            answer(true);
            ignoreKeysUntil = now + 160;
            return true;
        }
        return true;
    }

    public void focusWord() {
        requestFocusInWindow();
        startFade();
    }

    public void stop() {
        anim.stop();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyDispatch);
    }

    // ---------------------------------------------------------------- 流程

    private void answer(boolean knew) {
        if (finished) return;
        if (revealed) {
            next();
            return;
        }
        Word w = session.current();
        session.answer(knew);
        app.onAnswer(knew, w);
        revealed = true;
        if (knew) {
            flashStart = System.currentTimeMillis();
            flashEnd = flashStart + FLASH_MS;
            plusList.add(new Plus(PAD + 44, 82, flashStart));
            anim.restart();
        }
        repaint();
    }

    private void next() {
        if (finished) return;
        if (session.hasNext()) {
            session.advance();
            revealed = false;
            startFade();
            requestFocusInWindow();
        } else {
            finish();
        }
    }

    private void again() {
        if (session.mode() == Session.Mode.ALL) {
            app.startAll();
        } else if (app.book().isEmpty()) {
            app.goHome();
        } else {
            app.startBook();
        }
    }

    private void finish() {
        finished = true;
        anim.stop();
        knownBtn.setVisible(false);
        unknownBtn.setVisible(false);
        homeBtn.setVisible(true);
        againBtn.setVisible(true);
        doLayout();
        repaint();
    }

    private void tick() {
        long now = System.currentTimeMillis();
        plusList.removeIf(p -> now - p.start > PLUS_MS);
        if (flashEnd != 0 && now > flashEnd) flashEnd = 0;
        repaint();
        if (plusList.isEmpty() && flashEnd == 0 && now - showAt > FADE_MS + 60) anim.stop();
    }

    // ---------------------------------------------------------------- 排版

    @Override
    public void doLayout() {
        int w = getWidth(), h = getHeight();
        if (finished) {
            int cw = 480, ch = 252;
            int cx = (w - cw) / 2, cy = (h - ch) / 2;
            int by = cy + ch - 62;
            homeBtn.setBounds(cx + cw - 26 - 122, by, 122, 36);
            againBtn.setBounds(cx + cw - 26 - 122 - 12 - 132, by, 132, 36);
        } else {
            int bw = 230, gap = 16, bh = 58;
            int x = (w - (bw * 2 + gap)) / 2;
            int y = h - 140;
            knownBtn.setBounds(x, y, bw, bh);
            unknownBtn.setBounds(x + bw + gap, y, bw, bh);
        }
    }

    // ---------------------------------------------------------------- 画

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.aa(g);
        int W = getWidth(), H = getHeight();

        g.setColor(Theme.BG);
        g.fillRect(0, 0, W, H);

        if (finished) {
            drawDone(g, W, H);
        } else {
            drawTop(g, W);
            Word w = session.current();
            long now = System.currentTimeMillis();
            float fade = Math.min(1f, (now - showAt) / (float) FADE_MS);
            if (fade < 1f) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, fade));
            }
            drawWord(g, w, W, H);
            g.setComposite(AlphaComposite.SrcOver);
            drawFlash(g, W, H);
            drawPlus(g);
            drawHint(g, W, H);
        }
        g.dispose();
    }

    private void drawTop(Graphics2D g, int W) {
        g.setFont(Theme.ui(Font.PLAIN, 11.5f));
        g.setColor(Theme.INK3);
        g.drawString("已 认 识", PAD, 46);

        g.setFont(Theme.num(Font.BOLD, 34f));
        g.setColor(Theme.RED);
        g.drawString(String.valueOf(session.known()), PAD, 84);

        String modeName = session.mode() == Session.Mode.ALL ? "全过一遍" : "生词本";
        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK3);
        String right = modeName;
        g.drawString(right, W - PAD - g.getFontMetrics().stringWidth(right), 48);

        String pos = "第 " + session.position() + " / " + session.size() + " 个";
        g.setFont(Theme.ui(Font.PLAIN, 12.5f));
        g.setColor(Theme.INK2);
        g.drawString(pos, W - PAD - g.getFontMetrics().stringWidth(pos), 72);
    }

    private void drawWord(Graphics2D g, Word w, int W, int H) {
        String text = w.word();
        Font wf = fitFont(g, text, W - PAD * 2 - 20, 78f, 42f);
        g.setFont(wf);
        g.setColor(Theme.INK);
        FontMetrics fm = g.getFontMetrics();
        int baseline = (int) (H * 0.42);
        g.drawString(text, (W - fm.stringWidth(text)) / 2f, baseline);

        if (!revealed) return;

        if (!w.phonetic().isEmpty()) {
            g.setFont(Theme.ipa(Font.PLAIN, 15f));
            g.setColor(Theme.INK3);
            FontMetrics pf = g.getFontMetrics();
            String ph = "[" + w.phonetic() + "]";
            g.drawString(ph, (W - pf.stringWidth(ph)) / 2f, baseline + 34);
        }
        drawParts(g, w.parts(), W, baseline + 84);
    }

    private Font fitFont(Graphics2D g, String text, int maxW, float start, float min) {
        float size = start;
        while (size > min && g.getFontMetrics(Theme.word(Font.BOLD, size)).stringWidth(text) > maxW) {
            size -= 2;
        }
        return Theme.word(Font.BOLD, size);
    }

    private void drawParts(Graphics2D g, List<Word.Part> parts, int W, int y) {
        Font pf = Theme.ui(Font.BOLD, 12f);
        Font df = Theme.ui(Font.PLAIN, 17f);
        int lineH = 36;
        int cy = y;
        for (Word.Part p : parts) {
            if (p.pos().isEmpty() && p.def().isEmpty()) continue;
            String pos = p.pos();
            g.setFont(pf);
            FontMetrics pfm = g.getFontMetrics();
            int badgeW = pos.isEmpty() ? 0 : pfm.stringWidth(pos) + 14;
            g.setFont(df);
            FontMetrics dfm = g.getFontMetrics();
            int gap = pos.isEmpty() ? 0 : 11;
            int total = badgeW + gap + dfm.stringWidth(p.def());
            int x = Math.max(PAD, (W - total) / 2);

            if (badgeW > 0) {
                g.setColor(Theme.RED_SOFT);
                g.fill(new RoundRectangle2D.Double(x, cy - 17, badgeW, 22, 8, 8));
                g.setFont(pf);
                g.setColor(Theme.RED);
                g.drawString(pos, x + 7, cy - 2);
            }
            g.setFont(df);
            g.setColor(Theme.INK);
            g.drawString(p.def(), x + badgeW + gap, cy);
            cy += lineH;
        }
    }

    private void drawFlash(Graphics2D g, int W, int H) {
        if (flashEnd == 0) return;
        long now = System.currentTimeMillis();
        double t = Math.min(1.0, (now - flashStart) / (double) FLASH_MS);
        double a = 1.0 - t;
        a = a * a;
        if (a <= 0.01) return;

        for (int i = 0; i < 3; i++) {
            int inset = 10 + i * 4;
            int alpha = (int) (a * (i == 0 ? 190 : 60));
            g.setColor(Theme.alpha(Theme.FLASH, alpha));
            g.setStroke(new BasicStroke(3.2f - i, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new RoundRectangle2D.Double(inset, inset, W - inset * 2, H - inset * 2, 24, 24));
        }
    }

    private void drawPlus(Graphics2D g) {
        long now = System.currentTimeMillis();
        for (Plus p : plusList) {
            double t = (now - p.start) / (double) PLUS_MS;
            if (t < 0 || t > 1) continue;
            double ease = 1 - Math.pow(1 - t, 2.2);
            int alpha = (int) (255 * (1 - Math.pow(t, 1.6)));
            if (alpha <= 0) continue;
            int y = (int) (p.y - 44 * ease);
            g.setFont(Theme.num(Font.BOLD, 20f));
            g.setColor(Theme.alpha(Theme.RED, alpha));
            g.drawString("+1", p.x, y);
        }
    }

    private void drawHint(Graphics2D g, int W, int H) {
        String hint = revealed
                ? "随便按一个键    ·    下一个    ·    Esc 回主页"
                : "按 1 认识    ·    按 2 不认识";
        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK2);
        g.drawString(hint, (W - g.getFontMetrics().stringWidth(hint)) / 2f, H - 46);
    }

    private void drawDone(Graphics2D g, int W, int H) {
        g.setColor(Theme.alpha(Theme.BG, 236));
        g.fillRect(0, 0, W, H);

        int cw = 480, ch = 252;
        int cx = (W - cw) / 2, cy = (H - ch) / 2;

        for (int i = 9; i >= 1; i--) {
            g.setColor(Theme.alpha(Theme.SHADOW, 6));
            g.fill(new RoundRectangle2D.Double(cx + i, cy + i + 3, cw - i * 2, ch - i * 2, 22, 22));
        }
        g.setColor(Theme.CARD);
        g.fill(new RoundRectangle2D.Double(cx, cy, cw, ch, 22, 22));
        g.setColor(Theme.LINE);
        g.draw(new RoundRectangle2D.Double(cx + 0.5, cy + 0.5, cw - 1, ch - 1, 22, 22));

        boolean allMode = session.mode() == Session.Mode.ALL;
        String title = allMode ? "这一遍过完了" : "生词本清完了";
        g.setFont(Theme.ui(Font.BOLD, 22f));
        g.setColor(Theme.INK);
        g.drawString(title, cx + 34, cy + 62);

        int k = session.known(), u = session.unknown();
        String line1, line2;
        if (allMode) {
            line1 = "认识 " + k + " 个，不认识 " + u + " 个。";
            line2 = u > 0 ? "不认识的已经收进生词本，回头再过一遍。" : "一个都没漏，厉害。";
        } else {
            line1 = "这次记住了 " + k + " 个，还剩 " + u + " 个在本子里。";
            line2 = u > 0 ? "没记住的下次接着来。" : "生词本空了。";
        }
        g.setFont(Theme.ui(Font.PLAIN, 13.5f));
        g.setColor(Theme.INK2);
        g.drawString(line1, cx + 34, cy + 100);
        g.drawString(line2, cx + 34, cy + 126);

        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK3);
        g.drawString("生词本现在 " + app.book().size() + " 个词", cx + 34, cy + 160);
    }

    // ---------------------------------------------------------------- 小东西

    private static final class Plus {
        final int x;
        final int y;
        final long start;

        Plus(int x, int y, long start) {
            this.x = x;
            this.y = y;
            this.start = start;
        }
    }
}
