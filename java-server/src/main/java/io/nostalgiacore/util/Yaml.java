package io.nostalgiacore.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal YAML subset used by the player data files. The emitter mirrors the
 * output of PHP's yaml_emit() (as written by src/utils/Config.php) so the same
 * players/&lt;name&gt;.yml files can be shared with the original server.
 */
public final class Yaml {
    private Yaml() {
    }

    // --------------------------------------------------------------- reading

    private static final class Line {
        final int indent;
        final String text;

        Line(int indent, String text) {
            this.indent = indent;
            this.text = text;
        }
    }

    private static List<Line> lines;
    private static int index;

    public static Object parse(String content) {
        List<Line> list = new ArrayList<>();
        for (String raw : content.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.equals("---") || trimmed.equals("...")
                    || trimmed.startsWith("%YAML")) {
                continue;
            }
            int indent = 0;
            while (indent < raw.length() && raw.charAt(indent) == ' ') {
                indent++;
            }
            list.add(new Line(indent, raw.substring(indent)));
        }
        lines = list;
        index = 0;
        if (lines.isEmpty()) {
            return new LinkedHashMap<String, Object>();
        }
        return parseBlock(lines.get(0).indent);
    }

    private static Object parseBlock(int indent) {
        if (index >= lines.size()) {
            return null;
        }
        Line line = lines.get(index);
        if (line.text.startsWith("- ") || line.text.equals("-")) {
            return parseList(indent);
        }
        return parseMap(indent);
    }

    private static Map<String, Object> parseMap(int indent) {
        return parseMap(indent, null, null);
    }

    private static Map<String, Object> parseMap(int indent, String firstKey, String firstRest) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (firstKey != null) {
            putEntry(map, firstKey, firstRest, indent);
        }
        while (index < lines.size()) {
            Line line = lines.get(index);
            if (line.indent < indent) {
                break;
            }
            if (line.indent > indent) {
                index++;
                continue;
            }
            if (line.text.startsWith("- ") || line.text.equals("-")) {
                break;
            }
            int colon = keyColon(line.text);
            if (colon < 0) {
                index++;
                continue;
            }
            String key = unquote(line.text.substring(0, colon).trim());
            String rest = line.text.substring(colon + 1).trim();
            index++;
            putEntry(map, key, rest, indent);
        }
        return map;
    }

    private static void putEntry(Map<String, Object> map, String key, String rest, int indent) {
        if (rest.isEmpty()) {
            if (index < lines.size()) {
                Line next = lines.get(index);
                if (next.indent > indent) {
                    map.put(key, parseBlock(next.indent));
                } else if (next.indent == indent && (next.text.startsWith("- ") || next.text.equals("-"))) {
                    map.put(key, parseList(indent));
                } else {
                    map.put(key, null);
                }
            } else {
                map.put(key, null);
            }
        } else {
            map.put(key, parseScalar(rest));
        }
    }

    private static List<Object> parseList(int indent) {
        List<Object> list = new ArrayList<>();
        while (index < lines.size()) {
            Line line = lines.get(index);
            if (line.indent != indent || !(line.text.startsWith("- ") || line.text.equals("-"))) {
                break;
            }
            index++;
            String rest = line.text.equals("-") ? "" : line.text.substring(2);
            if (rest.isEmpty()) {
                if (index < lines.size() && lines.get(index).indent > indent) {
                    list.add(parseBlock(lines.get(index).indent));
                } else {
                    list.add(null);
                }
            } else if (rest.startsWith("- ")) {
                list.add(parseInlineList(rest.substring(2), indent + 2));
            } else {
                int colon = keyColon(rest);
                if (colon > 0) {
                    list.add(parseMap(indent + 2, unquote(rest.substring(0, colon).trim()),
                            rest.substring(colon + 1).trim()));
                } else {
                    list.add(parseScalar(rest));
                }
            }
        }
        return list;
    }

    private static List<Object> parseInlineList(String first, int indent) {
        List<Object> nested = new ArrayList<>();
        if (first.startsWith("- ")) {
            nested.add(parseInlineList(first.substring(2), indent + 2));
        } else {
            nested.add(parseScalar(first));
        }
        while (index < lines.size()) {
            Line line = lines.get(index);
            if (line.indent != indent || !(line.text.startsWith("- ") || line.text.equals("-"))) {
                break;
            }
            index++;
            String rest = line.text.equals("-") ? "" : line.text.substring(2);
            if (rest.startsWith("- ")) {
                nested.add(parseInlineList(rest.substring(2), indent + 2));
            } else {
                nested.add(parseScalar(rest));
            }
        }
        return nested;
    }

    /** Index of the key/value separator, ignoring quoted sections. */
    private static int keyColon(String text) {
        boolean quoted = false;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == quote) {
                    quoted = false;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quoted = true;
                quote = c;
            } else if (c == ':' && (i + 1 == text.length() || text.charAt(i + 1) == ' ')) {
                return i;
            }
        }
        return -1;
    }

    private static Object parseScalar(String value) {
        String s = value.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (s.equals("[]")) {
            return new ArrayList<>();
        }
        if (s.equals("{}")) {
            return new LinkedHashMap<>();
        }
        if (s.length() >= 2 && (s.charAt(0) == '"' || s.charAt(0) == '\'')) {
            return unquote(s);
        }
        if (s.equals("null") || s.equals("~")) {
            return null;
        }
        if (s.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (s.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        if (s.matches("[-+]?\\d+")) {
            try {
                long l = Long.parseLong(s);
                if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
                    return (int) l;
                }
                return l;
            } catch (NumberFormatException ignored) {
                return s;
            }
        }
        if (s.matches("[-+]?(\\d+\\.\\d*|\\.\\d+|\\d+)([eE][-+]?\\d+)?")) {
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException ignored) {
                return s;
            }
        }
        return s;
    }

    private static String unquote(String s) {
        String t = s.trim();
        if (t.length() >= 2 && t.charAt(0) == '"' && t.charAt(t.length() - 1) == '"') {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < t.length() - 1; i++) {
                char c = t.charAt(i);
                if (c == '\\' && i + 1 < t.length() - 1) {
                    char e = t.charAt(++i);
                    switch (e) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case 'r' -> sb.append('\r');
                        case '0' -> sb.append('\0');
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }
        if (t.length() >= 2 && t.charAt(0) == '\'' && t.charAt(t.length() - 1) == '\'') {
            return t.substring(1, t.length() - 1).replace("''", "'");
        }
        return t;
    }

    // --------------------------------------------------------------- writing

    public static String dump(Object value) {
        StringBuilder sb = new StringBuilder();
        sb.append("---\n");
        if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}\n");
            } else {
                writeMap(sb, map, 0);
            }
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]\n");
            } else {
                writeList(sb, list, 0);
            }
        } else {
            sb.append(scalar(value)).append('\n');
        }
        sb.append("...\n");
        return sb.toString();
    }

    private static void writeMap(StringBuilder sb, Map<?, ?> map, int indent) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            sb.append(spaces(indent));
            writeEntry(sb, entry, indent);
        }
    }

    private static void writeEntry(StringBuilder sb, Map.Entry<?, ?> entry, int indent) {
        sb.append(quote(String.valueOf(entry.getKey()))).append(':');
        Object value = entry.getValue();
        if (value instanceof Map<?, ?> nested) {
            if (nested.isEmpty()) {
                sb.append(" {}\n");
            } else {
                sb.append('\n');
                writeMap(sb, nested, indent + 2);
            }
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append(" []\n");
            } else {
                sb.append('\n');
                writeList(sb, list, indent);
            }
        } else {
            sb.append(' ').append(scalar(value)).append('\n');
        }
    }

    private static void writeList(StringBuilder sb, List<?> list, int indent) {
        for (Object element : list) {
            sb.append(spaces(indent)).append("- ");
            writeListItem(sb, element, indent);
        }
    }

    private static void writeListItem(StringBuilder sb, Object element, int indent) {
        if (element instanceof List<?> nested) {
            if (nested.isEmpty()) {
                sb.append("[]\n");
                return;
            }
            sb.append("- ");
            writeListItem(sb, nested.get(0), indent + 2);
            for (int i = 1; i < nested.size(); i++) {
                sb.append(spaces(indent + 2)).append("- ");
                writeListItem(sb, nested.get(i), indent + 2);
            }
        } else if (element instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}\n");
                return;
            }
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    sb.append(spaces(indent + 2));
                }
                first = false;
                writeEntry(sb, entry, indent + 2);
            }
        } else {
            sb.append(scalar(element)).append('\n');
        }
    }

    private static String scalar(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean b) {
            return b ? "true" : "false";
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return (long) d + ".0";
            }
            return Double.toString(d);
        }
        if (value instanceof Number number) {
            return number.toString();
        }
        return quote(String.valueOf(value));
    }

    private static String quote(String value) {
        if (value.isEmpty()) {
            return "\"\"";
        }
        boolean plain = Character.isLetter(value.charAt(0)) || value.charAt(0) == '_';
        for (int i = 0; plain && i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.')) {
                plain = false;
            }
        }
        if (plain) {
            String lower = value.toLowerCase();
            if (lower.equals("y") || lower.equals("n") || lower.equals("yes") || lower.equals("no")
                    || lower.equals("true") || lower.equals("false") || lower.equals("null")
                    || lower.equals("on") || lower.equals("off")) {
                plain = false;
            }
        }
        if (plain) {
            return value;
        }
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\t' -> sb.append("\\t");
                case '\r' -> sb.append("\\r");
                default -> sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    private static String spaces(int count) {
        return " ".repeat(Math.max(0, count));
    }
}
