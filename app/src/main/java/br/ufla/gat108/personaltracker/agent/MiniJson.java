package br.ufla.gat108.personaltracker.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Leitor e escritor de JSON mínimo (objetos, listas, textos, números, booleanos e null), em Java
 * puro. Existe para a validação da saída do motor rodar igual na JVM (testes) e no Android, sem
 * depender do org.json. Números são lidos como Double. Lança IllegalArgumentException se o texto
 * não for JSON bem formado.
 */
final class MiniJson {

    private static final int MAX_DEPTH = 20;

    private MiniJson() {
    }

    static Object parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("JSON nulo.");
        }
        Parser p = new Parser(text);
        p.skipSpaces();
        Object value = p.value(0);
        p.skipSpaces();
        if (p.pos != text.length()) {
            throw new IllegalArgumentException("Texto depois do fim do JSON.");
        }
        return value;
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /** Número sem ".0" quando é inteiro. */
    static String number(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) v);
        }
        return String.format(Locale.US, "%s", Double.toString(v));
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        void skipSpaces() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        Object value(int depth) {
            if (depth > MAX_DEPTH) {
                throw new IllegalArgumentException("JSON aninhado demais.");
            }
            if (pos >= s.length()) {
                throw new IllegalArgumentException("JSON terminou antes do esperado.");
            }
            char c = s.charAt(pos);
            if (c == '{') {
                return object(depth);
            }
            if (c == '[') {
                return array(depth);
            }
            if (c == '"') {
                return string();
            }
            if (s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            if (s.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            return number();
        }

        Map<String, Object> object(int depth) {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;   // {
            skipSpaces();
            if (peek() == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipSpaces();
                if (peek() != '"') {
                    throw new IllegalArgumentException("Esperava o nome de um campo na posição " + pos + ".");
                }
                String key = string();
                skipSpaces();
                expect(':');
                skipSpaces();
                map.put(key, value(depth + 1));
                skipSpaces();
                char c = next();
                if (c == '}') {
                    return map;
                }
                if (c != ',') {
                    throw new IllegalArgumentException("Esperava ',' ou '}' na posição " + (pos - 1) + ".");
                }
            }
        }

        List<Object> array(int depth) {
            List<Object> list = new ArrayList<>();
            pos++;   // [
            skipSpaces();
            if (peek() == ']') {
                pos++;
                return list;
            }
            while (true) {
                skipSpaces();
                list.add(value(depth + 1));
                skipSpaces();
                char c = next();
                if (c == ']') {
                    return list;
                }
                if (c != ',') {
                    throw new IllegalArgumentException("Esperava ',' ou ']' na posição " + (pos - 1) + ".");
                }
            }
        }

        String string() {
            pos++;   // "
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= s.length()) {
                    throw new IllegalArgumentException("Texto sem aspas de fechamento.");
                }
                char c = s.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= s.length()) {
                        throw new IllegalArgumentException("Escape incompleto.");
                    }
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) {
                                throw new IllegalArgumentException("Escape \\u incompleto.");
                            }
                            try {
                                sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            } catch (NumberFormatException ex) {
                                throw new IllegalArgumentException("Escape \\u inválido.");
                            }
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Escape inválido: \\" + e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        Double number() {
            int start = pos;
            while (pos < s.length() && "+-0123456789.eE".indexOf(s.charAt(pos)) >= 0) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("Valor inesperado na posição " + pos + ".");
            }
            try {
                double d = Double.parseDouble(s.substring(start, pos));
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    throw new IllegalArgumentException("Número não finito.");
                }
                return d;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Número inválido: " + s.substring(start, pos));
            }
        }

        char peek() {
            if (pos >= s.length()) {
                throw new IllegalArgumentException("JSON terminou antes do esperado.");
            }
            return s.charAt(pos);
        }

        char next() {
            char c = peek();
            pos++;
            return c;
        }

        void expect(char c) {
            if (next() != c) {
                throw new IllegalArgumentException("Esperava '" + c + "' na posição " + (pos - 1) + ".");
            }
        }
    }
}
