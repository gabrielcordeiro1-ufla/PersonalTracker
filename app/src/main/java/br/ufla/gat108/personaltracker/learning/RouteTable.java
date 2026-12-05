package br.ufla.gat108.personaltracker.learning;

/**
 * Tabela de transições da rota com tamanho FIXO: CAPACITY contextos (célula atual + célula anterior
 * distinta), cada um com SLOTS destinos candidatos e seus contadores. Endereçamento aberto com
 * sondagem curta; sem espaço, substitui o contexto de menor total entre os sondados. Nada cresce
 * com os dados.
 */
public final class RouteTable {
    public static final int CAPACITY = 1024;
    public static final int SLOTS = 3;
    public static final int NONE = Integer.MIN_VALUE;
    private static final int PROBES = 8;

    private final boolean[] used = new boolean[CAPACITY];
    private final int[] cx = new int[CAPACITY];
    private final int[] cy = new int[CAPACITY];
    private final int[] px = new int[CAPACITY];
    private final int[] py = new int[CAPACITY];
    private final int[] dx = new int[CAPACITY * SLOTS];
    private final int[] dy = new int[CAPACITY * SLOTS];
    private final int[] count = new int[CAPACITY * SLOTS];

    /** Melhor destino de um contexto. */
    public static final class Best {
        public final int x;
        public final int y;
        public final int count;
        public final int total;

        Best(int x, int y, int count, int total) {
            this.x = x;
            this.y = y;
            this.count = count;
            this.total = total;
        }
    }

    private static int hash(int a, int b, int c, int d) {
        int h = a * 0x9E3779B1 + b;
        h = h * 0x85EBCA6B + c;
        h = h * 0xC2B2AE35 + d;
        h ^= (h >>> 15);
        return h & (CAPACITY - 1);
    }

    private int find(int a, int b, int c, int d) {
        int h = hash(a, b, c, d);
        for (int i = 0; i < PROBES; i++) {
            int s = (h + i) & (CAPACITY - 1);
            if (used[s] && cx[s] == a && cy[s] == b && px[s] == c && py[s] == d) {
                return s;
            }
        }
        return -1;
    }

    private int total(int slot) {
        int t = 0;
        for (int k = 0; k < SLOTS; k++) {
            t += count[slot * SLOTS + k];
        }
        return t;
    }

    private int allocate(int a, int b, int c, int d) {
        int h = hash(a, b, c, d);
        int victim = -1;
        int victimTotal = Integer.MAX_VALUE;
        for (int i = 0; i < PROBES; i++) {
            int s = (h + i) & (CAPACITY - 1);
            if (!used[s]) {
                victim = s;
                break;
            }
            int t = total(s);
            if (t < victimTotal) {
                victimTotal = t;
                victim = s;
            }
        }
        used[victim] = true;
        cx[victim] = a;
        cy[victim] = b;
        px[victim] = c;
        py[victim] = d;
        for (int k = 0; k < SLOTS; k++) {
            count[victim * SLOTS + k] = 0;
        }
        return victim;
    }

    /** Registra que, no contexto dado, o aparelho acabou na célula (x, y). */
    public void observe(int ccx, int ccy, int cpx, int cpy, int x, int y) {
        int s = find(ccx, ccy, cpx, cpy);
        if (s < 0) {
            s = allocate(ccx, ccy, cpx, cpy);
        }
        int base = s * SLOTS;
        int free = -1;
        int weakest = 0;
        for (int k = 0; k < SLOTS; k++) {
            if (count[base + k] > 0 && dx[base + k] == x && dy[base + k] == y) {
                count[base + k]++;
                return;
            }
            if (count[base + k] == 0 && free < 0) {
                free = k;
            }
            if (count[base + k] < count[base + weakest]) {
                weakest = k;
            }
        }
        int k = free >= 0 ? free : weakest;
        dx[base + k] = x;
        dy[base + k] = y;
        count[base + k] = 1;
    }

    /** Destino mais frequente do contexto, ou null se o contexto é desconhecido. */
    public Best best(int ccx, int ccy, int cpx, int cpy) {
        int s = find(ccx, ccy, cpx, cpy);
        if (s < 0) {
            return null;
        }
        int base = s * SLOTS;
        int bk = 0;
        for (int k = 1; k < SLOTS; k++) {
            if (count[base + k] > count[base + bk]) {
                bk = k;
            }
        }
        int total = total(s);
        if (total == 0) {
            return null;
        }
        return new Best(dx[base + bk], dy[base + bk], count[base + bk], total);
    }

    public int usedContexts() {
        int n = 0;
        for (boolean u : used) {
            if (u) {
                n++;
            }
        }
        return n;
    }
}
