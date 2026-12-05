package br.ufla.gat108.personaltracker.evidence;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;
import br.ufla.gat108.personaltracker.learning.LearningConfig;
import br.ufla.gat108.personaltracker.learning.LearningRunner;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Evidência da capacidade 7 com os dados REAIS do GPSLogger. Os CSVs ficam fora do repositório
 * (contêm a localização do usuário): pasta dados_gpslogger/ ao lado de app/, ou a indicada pela
 * variável de ambiente CAP7_DATA. Sem a pasta, o teste é pulado. Gera cap7_evidencias.md (ou o
 * caminho de CAP7_OUT) só com identificadores de lugar, sem coordenadas.
 *
 * CAP7_FREEZE = data de congelamento da separação (texto livre, vai para a evidência).
 * CAP7_HELDOUT = quantos dias mais recentes ficam retidos (padrão: 30% dos dias, mínimo 1).
 */
public class Cap7EvidenceTest {

    @Test
    public void generatesEvidenceFromRealData() throws Exception {
        String dir = System.getenv("CAP7_DATA") != null ? System.getenv("CAP7_DATA") : "../dados_gpslogger";
        File folder = new File(dir);
        File[] csvs = folder.listFiles((d, name) -> name.toLowerCase().endsWith(".csv"));
        if (csvs == null || csvs.length == 0) {
            System.out.println("Cap7EvidenceTest pulado: sem CSVs em " + folder.getAbsolutePath());
            return;
        }
        Arrays.sort(csvs);

        LearningConfig cfg = new LearningConfig();
        List<List<Fix>> files = new ArrayList<>();
        int unreadable = 0;
        for (File f : csvs) {
            try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                files.add(GpsLoggerCsvReader.read(r, 0.114f).getFixes());
            } catch (IllegalArgumentException | java.io.IOException e) {
                unreadable++;   // formato diferente (por exemplo o log do próprio app)
            }
        }
        int held = -1;
        String env = System.getenv("CAP7_HELDOUT");
        if (env != null && !env.trim().isEmpty()) {
            held = Integer.parseInt(env.trim());
        }
        String md = LearningRunner.report(files, unreadable, cfg, held, System.getenv("CAP7_FREEZE"));
        assertTrue(md.contains("Evidência da capacidade 7"));

        String out = System.getenv("CAP7_OUT") != null ? System.getenv("CAP7_OUT") : "build/cap7_evidencias.md";
        File outFile = new File(out);
        if (outFile.getParentFile() != null) {
            outFile.getParentFile().mkdirs();
        }
        try (FileWriter w = new FileWriter(outFile)) {
            w.write(md);
        }
        System.out.println("Evidência da capacidade 7 gravada em " + outFile.getAbsolutePath());
    }
}
