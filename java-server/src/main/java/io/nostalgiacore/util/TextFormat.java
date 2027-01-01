package io.nostalgiacore.util;

/** Port of the string-cleaning parts of src/utils/TextFormat.php. */
public final class TextFormat {
    private static final String COLORS = "0123456789abcdefklmnor";

    /** Port of the FORMAT_* constants of src/utils/TextFormat.php. */
    public static final String RED = "\u00a7c";
    public static final String RESET = "\u00a7r";

    private TextFormat() {
    }

    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) {
                char n = Character.toLowerCase(text.charAt(i + 1));
                if (COLORS.indexOf(n) >= 0) {
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    public static String disableAnsi(String text) {
        return text.replaceAll("\u001b\\[[0-9;]*m", "");
    }
}
