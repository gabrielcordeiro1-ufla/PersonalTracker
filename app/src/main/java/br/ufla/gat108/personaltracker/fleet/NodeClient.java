package br.ufla.gat108.personaltracker.fleet;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.LongSupplier;

/** Cliente: uma troca POST /exchange com o hub. Só fala com endereços da rede local. */
public final class NodeClient {

    private static final int TIMEOUT_MS = 3000;

    private NodeClient() {
    }

    /** Resultado de uma troca, com os quatro instantes da estimativa de deriva. */
    public static final class Exchange {
        public final String remoteFrames;
        public final long t0;   // cliente: saída da requisição
        public final long t1;   // hub: chegada
        public final long t2;   // hub: saída da resposta
        public final long t3;   // cliente: chegada da resposta

        Exchange(String remoteFrames, long t0, long t1, long t2, long t3) {
            this.remoteFrames = remoteFrames;
            this.t0 = t0;
            this.t1 = t1;
            this.t2 = t2;
            this.t3 = t3;
        }

        /** Quanto o relógio do hub está adiantado em relação ao do cliente. */
        public long offsetMs() {
            return FleetNode.estimateClockOffsetMs(t0, t1, t2, t3);
        }

        public long roundTripMs() {
            return FleetNode.roundTripMs(t0, t1, t2, t3);
        }
    }

    public static Exchange exchange(String host, int port, String plainFrames, SecureCodec codec, LongSupplier clock)
            throws Exception {
        if (!PrivateAddress.isAllowed(host)) {
            throw new SecurityException("Endereço fora da rede local recusado: " + host);
        }
        String body = codec.encode(plainFrames);
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            OutputStream out = socket.getOutputStream();
            byte[] request = HttpLite.message("POST /exchange HTTP/1.1\r\nHost: " + host, body);
            long t0 = clock.getAsLong();
            out.write(request);
            out.flush();

            InputStream in = socket.getInputStream();
            HttpLite.Head head = HttpLite.readHead(in);
            byte[] respBody = HttpLite.readBody(in, head.contentLength());
            long t3 = clock.getAsLong();
            if (!head.startLine.contains(" 200 ")) {
                throw new IOException("O hub recusou a troca: " + head.startLine);
            }
            String plain = codec.decode(new String(respBody, StandardCharsets.UTF_8));
            int nl = plain.indexOf('\n');
            if (nl < 0) {
                throw new IOException("Resposta sem os instantes do hub");
            }
            String[] times = plain.substring(0, nl).split(",");
            if (times.length != 2) {
                throw new IOException("Instantes do hub malformados");
            }
            return new Exchange(plain.substring(nl + 1), t0, Long.parseLong(times[0]), Long.parseLong(times[1]), t3);
        }
    }
}
