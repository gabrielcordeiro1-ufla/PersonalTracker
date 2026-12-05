package br.ufla.gat108.personaltracker.fleet;

/** Quadro de telemetria malformado ou com valor fora da faixa. */
public class InvalidFrameException extends IllegalArgumentException {
    public InvalidFrameException(String message) {
        super(message);
    }
}
