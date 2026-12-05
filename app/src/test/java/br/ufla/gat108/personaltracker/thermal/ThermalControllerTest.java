package br.ufla.gat108.personaltracker.thermal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.thermal.ThermalController.Level;

import org.junit.Test;

public class ThermalControllerTest {

    @Test
    public void comecaNormalESobeNosLimites() {
        ThermalController c = new ThermalController();
        assertEquals(Level.NORMAL, c.level());
        assertEquals(Level.NORMAL, c.update(37.9));
        assertEquals(Level.QUENTE, c.update(38.0));
        assertEquals(Level.QUENTE, c.update(41.9));
        assertEquals(Level.MUITO_QUENTE, c.update(42.0));
        assertEquals(Level.CRITICO, c.update(45.0));
        assertTrue(c.level().isPaused());
    }

    @Test
    public void desceSoDepoisDaHisterese() {
        ThermalController c = new ThermalController();
        c.update(46.0);                                          // crítico
        assertEquals(Level.CRITICO, c.update(44.0));             // ainda acima de 43
        assertEquals(Level.CRITICO, c.update(43.0));
        assertEquals(Level.MUITO_QUENTE, c.update(42.9));        // abaixo de 43: retoma
        assertEquals(Level.MUITO_QUENTE, c.update(40.0));
        assertEquals(Level.QUENTE, c.update(39.9));              // abaixo de 40
        assertEquals(Level.QUENTE, c.update(36.0));
        assertEquals(Level.NORMAL, c.update(35.9));              // abaixo de 36
    }

    @Test
    public void pulaNiveisQuandoATemperaturaMuda() {
        assertEquals(Level.MUITO_QUENTE, new ThermalController().update(43.0));
        assertEquals(Level.CRITICO, new ThermalController().update(50.0));
        ThermalController c = new ThermalController();
        c.update(46.0);
        assertEquals(Level.NORMAL, c.update(30.0));              // esfriou de vez
    }

    @Test
    public void naoOscilaNaFronteira() {
        ThermalController c = new ThermalController();
        int changes = 0;
        Level last = c.level();
        for (int i = 0; i < 100; i++) {
            Level now = c.update(i % 2 == 0 ? 38.5 : 37.5);      // oscila em torno de 38
            if (now != last) {
                changes++;
                last = now;
            }
        }
        assertEquals(1, changes);                                // sobe uma vez e fica
    }

    @Test
    public void periodoEfetivoEOMaiorEntreOPedidoEOMinimoTermico() {
        assertEquals(1000, ThermalController.effectivePeriodMs(1000, Level.NORMAL));
        assertEquals(2000, ThermalController.effectivePeriodMs(500, Level.QUENTE));
        assertEquals(5000, ThermalController.effectivePeriodMs(5000, Level.QUENTE));
        assertEquals(5000, ThermalController.effectivePeriodMs(1000, Level.MUITO_QUENTE));
        assertEquals(0, ThermalController.effectivePeriodMs(1000, Level.CRITICO));   // pausado
    }

    @Test
    public void temperaturaInvalidaEhRecusadaESemMudarONivel() {
        ThermalController c = new ThermalController();
        c.update(40.0);
        assertThrows(IllegalArgumentException.class, () -> c.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> c.update(Double.POSITIVE_INFINITY));
        assertEquals(Level.QUENTE, c.level());
    }
}
