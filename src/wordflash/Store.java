package wordflash;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 数据就放在程序目录的 data 下，三份纯文本：
 *   词库.txt   导入进来的原始行
 *   生词本.txt 还不认识的词（也是原始行）
 *   来源.txt   上次导入的文件名，主页上显示用
 */
public final class Store {

    public static final Path DIR = Paths.get("data");
    private static final Path VOCAB  = DIR.resolve("词库.txt");
    private static final Path BOOK   = DIR.resolve("生词本.txt");
    private static final Path SOURCE = DIR.resolve("来源.txt");

    private Store() {
    }

    public static List<Word> loadVocab() {
        return read(VOCAB);
    }

    public static List<Word> loadBook() {
        return read(BOOK);
    }

    public static void saveVocab(List<Word> words) throws IOException {
        write(VOCAB, lines(words));
    }

    public static void saveBook(Collection<Word> words) throws IOException {
        write(BOOK, lines(words));
    }

    public static String loadSource() {
        try {
            if (Files.isRegularFile(SOURCE)) {
                return Files.readString(SOURCE, StandardCharsets.UTF_8).strip();
            }
        } catch (Exception ignore) {
            // 读不到就当没名字
        }
        return "";
    }

    public static void saveSource(String name) throws IOException {
        Files.createDirectories(DIR);
        Files.writeString(SOURCE, name == null ? "" : name, StandardCharsets.UTF_8);
    }

    private static List<Word> read(Path p) {
        try {
            if (!Files.isRegularFile(p)) return new ArrayList<>();
            return WordFile.parseAll(WordFile.decode(Files.readAllBytes(p)));
        } catch (Exception ignore) {
            return new ArrayList<>();
        }
    }

    private static List<String> lines(Collection<Word> words) {
        List<String> out = new ArrayList<>(words.size());
        for (Word w : words) out.add(w.raw.replace("\t", " "));
        return out;
    }

    /** 先写临时文件再换名，写一半断电也不至于把词库弄没。 */
    private static void write(Path p, List<String> lines) throws IOException {
        Files.createDirectories(DIR);
        Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
