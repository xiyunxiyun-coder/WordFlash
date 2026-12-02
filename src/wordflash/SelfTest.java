package wordflash;

import java.io.File;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** 不开窗口的自检：解析、去重、乱序、编码。 */
public final class SelfTest {

    private static int fails = 0;

    public static void main(String[] args) {
        parseOne();
        parseTwoReadings();
        parseTwoPos();
        parseOddWords();
        parseDirty();
        shuffleNoRepeat();
        decodeGbk();
        realFile();

        if (fails == 0) {
            System.out.println("全部通过");
        } else {
            System.out.println("失败 " + fails + " 项");
            System.exit(1);
        }
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            System.out.println("  ok   " + name);
        } else {
            fails++;
            System.out.println("  FAIL " + name + "  " + detail);
        }
    }

    private static void parseOne() {
        Word w = Word.parse("abandon [əˈbændən] v. 抛弃，舍弃，放弃");
        check("普通行", w != null
                && "abandon".equals(w.word)
                && w.senses.size() == 1
                && w.senses.get(0).parts().size() == 1
                && "v.".equals(w.senses.get(0).parts().get(0).pos())
                && w.senses.get(0).parts().get(0).meaning().startsWith("抛弃")
                && "əˈbændən".equals(w.senses.get(0).phonetic()),
                String.valueOf(w == null ? "null" : w.text()));
    }

    private static void parseTwoReadings() {
        Word w = Word.parse("conduct [kənˈdʌkt] v. 指挥；引导；实施 [ˈkɒndʌkt] n. 行为");
        boolean ok = w != null && w.senses.size() == 2
                && "v.".equals(w.senses.get(0).parts().get(0).pos())
                && "n.".equals(w.senses.get(1).parts().get(0).pos())
                && "ˈkɒndʌkt".equals(w.senses.get(1).phonetic());
        check("两个读音", ok, w == null ? "null" : w.text());
    }

    private static void parseTwoPos() {
        Word w = Word.parse("abstract [ˈæbrstrækt] a. 抽象的 n. 摘要");
        boolean ok = w != null && w.senses.size() == 1 && w.senses.get(0).parts().size() == 2
                && "a.".equals(w.senses.get(0).parts().get(0).pos())
                && "n.".equals(w.senses.get(0).parts().get(1).pos())
                && "摘要".equals(w.senses.get(0).parts().get(1).meaning());
        check("一词性多", ok, w == null ? "null" : w.text());
    }

    private static void parseOddWords() {
        Word a = Word.parse("afterward(s) ['ɑːftəwəd(z)] ad. 后来");
        check("带括号的词", a != null && "afterward(s)".equals(a.word) && a.initial() == 'a',
                a == null ? "null" : a.word);

        Word c = Word.parse("café ['kæfei] n. 咖啡馆");
        check("带重音符号", c != null && c.initial() == 'c', c == null ? "null" : c.word);

        Word p = Word.parse("apple 苹果");
        check("没有音标词性", p != null && !p.senses.isEmpty()
                        && !p.senses.get(0).parts().isEmpty()
                        && "苹果".equals(p.senses.get(0).parts().get(0).meaning()),
                p == null ? "null" : p.text());
    }

    private static void parseDirty() {
        check("注释行不算词", Word.parse("# 这是注释") == null, "");
        check("空行不算词", Word.parse("   ") == null, "");
        List<Word> list = WordFile.parseAll(
                "apple [ˈæpl] n. 苹果\n\napple [ˈæpl] n. 苹果\nbook [bʊk] n. 书\n");
        check("重复词去重", list.size() == 2, "size=" + list.size());
    }

    private static void shuffleNoRepeat() {
        List<Word> src = new ArrayList<>();
        char[] groups = {'a', 'b', 'c', 'd'};
        int n = 0;
        for (char g : groups) {
            for (int i = 0; i < 12; i++) {
                src.add(Word.parse(g + "word" + (n++) + " [x] n. 测试"));
            }
        }
        boolean ok = true;
        for (int round = 0; round < 30 && ok; round++) {
            List<Word> sh = Session.shuffled(src);
            if (sh.size() != src.size()) {
                ok = false;
                break;
            }
            for (int i = 1; i < sh.size(); i++) {
                if (sh.get(i).initial() == sh.get(i - 1).initial()) {
                    ok = false;
                    break;
                }
            }
        }
        check("乱序且首字母不挨着", ok, "");

        List<Word> one = new ArrayList<>();
        for (int i = 0; i < 5; i++) one.add(Word.parse("a" + i + " [x] n. 测试"));
        List<Word> sh = Session.shuffled(one);
        check("单字母也能排完", sh.size() == 5, "size=" + sh.size());
    }

    private static void decodeGbk() {
        String text = "apple [ˈæpl] n. 苹果";
        byte[] gbk = text.getBytes(Charset.forName("GB18030"));
        String back = WordFile.decode(gbk);
        check("GBK 能读", back.contains("苹果"), back);
        String back2 = WordFile.decode(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        check("UTF-8 能读", back2.contains("苹果"), back2);
    }

    private static void realFile() {
        File f = new File("C:\\Users\\Administrator\\Desktop\\3500.txt");
        if (!f.isFile()) {
            System.out.println("  skip 桌面 3500.txt 不在，跳过整库测试");
            return;
        }
        List<Word> all;
        try {
            all = WordFile.read(f);
        } catch (Exception e) {
            check("整库读入", false, e.toString());
            return;
        }
        int bad = 0;
        int noPart = 0;
        for (Word w : all) {
            if (w.senses.isEmpty()) bad++;
            int parts = 0;
            for (Word.Sense s : w.senses) parts += s.parts().size();
            if (parts == 0) noPart++;
        }
        check("整库读入", all.size() > 900, "size=" + all.size());
        check("整库没有空词条", bad == 0 && noPart == 0, "bad=" + bad + " noPart=" + noPart);
    }
}
