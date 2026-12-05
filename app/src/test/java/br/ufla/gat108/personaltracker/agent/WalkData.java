package br.ufla.gat108.personaltracker.agent;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Trajetos reais anonimizados dos testes, para os testes do agente. */
final class WalkData {
    private WalkData() {
    }

    static List<Fix> walk(String name) throws IOException {
        InputStream in = WalkData.class.getResourceAsStream("/data/" + name);
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return GpsLoggerCsvReader.read(r, 0.114f).getFixes();
        }
    }

    /** Janela de 30 fixes do trajeto, a partir do índice 30 (depois da acomodação do GPS). */
    static List<Fix> window(String name) throws IOException {
        return walk(name).subList(30, 60);
    }
}
