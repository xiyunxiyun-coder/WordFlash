package wordflash;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 一次「过一遍」：一堆排好序的词 + 走到哪儿 + 认不认识。 */
public final class Session {

    public enum Mode { ALL, BOOK }

    private static final Random RND = new Random();

    private final Mode mode;
    private final List<Word> queue;
    private int idx = 0;
    private int known = 0;
    private int unknown = 0;

    public Session(Mode mode, List<Word> queue) {
        this(mode, queue, 0);
    }

    /** start 是接着上次的位置：上次停在第 412 个，这次从那儿往下走。 */
    public Session(Mode mode, List<Word> queue, int start) {
        this.mode = mode;
        this.queue = queue;
        this.idx = Math.max(0, Math.min(start, Math.max(0, queue.size() - 1)));
    }

    public Mode mode() { return mode; }

    public List<Word> queue() { return queue; }

    public Word current() { return queue.get(idx); }

    public boolean hasNext() { return idx + 1 < queue.size(); }

    public void advance() { if (hasNext()) idx++; }

    public void answer(boolean knew) {
        if (knew) known++; else unknown++;
    }

    /** 看完释义发现记错了：把刚才那次「认识」改判成「不认识」。 */
    public void correctToUnknown() {
        if (known > 0) known--;
        unknown++;
    }

    public int known() { return known; }
    public int unknown() { return unknown; }
    public int size() { return queue.size(); }
    public int index() { return idx; }
    public int position() { return Math.min(idx + 1, queue.size()); }

    // ---------------------------------------------------------------- 乱序

    /**
     * 乱序，并且尽量不让前一个和后一个首字母一样。
     * 做法：按首字母分桶，每一步从「不是上一个字母」的桶里挑剩得最多的那个。
     * 某个字母的词太多、实在避不开时才挨着放。
     */
    public static List<Word> shuffled(Collection<Word> src) {
        Map<Character, List<Word>> by = new LinkedHashMap<>();
        for (Word w : src) by.computeIfAbsent(w.initial(), k -> new ArrayList<>()).add(w);
        for (List<Word> l : by.values()) Collections.shuffle(l, RND);

        List<Word> out = new ArrayList<>(src.size());
        Character last = null;
        while (out.size() < src.size()) {
            Character bestC = null;
            List<Word> best = null;
            for (Map.Entry<Character, List<Word>> e : by.entrySet()) {
                List<Word> l = e.getValue();
                if (l.isEmpty()) continue;
                if (last != null && e.getKey().equals(last)) continue;
                if (best == null || l.size() > best.size()) {
                    best = l;
                    bestC = e.getKey();
                }
            }
            if (best == null) {
                for (Map.Entry<Character, List<Word>> e : by.entrySet()) {
                    if (!e.getValue().isEmpty()) {
                        best = e.getValue();
                        bestC = e.getKey();
                        break;
                    }
                }
            }
            if (best == null) break;
            out.add(best.remove(best.size() - 1));
            last = bestC;
        }
        return out;
    }
}
