package wordflash;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 记住「全过一遍」「生词本」这两遍各走到哪儿，下次打开接着来。
 *
 * 存的是当时排好的整个顺序（词的 key），不是只存一个数字——
 * 顺序是按首字母错开随机洗的，只存数字的话下次重新洗牌，位置就对不上了。
 */
public final class Progress {

    private static final File FILE = new File("data", "进度.txt");

    public final Session.Mode mode;
    public final List<String> order;
    public final int index;
    public final String source;

    private Progress(Session.Mode mode, List<String> order, int index, String source) {
        this.mode = mode;
        this.order = order;
        this.index = index;
        this.source = source;
    }

    public static File file() {
        return FILE;
    }

    /** 某个模式存着的进度；没有、坏了、或者词都空了，都给 null。 */
    public static Progress load(Session.Mode mode) {
        if (!FILE.isFile()) return null;
        try {
            Map<String, Map<String, String>> blocks = readBlocks();
            Map<String, String> b = blocks.get(mode.name());
            if (b == null) return null;
            String raw = b.get("order");
            if (raw == null || raw.isEmpty()) return null;
            List<String> order = new ArrayList<>();
            for (String s : raw.split("\\|")) {
                String t = s.trim();
                if (!t.isEmpty()) order.add(t);
            }
            if (order.isEmpty()) return null;
            int idx;
            try {
                idx = Integer.parseInt(b.getOrDefault("index", "0"));
            } catch (NumberFormatException e) {
                idx = 0;
            }
            if (idx < 0) idx = 0;
            return new Progress(mode, order, idx, b.getOrDefault("source", ""));
        } catch (Exception e) {
            return null;
        }
    }

    /** 每答一个词、每离开一次都存一遍。写盘量很小（几万个字符），不用节流。 */
    public static void save(Session.Mode mode, List<Word> queue, int index, String source) {
        try {
            Map<String, Map<String, String>> blocks = readBlocks();
            Map<String, String> b = new LinkedHashMap<>();
            b.put("index", String.valueOf(index));
            b.put("source", source == null ? "" : source);
            StringBuilder sb = new StringBuilder();
            for (Word w : queue) {
                if (sb.length() > 0) sb.append('|');
                sb.append(w.key());
            }
            b.put("order", sb.toString());
            blocks.put(mode.name(), b);
            writeBlocks(blocks);
        } catch (Exception e) {
            // 存不下就算了，别为了记进度打断背书
        }
    }

    public static void clear(Session.Mode mode) {
        try {
            if (!FILE.isFile()) return;
            Map<String, Map<String, String>> blocks = readBlocks();
            if (blocks.remove(mode.name()) == null) return;
            if (blocks.isEmpty()) {
                FILE.delete();
            } else {
                writeBlocks(blocks);
            }
        } catch (Exception e) {
            // 同上，安静失败
        }
    }

    /**
     * 把存下来的顺序对到现在的词库上：词库可能后来又合并了、覆盖了，
     * 不在的一律跳过；剩下的空了就返回空表，调用方自己洗牌重来。
     */
    public List<Word> resolve(Map<String, Word> pool) {
        List<Word> out = new ArrayList<>();
        for (String k : order) {
            Word w = pool.get(k);
            if (w != null) out.add(w);
        }
        return out;
    }

    /** 存下来的下标对齐到「还剩下的这串词」上的位置，越界就从头开始。 */
    public int resolveIndex(int size) {
        return index >= size ? 0 : index;
    }

    // ---------------------------------------------------------------- 读写

    private static Map<String, Map<String, String>> readBlocks() throws Exception {
        Map<String, Map<String, String>> blocks = new LinkedHashMap<>();
        if (!FILE.isFile()) return blocks;   // 第一次存的时候文件还不存在，别抛
        Path p = FILE.toPath();
        List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
        Map<String, String> cur = null;
        for (String line : lines) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            if (s.startsWith("[") && s.endsWith("]")) {
                cur = new LinkedHashMap<>();
                blocks.put(s.substring(1, s.length() - 1).trim(), cur);
                continue;
            }
            if (cur == null) continue;
            int cut = s.indexOf('=');
            if (cut <= 0) continue;
            cur.put(s.substring(0, cut).trim(), s.substring(cut + 1).trim());
        }
        return blocks;
    }

    private static void writeBlocks(Map<String, Map<String, String>> blocks) throws Exception {
        File dir = FILE.getParentFile();
        if (dir != null) dir.mkdirs();
        StringBuilder sb = new StringBuilder("# 汐匀背单词 · 学习进度（删掉这个文件就从第一遍重新开始）\n");
        for (Map.Entry<String, Map<String, String>> e : blocks.entrySet()) {
            sb.append('[').append(e.getKey()).append("]\n");
            for (Map.Entry<String, String> kv : e.getValue().entrySet()) {
                sb.append(kv.getKey()).append('=').append(kv.getValue()).append('\n');
            }
            sb.append('\n');
        }
        Path tmp = new File(FILE.getPath() + ".tmp").toPath();
        Files.write(tmp, sb.toString().getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp, FILE.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            Files.move(tmp, FILE.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
