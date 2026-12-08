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
    private static final long FLASH_MS = 560;    // 回到原来那种小范围的闪
    private static final long PLUS_MS = 950;
    private static final long FADE_MS = 200;
    private static final long CHUNK_MS = 640;    // 扣掉的那截血条掉多久
    private static final long SHAKE_MS = 260;    // 过词时血条抖一下
    private static final int BAR_Y = 112;
    private static final int BAR_H = 26;

    private final App app;
    private final Session session;
    private final KeyBtn knownBtn;
    private final KeyBtn unknownBtn;
    private final Btn homeBtn;
    private final Btn againBtn;
    /** 一层多少词，`设置.txt` 里的 layersize，默认 100 */
    private final int layerSize;

    private boolean revealed;
    private boolean finished;
    /** 刚才是按「认识」答的（只有这种情况才允许看完释义改判） */
    private boolean answeredKnew;
    /** 已经改判成不认识了，同一个词只给改一次 */
    private boolean corrected;
    private long flashStart;
    private long flashEnd;
    private long shakeStart = -9999;
    private long ignoreKeysUntil;
    private final java.awt.KeyEventDispatcher keyDispatch = this::handleKey;
    private long showAt = System.currentTimeMillis();
    private final List<Plus> plusList = new ArrayList<>();
    private final List<Chunk> chunks = new ArrayList<>();
    private final Timer anim;

    public StudyView(App app, Session session) {
        this.app = app;
        this.session = session;
        this.layerSize = layerSizeFromSettings();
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
                app.onAdvance(session);   // 回主页也把位置记下来
                app.goHome();
                return true;
            }
            if (k == KeyEvent.VK_SHIFT || k == KeyEvent.VK_CONTROL || k == KeyEvent.VK_ALT
                    || k == KeyEvent.VK_WINDOWS || k == KeyEvent.VK_CAPS_LOCK) {
                return false;
            }
            if (finished) return false;   // 结算页别一按就跑，点按钮去
            // 合成输入（VK_PACKET）只有 KEY_TYPED 带得出字符，交给下面那半截处理，
            // 不然「揭晓后按 2 改判」会被这里当成「随便一个键」直接跳过去
            if (k == KeyEvent.VK_UNDEFINED) return false;
            if (revealed) {
                // 揭晓之后按 2 = 刚才看走眼了，改判成不认识；按别的下一个
                if (k == KeyEvent.VK_2 || k == KeyEvent.VK_NUMPAD2) answer(false);
                else next();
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
            if (c == '2') answer(false);   // 同上：揭晓后按 2 是改判
            else next();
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
            // 看完释义才按 2：不是「下一个」，是「我记错了」
            if (!knew && answeredKnew && !corrected) {
                correctToUnknown();
                return;
            }
            next();
            return;
        }
        Word w = session.current();
        int before = passedWords();
        session.answer(knew);
        app.onAnswer(knew, w);
        revealed = true;
        answeredKnew = knew;
        spawnChunk(before);
        if (knew) {
            flashStart = System.currentTimeMillis();
            flashEnd = flashStart + FLASH_MS;
            plusList.add(new Plus(PAD + 44, 82, flashStart));
        }
        anim.restart();   // 不管认识不认识，血条碎片都要掉
        repaint();
    }

    // ---------------------------------------------------------------- 血条

    private static int layerSizeFromSettings() {
        int m = 100;
        try {
            String s = Theme.setting("layersize");
            if (s != null && !s.trim().isEmpty()) m = Integer.parseInt(s.trim());
        } catch (Exception ignore) {
            // 写错了就当 100
        }
        return Math.max(10, Math.min(500, m));
    }

    /** 已经过掉的词数：当前这个词答完才算过去。 */
    private int passedWords() {
        return session.index() + (revealed ? 1 : 0);
    }

    private int layersTotal() {
        return Math.max(1, (session.size() + layerSize - 1) / layerSize);
    }

    /** 当前这一层是第几层（0 开始）。 */
    private int layerIndex() {
        return Math.min(layersTotal() - 1, passedWords() / layerSize);
    }

    private int wordsInLayer(int layer) {
        int rest = session.size() - layer * layerSize;
        return Math.max(1, Math.min(layerSize, rest));
    }

    /** 这一层还剩多少（0~1）。 */
    private double remainFraction() {
        int layer = layerIndex();
        int within = passedWords() - layer * layerSize;
        return Math.max(0, Math.min(1, 1.0 - within / (double) wordsInLayer(layer)));
    }

    /** 红橙黄绿青蓝紫循环，转一圈就深一档。 */
    private static final Color[] LAYER_COLORS = {
            new Color(0xD2483F), new Color(0xE07C3C), new Color(0xE2B43E), new Color(0x6FA84A),
            new Color(0x3E9E9B), new Color(0x4A6FA8), new Color(0x7C5AA8),
    };

    private static Color layerColor(int layer) {
        Color base = LAYER_COLORS[Math.floorMod(layer, LAYER_COLORS.length)];
        int cycle = layer / LAYER_COLORS.length;
        double k = Math.max(0.5, 1.0 - cycle * 0.13);
        return new Color((int) (base.getRed() * k), (int) (base.getGreen() * k), (int) (base.getBlue() * k));
    }

    private int barWidth(int W) {
        return Math.min(860, W - PAD * 2);
    }

    private int barX(int W) {
        return (W - barWidth(W)) / 2;
    }

    /** 这一刀扣掉的白色血条，扔出去让它掉。 */
    private void spawnChunk(int passedBefore) {
        int layer = Math.min(layersTotal() - 1, passedBefore / layerSize);
        int words = wordsInLayer(layer);
        int within = passedBefore - layer * layerSize;
        double fracAfter = Math.max(0, 1.0 - (within + 1) / (double) words);
        int W = getWidth();
        if (W <= 0) return;
        int bw = barWidth(W);
        double cw = Math.max(5, bw / (double) words);
        double cx = barX(W) + bw * fracAfter;
        chunks.add(new Chunk(cx, BAR_Y, cw, BAR_H));
        shakeStart = System.currentTimeMillis();
    }

    /** 认识答错了：分数退回去，词收进生词本，界面上给一句话。 */
    private void correctToUnknown() {
        Word w = session.current();
        session.correctToUnknown();
        app.onCorrect(w);
        corrected = true;
        repaint();
    }

    private void next() {
        if (finished) return;
        if (session.hasNext()) {
            session.advance();
            revealed = false;
            answeredKnew = false;
            corrected = false;
            startFade();
            requestFocusInWindow();
            app.onAdvance(session);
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
        app.onFinish(session);   // 这一遍过完了，进度作废，下次从头洗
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

        // 血条碎片自由落体：越掉越快，同时淡掉
        if (!chunks.isEmpty()) {
            for (Chunk c : chunks) {
                c.vy += 0.62;
                c.y += c.vy;
            }
            chunks.removeIf(c -> now - c.start > CHUNK_MS);
        }

        repaint();
        boolean idle = plusList.isEmpty() && flashEnd == 0 && chunks.isEmpty()
                && now - shakeStart > SHAKE_MS + 40
                && now - showAt > FADE_MS + 60;
        if (idle) anim.stop();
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
            drawChunks(g);
            drawFlash(g, W, H);
            drawPlus(g);
            drawCorrectPill(g, w, W, H);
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

        drawHealth(g, W);
    }

    /**
     * 一条《重生细胞》那样的血条：一条代表当前这一层，左上角写着还剩几层。
     * 过掉一个词就按比例扣一截，扣掉那截变白、往下掉、淡掉。
     */
    private void drawHealth(Graphics2D g, int W) {
        long now = System.currentTimeMillis();
        int bw = barWidth(W), bx = barX(W), by = BAR_Y;
        int layer = layerIndex();
        int left = Math.max(0, layersTotal() - layer - (remainFraction() <= 0.001 ? 1 : 0));

        // 过词那一下抖一抖：上下左右各晃几下，越抖越小，260ms 停
        long since = now - shakeStart;
        if (since >= 0 && since < SHAKE_MS) {
            double k = 1.0 - since / (double) SHAKE_MS;
            bx += (int) Math.round(7 * k * Math.sin(since * 0.085));
            by += (int) Math.round(4.5 * k * Math.sin(since * 0.125 + 0.9));
        }

        g.setFont(Theme.ui(Font.PLAIN, 12f));
        g.setColor(Theme.INK2);
        g.drawString(left > 0 ? "还剩 " + left + " 层" : "最后一层", barX(W), by - 11);

        // 槽：比背景深一点，扣掉的那截才看得出来（角做小一点，太圆了断口像突然变方）
        g.setColor(Theme.mix(Theme.LINE, Theme.BG, 0.35));
        g.fill(new RoundRectangle2D.Double(bx, by, bw, BAR_H, 4, 4));
        g.setColor(Theme.LINE);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(bx + 0.5, by + 0.5, bw - 1, BAR_H - 1, 4, 4));

        // 血
        double f = remainFraction();
        if (f > 0.001) {
            int w = (int) Math.round((bw - 6) * f);
            Color c = layerColor(layer);
            g.setColor(c);
            g.fill(new RoundRectangle2D.Double(bx + 3, by + 3, w, BAR_H - 6, 2, 2));
            g.setColor(Theme.alpha(Color.WHITE, 46));
            g.fill(new RoundRectangle2D.Double(bx + 5, by + 5, Math.max(0, w - 4), (BAR_H - 6) / 2.0, 2, 2));
        }
    }

    /** 掉下去的那些黑条。 */
    private void drawChunks(Graphics2D g) {
        long now = System.currentTimeMillis();
        Color dark = Theme.mix(Theme.INK, Color.BLACK, 0.5);
        for (Chunk c : chunks) {
            double t = (now - c.start) / (double) CHUNK_MS;
            if (t < 0 || t > 1) continue;
            int alpha = (int) (215 * (1 - t * t));
            if (alpha <= 3) continue;
            g.setColor(new Color(0, 0, 0, alpha / 7));
            g.fill(new RoundRectangle2D.Double(c.x + 1, c.y + 2, c.w, c.h, 2, 2));
            g.setColor(Theme.alpha(dark, alpha));
            g.fill(new RoundRectangle2D.Double(c.x, c.y, c.w, c.h, 2, 2));
            // 头顶留一丝反光，不然纯黑一块看不清是条子断下来的
            g.setColor(Theme.alpha(Color.WHITE, (int) (alpha * 0.12)));
            g.fill(new RoundRectangle2D.Double(c.x + 1, c.y + 1, Math.max(0, c.w - 2), c.h / 2.0, 1, 1));
        }
    }

    private void drawWord(Graphics2D g, Word w, int W, int H) {
        String text = w.word();
        Font wf = fitFont(g, text, W - PAD * 2 - 20, wordBaseSize(g), 42f);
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

    /**
     * 按大写字母的实高反推字号：Minion、Georgia、雅黑这些小写字高差得挺多，
     * 同样 78 号看着能差一截。量一个 H 的实际高度，让每个字体看上去一样大。
     */
    private float wordBaseSize(Graphics2D g) {
        Font probe = Theme.word(Font.BOLD, 100f);
        java.awt.geom.Rectangle2D r = probe.createGlyphVector(g.getFontRenderContext(), "H").getVisualBounds();
        float cap = (float) Math.max(1.0, r.getHeight());
        float size = 54f * 100f / cap;
        return Math.max(42f, Math.min(96f, size));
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

    private void drawCorrectPill(Graphics2D g, Word w, int W, int H) {
        if (!revealed || !corrected) return;
        int lines = Math.max(1, w.parts().size());
        int y = (int) (H * 0.42) + 84 + lines * 36 + 6;

        String text = "已改判成不认识，收进生词本了";
        g.setFont(Theme.ui(Font.PLAIN, 12.5f));
        FontMetrics fm = g.getFontMetrics();
        int pw = fm.stringWidth(text) + 28, ph = 26;
        int x = (W - pw) / 2;
        g.setColor(Theme.RED_SOFT);
        g.fill(new RoundRectangle2D.Double(x, y - 17, pw, ph, 13, 13));
        g.setColor(Theme.RED);
        g.drawString(text, x + 14, y + 1);
    }

    private void drawHint(Graphics2D g, int W, int H) {
        Object[] tokens;
        if (!revealed) {
            tokens = new Object[]{'1', "认识", '2', "不认识"};
        } else if (answeredKnew && !corrected) {
            tokens = new Object[]{'2', "改判不认识", "·", "其他键 下一个", "·", "Esc 主页"};
        } else if (corrected) {
            tokens = new Object[]{"按任意键下一个", "·", "Esc 主页"};
        } else {
            tokens = new Object[]{"随便按一个键", "·", "下一个", "·", "Esc 主页"};
        }

        Font tf = Theme.ui(Font.PLAIN, 12f);
        Font kf = Theme.num(Font.BOLD, 11f);
        int gap = 10, nearGap = 7;
        int total = 0;
        for (int i = 0; i < tokens.length; i++) {
            Object t = tokens[i];
            if (i > 0) total += (t instanceof Character || tokens[i - 1] instanceof Character) ? nearGap : gap;
            total += t instanceof Character ? capWidth(g, kf, String.valueOf((Character) t))
                    : g.getFontMetrics(tf).stringWidth((String) t);
        }

        int x = (W - total) / 2, y = H - 46;
        boolean hotCap = revealed && answeredKnew && !corrected;
        for (int i = 0; i < tokens.length; i++) {
            Object t = tokens[i];
            if (i > 0) x += (t instanceof Character || tokens[i - 1] instanceof Character) ? nearGap : gap;
            if (t instanceof Character) {
                x = drawCap(g, kf, String.valueOf((Character) t), x, y, hotCap && i == 0);
            } else {
                g.setFont(tf);
                g.setColor(Theme.INK2);
                String s = (String) t;
                g.drawString(s, x, y);
                x += g.getFontMetrics().stringWidth(s);
            }
        }
    }

    /** 键帽宽度：跟 KeyBtn 里那个小方块一个长相。 */
    private int capWidth(Graphics2D g, Font kf, String s) {
        g.setFont(kf);
        return Math.max(19, g.getFontMetrics().stringWidth(s) + 13);
    }

    private int drawCap(Graphics2D g, Font kf, String s, int x, int baselineY, boolean hot) {
        int w = capWidth(g, kf, s), h = 19;
        int y = baselineY - 14;
        g.setColor(hot ? Theme.RED_SOFT : Theme.CARD2);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 6, 6));
        g.setColor(hot ? Theme.RED : Theme.LINE);
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 6, 6));
        g.setFont(kf);
        g.setColor(hot ? Theme.RED : Theme.INK2);
        g.drawString(s, x + (w - g.getFontMetrics().stringWidth(s)) / 2f, y + 13);
        return x + w;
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
            line1 = "认识 " + k + " 个，不认识 " + u + " 个" + rate(k, u) + "。";
            line2 = u > 0 ? "不认识的已经收进生词本，回头再过一遍。" : "一个都没漏，厉害。";
        } else {
            line1 = "这次记住了 " + k + " 个，还剩 " + u + " 个在本子里" + rate(k, u) + "。";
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

    /** 正确率，写在结算那两行后面。 */
    private static String rate(int known, int unknown) {
        int all = known + unknown;
        if (all <= 0) return "";
        return "，正确率 " + Math.round(known * 100f / all) + "%";
    }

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

    /** 血条上崩下来的一截。 */
    private static final class Chunk {
        double x;
        double y;
        final double w;
        final double h;
        final long start;
        double vy;

        Chunk(double x, double y, double w, double h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.start = System.currentTimeMillis();
        }
    }
}
