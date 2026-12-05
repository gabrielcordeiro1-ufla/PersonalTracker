package br.ufla.gat108.personaltracker.fleet;

/**
 * Só endereços da rede local: o tráfego da frota nunca sai dela. Aceita IPv4 literal em 127/8, 10/8,
 * 172.16/12, 192.168/16 e 169.254/16 (inclui o emulador, 10.0.2.x), "localhost" e "::1". Nomes de
 * host (que exigiriam DNS) e qualquer outro endereço são recusados.
 */
public final class PrivateAddress {

    private PrivateAddress() {
    }

    public static boolean isAllowed(String host) {
        if (host == null) {
            return false;
        }
        if (host.equals("localhost") || host.equals("::1")) {
            return true;
        }
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        int[] b = new int[4];
        for (int i = 0; i < 4; i++) {
            if (parts[i].isEmpty() || parts[i].length() > 3) {
                return false;
            }
            for (char c : parts[i].toCharArray()) {
                if (c < '0' || c > '9') {
                    return false;
                }
            }
            b[i] = Integer.parseInt(parts[i]);
            if (b[i] > 255) {
                return false;
            }
        }
        return b[0] == 127 || b[0] == 10 || (b[0] == 172 && b[1] >= 16 && b[1] <= 31)
                || (b[0] == 192 && b[1] == 168) || (b[0] == 169 && b[1] == 254);
    }
}
