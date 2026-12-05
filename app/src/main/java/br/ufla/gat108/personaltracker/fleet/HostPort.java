package br.ufla.gat108.personaltracker.fleet;

/** Endereço "host:porta" digitado na tela da frota, já validado. */
public final class HostPort {
    public final String host;
    public final int port;

    private HostPort(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public static HostPort parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Endereço vazio.");
        }
        String s = text.trim();
        int colon = s.lastIndexOf(':');
        if (colon <= 0 || colon == s.length() - 1) {
            throw new IllegalArgumentException("Use o formato host:porta (ex.: 10.0.2.2:9000).");
        }
        String host = s.substring(0, colon);
        int port;
        try {
            port = Integer.parseInt(s.substring(colon + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Porta inválida: " + s.substring(colon + 1));
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Porta fora de 1 a 65535: " + port);
        }
        return new HostPort(host, port);
    }

    /** true se o host está na rede local (a regra que o cliente aplica). */
    public boolean isLocal() {
        return PrivateAddress.isAllowed(host);
    }
}
