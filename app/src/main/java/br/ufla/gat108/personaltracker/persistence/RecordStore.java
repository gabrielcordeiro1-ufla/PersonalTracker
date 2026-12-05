package br.ufla.gat108.personaltracker.persistence;

import java.util.List;

/** Onde as linhas cifradas ficam guardadas: SQLite no aparelho, memória nos testes. */
public interface RecordStore {
    void insert(EncryptedEventRow row);

    /** Todas as linhas, da mais antiga para a mais nova. */
    List<EncryptedEventRow> all();

    int count();
}
