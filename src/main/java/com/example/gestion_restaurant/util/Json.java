package com.example.gestion_restaurant.util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small strict JSON reader/writer for the public API; avoids runtime-specific JSON modules. */
public final class Json {
    private Json() { }

    public static Object parse(String source) {
        Parser parser = new Parser(source);
        Object value = parser.value();
        parser.space();
        if (!parser.end()) throw new IllegalArgumentException("JSON contains trailing data");
        return value;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(Object value) {
        if (!(value instanceof Map)) throw new IllegalArgumentException("A JSON object is required");
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> array(Object value) {
        if (!(value instanceof List)) throw new IllegalArgumentException("A JSON array is required");
        return (List<Object>) value;
    }

    public static String stringify(Object value) {
        StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
    }

    private static void write(Object value, StringBuilder out) {
        if (value == null) out.append("null");
        else if (value instanceof String || value instanceof Character) quote(value.toString(), out);
        else if (value instanceof Boolean || value instanceof Integer || value instanceof Long || value instanceof BigDecimal) out.append(value);
        else if (value instanceof Number) out.append(new BigDecimal(value.toString()).toPlainString());
        else if (value instanceof Map<?, ?> map) {
            out.append('{'); boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) out.append(','); first = false;
                quote(String.valueOf(entry.getKey()), out); out.append(':'); write(entry.getValue(), out);
            }
            out.append('}');
        } else if (value instanceof Iterable<?> values) {
            out.append('['); boolean first = true;
            for (Object item : values) { if (!first) out.append(','); first = false; write(item, out); }
            out.append(']');
        } else throw new IllegalArgumentException("Unsupported JSON value: " + value.getClass().getName());
    }

    private static void quote(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> { if (ch < 0x20) out.append(String.format("\\u%04x", (int) ch)); else out.append(ch); }
            }
        }
        out.append('"');
    }

    private static final class Parser {
        private final String source;
        private int cursor;
        private Parser(String source) { this.source = source == null ? "" : source; }
        private boolean end() { return cursor >= source.length(); }
        private void space() { while (!end() && Character.isWhitespace(source.charAt(cursor))) cursor++; }

        private Object value() {
            space(); if (end()) throw invalid();
            char ch = source.charAt(cursor);
            if (ch == '"') return string();
            if (ch == '{') return objectValue();
            if (ch == '[') return arrayValue();
            if (ch == 't' && literal("true")) return Boolean.TRUE;
            if (ch == 'f' && literal("false")) return Boolean.FALSE;
            if (ch == 'n' && literal("null")) return null;
            return number();
        }

        private Map<String, Object> objectValue() {
            cursor++; space(); Map<String, Object> result = new LinkedHashMap<>();
            if (consume('}')) return result;
            do {
                space(); if (end() || source.charAt(cursor) != '"') throw invalid();
                String key = string(); space(); if (!consume(':')) throw invalid();
                if (result.containsKey(key)) throw new IllegalArgumentException("JSON object contains duplicate keys");
                result.put(key, value()); space();
                if (consume('}')) return result;
            } while (consume(','));
            throw invalid();
        }

        private List<Object> arrayValue() {
            cursor++; space(); List<Object> result = new ArrayList<>();
            if (consume(']')) return result;
            do { result.add(value()); space(); if (consume(']')) return result; } while (consume(','));
            throw invalid();
        }

        private String string() {
            cursor++; StringBuilder out = new StringBuilder();
            while (!end()) {
                char ch = source.charAt(cursor++);
                if (ch == '"') return out.toString();
                if (ch < 0x20) throw invalid();
                if (ch != '\\') { out.append(ch); continue; }
                if (end()) throw invalid();
                char escaped = source.charAt(cursor++);
                switch (escaped) {
                    case '"', '\\', '/' -> out.append(escaped);
                    case 'b' -> out.append('\b'); case 'f' -> out.append('\f'); case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r'); case 't' -> out.append('\t');
                    case 'u' -> {
                        if (cursor + 4 > source.length()) throw invalid();
                        try { out.append((char) Integer.parseInt(source.substring(cursor, cursor + 4), 16)); }
                        catch (NumberFormatException ex) { throw invalid(); }
                        cursor += 4;
                    }
                    default -> throw invalid();
                }
            }
            throw invalid();
        }

        private Object number() {
            int start = cursor;
            if (!end() && source.charAt(cursor) == '-') cursor++;
            while (!end() && Character.isDigit(source.charAt(cursor))) cursor++;
            if (!end() && source.charAt(cursor) == '.') { cursor++; while (!end() && Character.isDigit(source.charAt(cursor))) cursor++; }
            if (!end() && (source.charAt(cursor) == 'e' || source.charAt(cursor) == 'E')) {
                cursor++; if (!end() && (source.charAt(cursor) == '+' || source.charAt(cursor) == '-')) cursor++;
                while (!end() && Character.isDigit(source.charAt(cursor))) cursor++;
            }
            if (cursor == start) throw invalid();
            try { return new BigDecimal(source.substring(start, cursor)); }
            catch (NumberFormatException ex) { throw invalid(); }
        }

        private boolean literal(String expected) {
            if (!source.startsWith(expected, cursor)) return false;
            cursor += expected.length(); return true;
        }
        private boolean consume(char expected) {
            if (end() || source.charAt(cursor) != expected) return false;
            cursor++; return true;
        }
        private IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid JSON at position " + cursor); }
    }
}
