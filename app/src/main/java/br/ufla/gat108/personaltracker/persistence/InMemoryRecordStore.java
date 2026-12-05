package br.ufla.gat108.personaltracker.persistence;

import java.util.ArrayList;
import java.util.List;

/** Armazenamento em memória, para testes. */
public final class InMemoryRecordStore implements RecordStore {
    private final List<EncryptedEventRow> rows = new ArrayList<>();

    @Override
    public synchronized void insert(EncryptedEventRow row) {
        rows.add(row);
    }

    @Override
    public synchronized List<EncryptedEventRow> all() {
        return new ArrayList<>(rows);
    }

    @Override
    public synchronized int count() {
        return rows.size();
    }

    /** Troca uma linha (para os testes de adulteração). */
    public synchronized void replace(int index, EncryptedEventRow row) {
        rows.set(index, row);
    }
}
