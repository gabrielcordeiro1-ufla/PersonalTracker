package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.GeoMath;

/**
 * Detecta paradas em fluxo, com memória constante (só o candidato em andamento). Um candidato
 * começa no primeiro fix aceito e continua enquanto os fixes ficam a até stayRadiusM da âncora.
 * Ao sair, vira Stay se durou pelo menos minDwellMs.
 *
 * Um único fix distante (salto de GPS) não encerra a parada: só dois fixes distantes seguidos
 * indicam saída. Um intervalo sem fixes maior que maxGapMs encerra o candidato.
 */
public final class StayDetector {
    private final LearningConfig cfg;

    private boolean has;
    private double anchorLat;
    private double anchorLon;
    private long startMs;
    private long lastMs;
    private double sumLat;
    private double sumLon;
    private int n;
    private int farInRow;

    public StayDetector(LearningConfig cfg) {
        this.cfg = cfg;
    }

    /** Alimenta um fix. Devolve a parada que acabou de terminar, ou null. */
    public Stay onFix(Fix f) {
        if (f.getAccuracy() > cfg.maxAccuracyM) {
            return null;
        }
        long ts = f.getTimestamp();
        Stay out = null;
        if (has) {
            boolean gap = ts - lastMs > cfg.maxGapMs;
            boolean far = GeoMath.distanceMeters(anchorLat, anchorLon, f.getLatitude(), f.getLongitude()) > cfg.stayRadiusM;
            if (gap) {
                out = close();
            } else if (far) {
                farInRow++;
                if (farInRow < 2) {
                    return null;   // possível salto isolado: espera o próximo fix
                }
                out = close();
            } else {
                farInRow = 0;
            }
        }
        if (!has) {
            has = true;
            anchorLat = f.getLatitude();
            anchorLon = f.getLongitude();
            startMs = ts;
            sumLat = 0;
            sumLon = 0;
            n = 0;
            farInRow = 0;
        }
        lastMs = ts;
        sumLat += f.getLatitude();
        sumLon += f.getLongitude();
        n++;
        return out;
    }

    /** Fim de um trecho de dados: devolve a parada em andamento, se já valia como parada. */
    public Stay flush() {
        return close();
    }

    private Stay close() {
        Stay s = null;
        if (has && n > 0 && lastMs - startMs >= cfg.minDwellMs) {
            s = new Stay(startMs, lastMs, sumLat / n, sumLon / n);
        }
        has = false;
        farInRow = 0;
        return s;
    }
}
