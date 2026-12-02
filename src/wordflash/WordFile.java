package wordflash;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 读词库 txt：UTF-8 / 带 BOM 的 UTF-8 / GBK 都认。 */
public final class WordFile {

    private WordFile() {
    }

    public static List<Word> read(File f) throws IOException {
        return parseAll(decode(Files.readAllBytes(f.toPath())));
    }

    public static List<Word> parseAll(String text) {
        List<Word> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String line : text.split("\r?\n|\r")) {
            Word w = Word.parse(line);
            if (w == null) continue;
            if (!seen.add(w.key())) continue;   // 同一个词只留第一条
            out.add(w);
        }
        return out;
    }

    public static String decode(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) {
            return new String(b, 3, b.length - 3, StandardCharsets.UTF_8);
        }
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) {
            return new String(b, 2, b.length - 2, StandardCharsets.UTF_16LE);
        }
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) {
            return new String(b, 2, b.length - 2, StandardCharsets.UTF_16BE);
        }
        try {
            CharsetDecoder dec = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return dec.decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            // 国内不少单词表是 GBK，兜一下
            try {
                return new String(b, Charset.forName("GB18030"));
            } catch (Exception ignore) {
                return new String(b, StandardCharsets.UTF_8);
            }
        }
    }
}
