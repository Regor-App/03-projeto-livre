import java.io.IOException;
import java.math.BigInteger;
import java.util.*;

/** Small dependency-free parser for the public GitHub releases API. */
final class ReleaseCatalog {
    private static final List<String> PLATFORMS = List.of("win", "mac", "mac-aarch64", "linux");
    record Page(List<String> tags, int count) {}
    static boolean validTag(String tag) {
        return tag != null && tag.matches("v[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}");
    }
    static void validateManifest(Properties manifest, String expected) throws IOException {
        String tag = manifest.getProperty("version");
        if (!validTag(tag) || (expected != null && !expected.equals(tag))) throw new IOException("Versão do manifesto inválida.");
        for (String platform : PLATFORMS) {
            if (!manifest.getProperty("sha." + platform, "").matches("[a-fA-F0-9]{64}"))
                throw new IOException("Manifesto sem checksum válido.");
        }
    }
    static List<String> ordered(String latest, List<String> tags) {
        var result = new ArrayList<>(new LinkedHashSet<>(tags.stream().filter(ReleaseCatalog::validTag).toList()));
        if (validTag(latest) && !result.contains(latest)) result.add(latest);
        result.sort((a, b) -> compare(b, a));
        return result;
    }
    private static int compare(String a, String b) {
        String[] x = a.substring(1).split("\\."), y = b.substring(1).split("\\.");
        for (int i = 0; i < 3; i++) {
            int result = new BigInteger(x[i]).compareTo(new BigInteger(y[i]));
            if (result != 0) return result;
        }
        return 0;
    }
    static Page parse(String json) throws IOException {
        Object parsed = new Parser(json).read();
        if (!(parsed instanceof List<?> rows)) throw new IOException("Resposta de releases inválida.");
        var tags = new ArrayList<String>();
        for (Object row : rows) {
            if (!(row instanceof Map<?, ?> release) || !Boolean.FALSE.equals(release.get("draft"))
                || !Boolean.FALSE.equals(release.get("prerelease")) || !(release.get("tag_name") instanceof String tag)
                || !validTag(tag) || !(release.get("assets") instanceof List<?> assets)) continue;
            var names = new HashSet<String>();
            for (Object asset : assets) if (asset instanceof Map<?, ?> m && m.get("name") instanceof String name) names.add(name);
            if (names.contains("release.properties") && PLATFORMS.stream().allMatch(p -> names.contains("Regor-" + p + ".jar"))) tags.add(tag);
        }
        return new Page(List.copyOf(tags), rows.size());
    }
    private static final class Parser {
        private final String text;
        private int pos;
        Parser(String text) { this.text = text; }
        Object read() throws IOException {
            Object value = value(0);
            spaces();
            if (pos != text.length()) throw invalid();
            return value;
        }
        private Object value(int depth) throws IOException {
            if (depth > 64) throw invalid();
            spaces();
            if (pos >= text.length()) throw invalid();
            char c = text.charAt(pos);
            if (c == '"') return string();
            if (c == '{') {
                pos++;
                var map = new LinkedHashMap<String, Object>();
                if (take('}')) return map;
                do {
                    spaces();
                    String key = string();
                    if (!take(':')) throw invalid();
                    map.put(key, value(depth + 1));
                } while (take(','));
                if (!take('}')) throw invalid();
                return map;
            }
            if (c == '[') {
                pos++;
                var list = new ArrayList<>();
                if (take(']')) return list;
                do { list.add(value(depth + 1)); } while (take(','));
                if (!take(']')) throw invalid();
                return list;
            }
            if (text.startsWith("true", pos)) { pos += 4; return true; }
            if (text.startsWith("false", pos)) { pos += 5; return false; }
            if (text.startsWith("null", pos)) { pos += 4; return null; }
            int start = pos;
            while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
            if (start == pos) throw invalid();
            String number = text.substring(start, pos);
            if (!number.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) throw invalid();
            return number;
        }
        private String string() throws IOException {
            if (pos >= text.length() || text.charAt(pos++) != '"') throw invalid();
            var out = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') return out.toString();
                if (c < 32) throw invalid();
                if (c != '\\') { out.append(c); continue; }
                if (pos >= text.length()) throw invalid();
                switch (text.charAt(pos++)) {
                    case '"', '\\', '/' -> out.append(text.charAt(pos - 1));
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'u' -> {
                        if (pos + 4 > text.length()) throw invalid();
                        try { out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16)); }
                        catch (NumberFormatException error) { throw invalid(); }
                        pos += 4;
                    }
                    default -> throw invalid();
                }
            }
            throw invalid();
        }
        private void spaces() { while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++; }
        private boolean take(char c) { spaces(); if (pos < text.length() && text.charAt(pos) == c) { pos++; return true; } return false; }
        private IOException invalid() { return new IOException("JSON de releases inválido."); }
    }
}
