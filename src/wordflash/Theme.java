package wordflash;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 全局视觉：跟「汐匀记账」一套配色——暖黄白底 + 朱红点缀 + 一点金。
 * 表情包贴纸只给主页用，背单词的界面一张都不放。
 */
public final class Theme {

    public static final Color BG        = new Color(0xFFF9EC);
    public static final Color SIDE      = new Color(0xF9EEDA);
    public static final Color CARD      = new Color(0xFFFFFF);
    public static final Color CARD2     = new Color(0xFFFDF8);
    public static final Color LINE      = new Color(0xF0E1C7);
    public static final Color LINE2     = new Color(0xF7EBD7);
    public static final Color INK       = new Color(0x46342E);
    public static final Color INK2      = new Color(0x8E7768);
    public static final Color INK3      = new Color(0xBFAE9E);
    public static final Color RED       = new Color(0xD2483F);
    public static final Color RED_D     = new Color(0xA93A32);
    public static final Color RED_SOFT  = new Color(0xFBE9E6);
    public static final Color GOLD      = new Color(0xDDB878);
    public static final Color GOLD_D    = new Color(0xB5883F);
    /** 「认识」时边框闪的那下黄 */
    public static final Color FLASH     = new Color(0xF2B93B);
    public static final Color SHADOW    = new Color(0x6B4A33);

    /** 表情包根目录 */
    public static final String STICKER_DIR = "F:\\我的画\\表情包4";

    public static String FAM    = "Dialog";
    public static String NUMFAM = "Dialog";
    public static String WORDFAM = "Dialog";
    /** 音标符号（ə ˈ ʌ）雅黑里没有，得单挑一个带国际音标的字体 */
    public static String IPAFAM = "Dialog";

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    static {
        Set<String> have = new HashSet<>();
        for (String s : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            have.add(s);
        }
        FAM = pick(have, "Microsoft YaHei UI", "Microsoft YaHei", "微软雅黑", "SimHei", "Dialog");
        NUMFAM = pick(have, "Bahnschrift", "Segoe UI", "Arial", "Dialog");
        // 英文单词用衬线体，暖色调里看着像本书
        WORDFAM = pick(have, "Georgia", "Cambria", "Constantia", "Times New Roman", "Segoe UI", "Dialog");
        IPAFAM = pick(have, "Segoe UI", "Arial", "Dialog");

        // 设置.txt 里写了 wordfont 就用它，省得为换个字体重新编译
        String want = setting("wordfont");
        if (want != null && want.length() > 0) {
            for (String n : have) {
                if (n.equalsIgnoreCase(want)) {
                    WORDFAM = n;
                    break;
                }
            }
        }
    }

    /** 读程序目录下的 设置.txt，支持「键=值」和「键：值」两种写法，忽略 # 注释 */
    public static String setting(String key) {
        File f = new File("设置.txt");
        if (!f.isFile()) return null;
        try {
            for (String line : java.nio.file.Files.readAllLines(f.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                int cut = s.indexOf('=');
                int cut2 = s.indexOf('：');
                if (cut < 0 || (cut2 >= 0 && cut2 < cut)) cut = cut2;
                if (cut < 0) continue;
                if (s.substring(0, cut).trim().equalsIgnoreCase(key)) {
                    return s.substring(cut + 1).trim();
                }
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private static String pick(Set<String> have, String... names) {
        for (String n : names) if (have.contains(n)) return n;
        return "Dialog";
    }

    public static Font ui(int style, float size)   { return new Font(FAM, style, 12).deriveFont(size); }
    public static Font num(int style, float size)  { return new Font(NUMFAM, style, 12).deriveFont(size); }
    public static Font word(int style, float size) { return new Font(WORDFAM, style, 12).deriveFont(size); }
    public static Font ipa(int style, float size)  { return new Font(IPAFAM, style, 12).deriveFont(size); }

    // ---------------------------------------------------------------- 贴纸

    public static BufferedImage sticker(String file, int size) {
        String key = file + "@" + size;
        if (CACHE.containsKey(key)) return CACHE.get(key);

        BufferedImage src = null;
        try {
            File f = new File(STICKER_DIR, file);
            if (f.isFile()) src = ImageIO.read(f);
        } catch (Exception ignore) {
            // 读不到就当没有，界面自己兜底
        }
        if (src == null) {
            CACHE.put(key, null);
            return null;
        }
        if (!src.getColorModel().hasAlpha()) {
            // 白底图先在原尺寸抠干净再缩，否则边缘留一圈白边
            BufferedImage tmp = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D tg = tmp.createGraphics();
            tg.drawImage(src, 0, 0, null);
            tg.dispose();
            knockOutWhite(tmp);
            src = tmp;
        }
        BufferedImage out = shrink(src, size);
        CACHE.put(key, out);
        return out;
    }

    /** 逐级减半再插值，一步缩太多会糊。 */
    private static BufferedImage shrink(BufferedImage src, int size) {
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w > size * 2) {
            w = Math.max(size, w / 2);
            h = Math.max(size, h / 2);
            BufferedImage tmp = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = tmp.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(cur, 0, 0, w, h, null);
            g.dispose();
            cur = tmp;
        }
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(cur, 0, 0, size, size, null);
        g.dispose();
        return out;
    }

    private static void knockOutWhite(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            if (r > 244 && g > 244 && b > 244) px[i] = c & 0x00FFFFFF;
        }
        img.setRGB(0, 0, w, h, px, 0, w);
    }

    /** 按 2 倍分辨率取图再缩着画，125% 缩放的屏上不发虚。 */
    public static void drawSticker(Graphics2D g, String file, double x, double y, int size) {
        BufferedImage st = sticker(file, size * 2);
        if (st == null) {
            fallbackSticker(g, x, y, size, "");
            return;
        }
        Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(st, (int) Math.round(x), (int) Math.round(y), size, size, null);
        if (old != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
    }

    public static void fallbackSticker(Graphics2D g, double x, double y, int size, String name) {
        g.setColor(RED_SOFT);
        g.fill(new Ellipse2D.Double(x, y, size, size));
        g.setColor(RED);
        g.setFont(ui(Font.BOLD, Math.max(10f, size * 0.4f)));
        FontMetrics fm = g.getFontMetrics();
        String s = name.isEmpty() ? "汐" : name.substring(0, 1);
        g.drawString(s, (float) x + (size - fm.stringWidth(s)) / 2f,
                (float) y + (size - fm.getHeight()) / 2f + fm.getAscent());
    }

    // ---------------------------------------------------------------- 绘制

    public static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    public static void fill(Graphics2D g, double x, double y, double w, double h, double r, Color c) {
        g.setColor(c);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, r, r));
    }

    public static void border(Graphics2D g, double x, double y, double w, double h, double r, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, r, r));
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    /** 卡片：几层很淡的暖色当投影 + 圆角白底 + 细边。 */
    public static void card(Graphics2D g, double x, double y, double w, double h, double r, Color fill, Color edge) {
        for (int i = 8; i >= 1; i--) {
            g.setColor(alpha(SHADOW, 2));
            g.fill(new RoundRectangle2D.Double(x - i, y - i + 3, w + i * 2, h + i * 2, r + i, r + i));
        }
        fill(g, x, y, w, h, r, fill);
        if (edge != null) border(g, x, y, w, h, r, edge);
    }

    public static void hline(Graphics2D g, double x1, double x2, double y, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1f));
        g.draw(new java.awt.geom.Line2D.Double(x1, y + 0.5, x2, y + 0.5));
    }

    public static void text(Graphics2D g, String s, double x, double y, Font f, Color c) {
        g.setFont(f);
        g.setColor(c);
        g.drawString(s, (float) x, (float) y);
    }

    public static int width(Graphics2D g, String s, Font f) {
        return g.getFontMetrics(f).stringWidth(s);
    }

    public static void textRight(Graphics2D g, String s, double right, double y, Font f, Color c) {
        text(g, s, right - width(g, s, f), y, f, c);
    }

    public static void textCenter(Graphics2D g, String s, double cx, double y, Font f, Color c) {
        text(g, s, cx - width(g, s, f) / 2.0, y, f, c);
    }

    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public static String clip(Graphics2D g, String s, Font f, int max) {
        if (width(g, s, f) <= max) return s;
        String dots = "…";
        int i = s.length();
        while (i > 0 && width(g, s.substring(0, i) + dots, f) > max) i--;
        return s.substring(0, Math.max(0, i)) + dots;
    }
}
