package br.ufla.gat108.personaltracker.learning;

/** Uma parada detectada: onde (centroide), quando e por quanto tempo. Imutável. */
public final class Stay {
    public final long startMs;
    public final long endMs;
    public final double latitude;
    public final double longitude;

    public Stay(long startMs, long endMs, double latitude, double longitude) {
        if (endMs < startMs) {
            throw new IllegalArgumentException("Fim antes do início da parada.");
        }
        this.startMs = startMs;
        this.endMs = endMs;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public long durationMs() {
        return endMs - startMs;
    }
}
