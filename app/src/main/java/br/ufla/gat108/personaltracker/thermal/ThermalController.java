package br.ufla.gat108.personaltracker.thermal;

/**
 * Malha térmica: a temperatura do aparelho (grandeza física) reconfigura o período de amostragem
 * (parâmetro da camada 1). Quatro níveis com histerese, para não oscilar na fronteira:
 *
 *   NORMAL   (< 38 °C)   período mínimo 1000 ms
 *   QUENTE   (>= 38 °C)  período mínimo 2000 ms
 *   MUITO    (>= 42 °C)  período mínimo 5000 ms
 *   CRITICO  (>= 45 °C)  aquisição PAUSADA (proteção do aparelho); retoma ao esfriar
 *
 * Sobe de nível ao atingir o limite; só desce quando a temperatura fica HISTERESE graus abaixo dele.
 */
public final class ThermalController {

    public enum Level {
        NORMAL(1000), QUENTE(2000), MUITO_QUENTE(5000), CRITICO(0);

        /** Período mínimo, em ms. 0 = pausado. */
        public final int periodMs;

        Level(int periodMs) {
            this.periodMs = periodMs;
        }

        public boolean isPaused() {
            return periodMs == 0;
        }
    }

    public static final double WARM_C = 38.0;
    public static final double HOT_C = 42.0;
    public static final double CRITICAL_C = 45.0;
    public static final double HYSTERESIS_C = 2.0;

    private Level level = Level.NORMAL;

    /** Atualiza com a temperatura lida e devolve o nível. NaN e infinito são rejeitados. */
    public synchronized Level update(double temperatureC) {
        if (Double.isNaN(temperatureC) || Double.isInfinite(temperatureC)) {
            throw new IllegalArgumentException("Temperatura inválida: " + temperatureC);
        }
        Level target = level;
        // sobe
        if (temperatureC >= CRITICAL_C) {
            target = Level.CRITICO;
        } else if (temperatureC >= HOT_C && level.ordinal() < Level.MUITO_QUENTE.ordinal()) {
            target = Level.MUITO_QUENTE;
        } else if (temperatureC >= WARM_C && level.ordinal() < Level.QUENTE.ordinal()) {
            target = Level.QUENTE;
        }
        // desce, com histerese
        if (target == level) {
            if (level == Level.CRITICO && temperatureC < CRITICAL_C - HYSTERESIS_C) {
                target = temperatureC >= HOT_C - HYSTERESIS_C ? Level.MUITO_QUENTE
                        : temperatureC >= WARM_C - HYSTERESIS_C ? Level.QUENTE : Level.NORMAL;
            } else if (level == Level.MUITO_QUENTE && temperatureC < HOT_C - HYSTERESIS_C) {
                target = temperatureC >= WARM_C - HYSTERESIS_C ? Level.QUENTE : Level.NORMAL;
            } else if (level == Level.QUENTE && temperatureC < WARM_C - HYSTERESIS_C) {
                target = Level.NORMAL;
            }
        }
        level = target;
        return level;
    }

    public synchronized Level level() {
        return level;
    }

    /**
     * Período efetivo: o maior entre o que o agente pediu e o mínimo do nível térmico. Devolve 0 se
     * o aparelho está em nível crítico (aquisição pausada).
     */
    public static int effectivePeriodMs(int requestedMs, Level level) {
        if (level.isPaused()) {
            return 0;
        }
        return Math.max(requestedMs, level.periodMs);
    }
}
