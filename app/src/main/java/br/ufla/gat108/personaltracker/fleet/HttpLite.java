package br.ufla.gat108.personaltracker.fleet;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** HTTP/1.1 mínimo sobre socket: o bastante para uma troca POST com corpo em texto. */
final class HttpLite {

    static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_HEADER_BYTES = 8 * 1024;

    private HttpLite() {
    }

    /** Cabeçalho lido: primeira linha e campos (nomes em minúsculas). */
    static final class Head {
        final String startLine;
        final Map<String, String> fields;

        Head(String startLine, Map<String, String> fields) {
            this.startLine = startLine;
            this.fields = fields;
        }

        int contentLength() throws IOException {
            String v = fields.get("content-length");
            if (v == null) {
                return 0;
            }
            try {
                int n = Integer.parseInt(v.trim());
                if (n < 0 || n > MAX_BODY_BYTES) {
                    throw new IOException("Corpo grande demais: " + n);
                }
                return n;
            } catch (NumberFormatException e) {
                throw new IOException("Content-Length inválido");
            }
        }
    }

    /** Lê até a linha em branco que fecha o cabeçalho. */
    static Head readHead(InputStream in) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        int state = 0;                       // quantos dos 4 bytes \r\n\r\n já vimos
        while (state < 4) {
            int b = in.read();
            if (b < 0) {
                throw new IOException("Conexão fechada antes do fim do cabeçalho");
            }
            raw.write(b);
            if (raw.size() > MAX_HEADER_BYTES) {
                throw new IOException("Cabeçalho grande demais");
            }
            if ((state == 0 || state == 2) && b == '\r') {
                state++;
            } else if ((state == 1 || state == 3) && b == '\n') {
                state++;
            } else {
                state = b == '\r' ? 1 : 0;
            }
        }
        String[] lines = new String(raw.toByteArray(), StandardCharsets.ISO_8859_1).split("\r\n");
        Map<String, String> fields = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                fields.put(lines[i].substring(0, colon).trim().toLowerCase(Locale.ROOT), lines[i].substring(colon + 1).trim());
            }
        }
        return new Head(lines[0], fields);
    }

    static byte[] readBody(InputStream in, int length) throws IOException {
        byte[] body = new byte[length];
        int off = 0;
        while (off < length) {
            int n = in.read(body, off, length - off);
            if (n < 0) {
                throw new IOException("Conexão fechada no meio do corpo");
            }
            off += n;
        }
        return body;
    }

    static byte[] message(String startLine, String body) {
        byte[] payload = body.getBytes(StandardCharsets.UTF_8);
        String head = startLine + "\r\nContent-Type: text/plain\r\nContent-Length: " + payload.length
                + "\r\nConnection: close\r\n\r\n";
        byte[] h = head.getBytes(StandardCharsets.ISO_8859_1);
        byte[] all = new byte[h.length + payload.length];
        System.arraycopy(h, 0, all, 0, h.length);
        System.arraycopy(payload, 0, all, h.length, payload.length);
        return all;
    }
}
