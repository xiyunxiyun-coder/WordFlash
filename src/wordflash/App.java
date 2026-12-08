package wordflash;

import wordflash.ui.Ask;
import wordflash.ui.HomeView;
import wordflash.ui.StudyView;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 主窗口：主页和背单词界面之间来回换。 */
public final class App extends JFrame {

    private static final String HOME = "home";
    private static final String STUDY = "study";

    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final HomeView home;

    private final Map<String, Word> vocab = new LinkedHashMap<>();
    private final Map<String, Word> book = new LinkedHashMap<>();
    private String source = "";
    private StudyView study;
    private File lastDir;

    public App() {
        super("汐匀背单词");
        load();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(940, 700));
        setSize(1080, 780);
        setLocationRelativeTo(null);
        List<Image> icons = loadIcons();
        if (!icons.isEmpty()) setIconImages(icons);

        home = new HomeView(this);
        root.setOpaque(true);
        root.setBackground(Theme.BG);
        root.add(home, HOME);
        setContentPane(root);
        home.refresh();
    }

    private void load() {
        for (Word w : Store.loadVocab()) vocab.put(w.key(), w);
        for (Word w : Store.loadBook()) book.put(w.key(), w);
        source = Store.loadSource();
    }

    /**
     * 窗口图标：优先用 res/icon.png（原图 1220×1220），按 16~256 逐级缩下去。
     * 一步缩会糊，所以先减半到 2 倍以内再缩到目标尺寸。
     */
    private static List<Image> loadIcons() {
        List<Image> out = new ArrayList<>();
        java.awt.image.BufferedImage src = null;
        // jar 里带一份，单文件拷走也有图标
        try (java.io.InputStream in = App.class.getResourceAsStream("/wordflash/res/icon.png")) {
            if (in != null) src = javax.imageio.ImageIO.read(in);
        } catch (Exception ignore) {
            // 无所谓，下面还会试工作目录
        }
        if (src == null) {
            File f = new File("res", "icon.png");
            if (f.isFile()) {
                try {
                    src = javax.imageio.ImageIO.read(f);
                } catch (Exception ignore) {
                    // 读不出来就退回贴纸，不影响启动
                }
            }
        }
        if (src != null) {
            // 原图四周留了一圈奶油底色，先裁到深色外框，小尺寸才不会糊成一团
            java.awt.image.BufferedImage base = trim(src);
            for (int size : new int[]{16, 24, 32, 48, 64, 128, 256}) {
                out.add(scaleIcon(base, size));
            }
        }
        if (out.isEmpty()) {
            java.awt.image.BufferedImage st = Theme.sticker("我_09.png", 64);
            if (st != null) out.add(st);
        }
        return out;
    }

    /**
     * 裁到「深色外框」那一圈，再补成正方形、留一点边。
     * 找不到深色像素就用原图，别把图标裁没了。
     */
    private static java.awt.image.BufferedImage trim(java.awt.image.BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = src.getRGB(0, 0, w, h, null, 0, w);
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int p = px[row + x];
                if (((p >>> 24) & 0xff) < 20) continue;
                int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
                if (r + g + b < 300) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < 0) return src;

        int cx = (minX + maxX) / 2, cy = (minY + maxY) / 2;
        int side = (int) (Math.max(maxX - minX, maxY - minY) * 1.06);
        side = Math.min(side, Math.min(w, h));
        int x0 = Math.max(0, Math.min(w - side, cx - side / 2));
        int y0 = Math.max(0, Math.min(h - side, cy - side / 2));
        return src.getSubimage(x0, y0, side, side);
    }

    private static Image scaleIcon(java.awt.image.BufferedImage src, int size) {
        java.awt.image.BufferedImage cur = src;
        while (cur.getWidth() / 2 >= size && cur.getWidth() > size) {
            cur = half(cur);
        }
        java.awt.image.BufferedImage dst =
                new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(cur, 0, 0, size, size, null);
        g.dispose();
        return dst;
    }

    private static java.awt.image.BufferedImage half(java.awt.image.BufferedImage src) {
        int w = Math.max(1, src.getWidth() / 2), h = Math.max(1, src.getHeight() / 2);
        java.awt.image.BufferedImage dst =
                new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    public Collection<Word> vocab() { return vocab.values(); }
    public Collection<Word> book() { return book.values(); }
    public String sourceName() { return source.isEmpty() ? "还没导入" : source; }

    public String today() {
        LocalDate d = LocalDate.now();
        String[] wd = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return d.getMonthValue() + "月" + d.getDayOfMonth() + "日 · " + wd[d.getDayOfWeek().getValue() - 1];
    }

    // ---------------------------------------------------------------- 切换

    public void startAll() {
        if (vocab.isEmpty()) return;
        start(Session.Mode.ALL, vocab, () -> Session.shuffled(vocab.values()));
    }

    public void startBook() {
        if (book.isEmpty()) return;
        start(Session.Mode.BOOK, book, () -> Session.shuffled(book.values()));
    }

    /** 把这一遍的进度清掉，从第一遍重新洗牌开始（主页按 R）。 */
    public void restartAll() {
        if (vocab.isEmpty()) return;
        Progress.clear(Session.Mode.ALL);
        begin(new Session(Session.Mode.ALL, Session.shuffled(vocab.values())), true);
        home.refresh();
    }

    /**
     * 开始一遍，能接上就接上：
     * 上次存过顺序、并且里面的词现在还在，就从那个位置往下走；
     * 否则重新洗一遍，顺手把这次的顺序存下来。
     */
    private void start(Session.Mode mode, Map<String, Word> pool, java.util.function.Supplier<List<Word>> fresh) {
        Progress saved = Progress.load(mode);
        List<Word> queue = null;
        int at = 0;
        if (saved != null) {
            List<Word> same = saved.resolve(pool);
            if (!same.isEmpty()) {
                queue = same;
                at = saved.resolveIndex(same.size());
            }
        }
        if (queue == null) queue = fresh.get();
        if (queue.isEmpty()) return;
        begin(new Session(mode, queue, at), at == 0);
    }

    /** atTop=true 表示这是新洗的一遍，把顺序存下来，下次好接着走。 */
    private void begin(Session s, boolean saveNow) {
        if (study != null) {
            study.stop();
            root.remove(study);
            study = null;
        }
        study = new StudyView(this, s);
        root.add(study, STUDY);
        cards.show(root, STUDY);
        study.focusWord();
        if (saveNow) Progress.save(s.mode(), s.queue(), s.index(), source);
    }

    /** 每往前走一个词就存一次，下次打开从这儿接着来。 */
    public void onAdvance(Session s) {
        Progress.save(s.mode(), s.queue(), s.index(), source);
    }

    /** 这一遍过完了，进度就没用了。 */
    public void onFinish(Session s) {
        Progress.clear(s.mode());
    }

    public Progress savedProgress(Session.Mode mode) {
        return Progress.load(mode);
    }

    public void goHome() {
        cards.show(root, HOME);
        if (study != null) {
            study.stop();
            root.remove(study);
            study = null;
        }
        home.refresh();
    }

    // ---------------------------------------------------------------- 作答

    /** 答完一个词：认识的从生词本划掉，不认识的收进去。 */
    public void onAnswer(boolean knew, Word w) {
        if (knew) {
            book.remove(w.key());
        } else if (!book.containsKey(w.key())) {
            book.put(w.key(), w);
        }
        saveBookQuietly();
    }

    /**
     * 看完答案发现记错了：这个词其实不认识，重新收进生词本。
     * 生词本那一遍里已经把它划掉了，这里再放回去。
     */
    public void onCorrect(Word w) {
        book.put(w.key(), w);
        saveBookQuietly();
    }

    private void saveBookQuietly() {        try {
            Store.saveBook(book.values());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "生词本写不进去：" + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- 导入

    /**
     * 找随程序走的「词库」文件夹：先看 jar 旁边，再看 exe 所在的那层
     * （jpackage 打出来的 app-image 里 jar 埋在 app\ 下面，词库放在外层）。
     */
    private static File shippedLibrary() {
        File base;
        try {
            base = new File(App.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception e) {
            return null;
        }
        while (base != null && !base.isDirectory()) base = base.getParentFile();
        for (File dir : new File[]{base, base == null ? null : base.getParentFile()}) {
            if (dir == null) continue;
            File lib = new File(dir, "词库");
            if (lib.isDirectory()) return lib;
        }
        return null;
    }

    public void importWords() {
        File start = lastDir;
        if (start == null || !start.isDirectory()) {
            File lib = shippedLibrary();
            start = lib != null ? lib : new File(".");
        }
        JFileChooser fc = new JFileChooser(start);
        fc.setDialogTitle("选一个 txt 词库");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("文本词库 (*.txt)", "txt"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        lastDir = f.getParentFile();

        List<Word> parsed;
        try {
            parsed = WordFile.read(f);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "读不了这个文件：" + e.getMessage());
            return;
        }
        if (parsed.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "没认出单词来。\n每行大概是这个格式：\nword [音标] 词性. 释义");
            return;
        }

        if (vocab.isEmpty()) {
            replaceVocab(parsed, f.getName());
            home.refresh();
            return;
        }

        String pick = Ask.ask(this, "已经有一份词库了",
                "现在这份是「" + sourceName() + "」，共 " + vocab.size() + " 个词。\n" +
                        "新导入的「" + f.getName() + "」有 " + parsed.size() + " 个词，要怎么放？",
                "合并进来", "覆盖换掉", "算了");
        if (pick == null || "算了".equals(pick)) return;
        if ("覆盖换掉".equals(pick)) {
            replaceVocab(parsed, f.getName());
        } else {
            for (Word w : parsed) vocab.putIfAbsent(w.key(), w);
            source = f.getName();
            try {
                Store.saveVocab(new ArrayList<>(vocab.values()));
                Store.saveSource(source);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "词库写不进去：" + e.getMessage());
                return;
            }
        }
        home.refresh();
    }

    private void replaceVocab(List<Word> parsed, String name) {
        vocab.clear();
        for (Word w : parsed) vocab.putIfAbsent(w.key(), w);
        source = name;
        try {
            Store.saveVocab(new ArrayList<>(vocab.values()));
            Store.saveSource(name);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "词库写不进去：" + e.getMessage());
        }
    }
}
