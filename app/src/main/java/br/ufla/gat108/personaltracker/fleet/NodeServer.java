package br.ufla.gat108.personaltracker.fleet;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.LongSupplier;

/**
 * Servidor do hub: recebe POST /exchange com o corpo cifrado, responde com o corpo cifrado.
 * Resposta (antes de cifrar): "t1,t2\n" + quadros do hub, onde t1 é o instante em que a requisição
 * chegou e t2 o instante em que a resposta saiu, no relógio do hub (base da estimativa de deriva).
 */
public final class NodeServer implements AutoCloseable {

    /** Trata a troca: recebe os quadros do cliente em texto e devolve os quadros do hub em texto. */
    public interface Handler {
        String onExchange(String plainRequest) throws Exception;
    }

    private static final int SOCKET_TIMEOUT_MS = 3000;

    private final SecureCodec codec;
    private final LongSupplier clock;
    private final Handler handler;
    private volatile boolean running;
    private ServerSocket server;
    private Thread thread;

    public NodeServer(SecureCodec codec, LongSupplier clock, Handler handler) {
        this.codec = codec;
        this.clock = clock;
        this.handler = handler;
    }

    /** Começa a escutar em todas as interfaces. port = 0 escolhe uma porta livre. Devolve a porta. */
    public synchronized int start(int port) throws IOException {
        if (running) {
            throw new IllegalStateException("O servidor já está rodando.");
        }
        server = new ServerSocket(port);
        running = true;
        thread = new Thread(this::acceptLoop, "no-servidor");
        thread.setDaemon(true);
        thread.start();
        return server.getLocalPort();
    }

    private void acceptLoop() {
        while (running) {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(SOCKET_TIMEOUT_MS);
                handle(socket);
            } catch (IOException e) {
                // conexão ruim ou servidor fechando: segue para a próxima
            } catch (RuntimeException e) {
                // nunca derruba o servidor
            }
        }
    }

    private void handle(Socket socket) throws IOException {
        InputStream in = socket.getInputStream();
        OutputStream out = socket.getOutputStream();
        HttpLite.Head head;
        byte[] body;
        try {
            head = HttpLite.readHead(in);
            body = HttpLite.readBody(in, head.contentLength());
        } catch (IOException e) {
            out.write(HttpLite.message("HTTP/1.1 400 Bad Request", ""));
            return;
        }
        if (!head.startLine.startsWith("POST /exchange ")) {
            out.write(HttpLite.message("HTTP/1.1 404 Not Found", ""));
            return;
        }
        long t1 = clock.getAsLong();
        try {
            String plainRequest = codec.decode(new String(body, StandardCharsets.UTF_8));
            String plainFrames = handler.onExchange(plainRequest);
            long t2 = clock.getAsLong();
            out.write(HttpLite.message("HTTP/1.1 200 OK", codec.encode(t1 + "," + t2 + "\n" + plainFrames)));
        } catch (Exception e) {
            // corpo adulterado, chave errada ou quadro inválido: recusa sem detalhes
            out.write(HttpLite.message("HTTP/1.1 400 Bad Request", ""));
        }
    }

    @Override
    public synchronized void close() {
        running = false;
        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
            // fechando
        }
    }
}
