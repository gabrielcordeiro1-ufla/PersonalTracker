package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Event;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class EventFusionTest {

    private static ObservedEvent ev(String node, Event.Type type, long t, int lat, int lon) {
        return new ObservedEvent(node, type, t, lat, lon);
    }

    @Test
    public void mesmoEventoVistoPorTresNosViraUmAlertaConfirmado() {
        List<FusedAlert> alerts = EventFusion.fuse(Arrays.asList(
                ev("A", Event.Type.GROSS_ERROR, 100_120, -21226, -44978),
                ev("H", Event.Type.GROSS_ERROR, 100_040, -21226, -44978),
                ev("B", Event.Type.GROSS_ERROR, 99_940, -21226, -44979)), 5000, 2);

        assertEquals(1, alerts.size());
        FusedAlert a = alerts.get(0);
        assertEquals(Arrays.asList("A", "B", "H"), a.nodes);
        assertEquals(3, a.observations);
        assertTrue(a.confirmed());
        assertEquals(100_040L, a.timeMs);              // mediana
    }

    @Test
    public void eventosForaDaJanelaOuDeOutroTipoOuLongeNaoSeFundem() {
        List<FusedAlert> alerts = EventFusion.fuse(Arrays.asList(
                ev("A", Event.Type.GROSS_ERROR, 0, 0, 0),
                ev("B", Event.Type.GROSS_ERROR, 6000, 0, 0),         // fora da janela de 5 s
                ev("C", Event.Type.STOP, 100, 0, 0),                 // outro tipo
                ev("D", Event.Type.GROSS_ERROR, 100, 50, 0)), 5000, 2);   // 50 células (~5,5 km) de distância

        assertEquals(4, alerts.size());
        for (FusedAlert a : alerts) {
            assertFalse(a.confirmed());
        }
    }

    @Test
    public void omesmoNoRepetidoNaoConfirmaSozinho() {
        List<FusedAlert> alerts = EventFusion.fuse(Arrays.asList(
                ev("A", Event.Type.GROSS_ERROR, 0, 0, 0),
                ev("A", Event.Type.GROSS_ERROR, 1000, 0, 0)), 5000, 2);

        assertEquals(1, alerts.size());
        assertEquals(2, alerts.get(0).observations);
        assertEquals(1, alerts.get(0).nodes.size());
        assertFalse(alerts.get(0).confirmed());
    }

    @Test
    public void aOrdemDeEntradaNaoImporta() {
        List<ObservedEvent> list = new ArrayList<>(Arrays.asList(
                ev("C", Event.Type.STOP, 3000, 1, 1), ev("A", Event.Type.STOP, 0, 1, 1), ev("B", Event.Type.STOP, 1000, 1, 1)));
        List<FusedAlert> one = EventFusion.fuse(list, 5000, 2);
        java.util.Collections.reverse(list);
        List<FusedAlert> two = EventFusion.fuse(list, 5000, 2);

        assertEquals(one.size(), two.size());
        assertEquals(one.get(0).nodes, two.get(0).nodes);
        assertEquals(one.get(0).timeMs, two.get(0).timeMs);
    }

    @Test
    public void listaVaziaDaListaVaziaEParametroInvalidoLancaExcecao() {
        assertEquals(0, EventFusion.fuse(new ArrayList<ObservedEvent>(), 5000, 2).size());
        assertThrows(IllegalArgumentException.class, () -> EventFusion.fuse(new ArrayList<ObservedEvent>(), -1, 2));
        assertThrows(IllegalArgumentException.class, () -> EventFusion.fuse(new ArrayList<ObservedEvent>(), 1, -1));
    }
}
