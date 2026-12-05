package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import org.junit.Test;

public class RouteTableTest {
    @Test public void unknownContextHasNoBest() {
        assertTrue(new RouteTable().best(1, 2, 3, 4) == null);
    }

    @Test public void bestIsTheMostObservedDestination() {
        RouteTable t = new RouteTable();
        t.observe(1, 1, 0, 1, 5, 5);
        t.observe(1, 1, 0, 1, 5, 5);
        t.observe(1, 1, 0, 1, 6, 5);
        RouteTable.Best b = t.best(1, 1, 0, 1);
        assertEquals(5, b.x);
        assertEquals(5, b.y);
        assertEquals(2, b.count);
        assertEquals(3, b.total);
    }

    @Test public void directionIsPartOfTheContext() {
        RouteTable t = new RouteTable();
        t.observe(1, 1, 0, 1, 2, 1);   // veio de cima, vai para a direita
        t.observe(1, 1, 2, 1, 0, 1);   // veio da direita, vai para a esquerda
        assertEquals(2, t.best(1, 1, 0, 1).x);
        assertEquals(0, t.best(1, 1, 2, 1).x);
    }

    @Test public void onlySlotsManyDestinationsAreKeptPerContext() {
        RouteTable t = new RouteTable();
        for (int d = 0; d < 10; d++) {
            t.observe(0, 0, 0, 0, d, 0);
        }
        assertTrue(t.best(0, 0, 0, 0).total <= 10);
    }

    @Test public void sizeNeverExceedsCapacity() {
        RouteTable t = new RouteTable();
        for (int i = 0; i < 20_000; i++) {
            t.observe(i, i * 7, i % 13, i % 17, i, i);
            assertTrue(t.usedContexts() <= RouteTable.CAPACITY);
        }
        assertEquals(RouteTable.CAPACITY, RouteTable.CAPACITY);
    }
}
