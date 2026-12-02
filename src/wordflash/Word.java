package wordflash;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 一个词条。示例行：ability [əˈbɪləti] n. 能力；才能
 * 也兼容一个词多条读音的情况：conduct [kənˈdʌkt] v. 指挥 [ˈkɒndʌkt] n. 行为
 */
public final class Word {

    /** 词性 + 一条释义 */
    public record Part(String pos, String meaning) {
        /** 释义的别名，画界面时读着顺一点 */
        public String def() {
            return meaning;
        }
    }

    /** 一条读音 + 它对应的几条释义 */
    public record Sense(String phonetic, List<Part> parts) {
    }

    public final String raw;
    public final String word;
    public final List<Sense> senses;

    private Word(String raw, String word, List<Sense> senses) {
        this.raw = raw;
        this.word = word;
        this.senses = senses;
    }

    public String key() {
        return word.toLowerCase(Locale.ROOT);
    }

    public String word() {
        return word;
    }

    /** 第一个读音，没有就是空串 */
    public String phonetic() {
        for (Sense s : senses) if (!s.phonetic().isEmpty()) return s.phonetic();
        return "";
    }

    /** 所有词性 + 释义，按行摊平 */
    public List<Part> parts() {
        List<Part> out = new ArrayList<>();
        for (Sense s : senses) out.addAll(s.parts());
        return out;
    }

    /** 用来乱序时避开首字母：取第一个字母，取不到就给 # */
    public char initial() {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (Character.isLetter(c)) return Character.toLowerCase(c);
        }
        return '#';
    }

    /** 释义总字数：自动停留时间按这个算 */
    public int meaningChars() {
        int n = 0;
        for (Sense s : senses) for (Part p : s.parts) n += p.meaning().length();
        return n;
    }

    public String text() {
        StringBuilder sb = new StringBuilder();
        for (Sense s : senses) {
            if (!s.phonetic().isEmpty()) sb.append('[').append(s.phonetic()).append("] ");
            for (Part p : s.parts) {
                if (!p.pos().isEmpty()) sb.append(p.pos()).append(' ');
                sb.append(p.meaning()).append(' ');
            }
        }
        return sb.toString().trim();
    }

    // ---------------------------------------------------------------- 解析

    private static final Pattern PHON = Pattern.compile("\\[([^\\]]*)\\]");
    private static final Pattern POS = Pattern.compile("(?<![A-Za-z])([a-z]{1,5})\\.\\s*");

    private static final Set<String> POS_SET = Set.of(
            "n", "v", "a", "ad", "adj", "adv", "prep", "pron", "num", "conj",
            "int", "interj", "vt", "vi", "aux", "art", "pl", "abbr", "phr");

    /** 一行文本 -> 词条；认不出来返回 null。 */
    public static Word parse(String line) {
        if (line == null) return null;
        String s = line.strip();
        if (s.isEmpty() || s.startsWith("#") || s.startsWith("//")) return null;

        int i = 0;
        while (i < s.length() && !Character.isWhitespace(s.charAt(i))) i++;
        if (i == 0) return null;

        String w = s.substring(0, i).strip();
        if (!hasLetter(w)) return null;
        String rest = s.substring(i).strip();
        if (rest.isEmpty()) return null;

        List<Sense> senses = parseSenses(rest);
        if (senses.isEmpty()) return null;

        boolean any = false;
        for (Sense se : senses) if (!se.parts().isEmpty() || !se.phonetic().isEmpty()) any = true;
        return any ? new Word(s, w, senses) : null;
    }

    private static boolean hasLetter(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true;
        return false;
    }

    /** rest = v. 指挥；引导 [ˈkɒndʌkt] n. 行为 —— 按读音切成几段。 */
    private static List<Sense> parseSenses(String rest) {
        List<Sense> out = new ArrayList<>();
        int i = 0;
        while (true) {
            Matcher m = PHON.matcher(rest);
            m.region(i, rest.length());
            if (!m.find()) {
                String tail = rest.substring(i).strip();
                if (!tail.isEmpty()) out.add(new Sense("", parseParts(tail)));
                break;
            }
            String before = rest.substring(i, m.start()).strip();
            String phon = m.group(1).strip();
            if (!before.isEmpty()) out.add(new Sense("", parseParts(before)));

            int nextLb = rest.indexOf('[', m.end());
            String text = (nextLb < 0 ? rest.substring(m.end()) : rest.substring(m.end(), nextLb)).strip();
            if (!text.isEmpty() || !phon.isEmpty()) out.add(new Sense(phon, parseParts(text)));

            if (nextLb < 0) break;
            i = nextLb;
        }
        return out;
    }

    /** "a. 抽象的 n. 摘要" -> [a. 抽象的][n. 摘要] */
    private static List<Part> parseParts(String text) {
        List<Part> out = new ArrayList<>();
        if (text.isEmpty()) return out;

        Matcher m = POS.matcher(text);      // 用 find(start) 手动推进，跳掉非词性的点
        int last = 0;
        String pos = "";
        int from = 0;
        while (true) {
            m.region(from, text.length());
            if (!m.find()) break;
            String token = m.group(1);
            if (!POS_SET.contains(token)) {
                from = m.start() + 1;       // 不是词性，当普通文字，继续往后找
                continue;
            }
            String seg = text.substring(last, m.start()).strip();
            if (!seg.isEmpty()) out.add(new Part(pos, seg));
            pos = token + ".";
            last = m.end();
            from = m.end();
        }
        String tail = text.substring(last).strip();
        if (!tail.isEmpty()) out.add(new Part(pos, tail));
        else if (out.isEmpty()) out.add(new Part(pos, text));
        return out;
    }
}
