package app.regor.desktop;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Pure editing rules for an eight-digit birth date. */
final class BirthDateInput {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT);

    private BirthDateInput() {}

    record Edit(String text, int caret) {}

    static Edit edit(String old, int start, int end, String inserted, int oldCaret) {
        // Accept only digits and slashes, including pasted dates already formatted.
        if (!inserted.matches("[0-9/]*")) return null;
        String before = digits(old.substring(0, start));
        String after = digits(old.substring(end));
        String input = digits(inserted);
        if (!inserted.isEmpty() && input.isEmpty()) return null;
        // A separator is derived, not editable. Backspace/Delete at a separator
        // removes the adjacent digit in the requested direction.
        if (inserted.isEmpty() && start < end && digits(old.substring(start, end)).isEmpty()) {
            if (oldCaret > start && !before.isEmpty()) before = before.substring(0, before.length() - 1);
            else if (!after.isEmpty()) after = after.substring(1);
        }
        String raw = before + input + after;
        if (raw.length() > 8) return null;
        String formatted = format(raw);
        int count = before.length() + input.length();
        int caret = 0;
        while (caret < formatted.length() && count > 0) {
            if (formatted.charAt(caret++) != '/') count--;
        }
        if (!input.isEmpty() && caret < formatted.length() && formatted.charAt(caret) == '/') caret++;
        return new Edit(formatted, caret);
    }

    static String format(String raw) {
        if (!raw.matches("[0-9]{0,8}")) throw new IllegalArgumentException("Data inválida.");
        var result = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            if (i == 2 || i == 4) result.append('/');
            result.append(raw.charAt(i));
        }
        return result.toString();
    }

    static LocalDate parse(String value) {
        return LocalDate.parse(value, DATE);
    }

    private static String digits(String value) { return value.replace("/", ""); }
}
