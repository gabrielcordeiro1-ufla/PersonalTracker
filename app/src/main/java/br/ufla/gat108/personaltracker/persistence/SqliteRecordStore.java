package br.ufla.gat108.personaltracker.persistence;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * SQLite com SQLiteOpenHelper (D-04). As colunas sensíveis (posição e detalhe) já chegam cifradas
 * uma a uma pelo AesGcmVault; o banco inteiro NÃO é cifrado por biblioteca. Só roda no Android.
 */
public final class SqliteRecordStore extends SQLiteOpenHelper implements RecordStore {

    private static final String DB_NAME = "events.db";
    private static final int DB_VERSION = 1;

    public SqliteRecordStore(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT NOT NULL, "
                + "ts INTEGER NOT NULL, lat BLOB NOT NULL, lon BLOB NOT NULL, detail BLOB NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // versão única por enquanto
    }

    @Override
    public void insert(EncryptedEventRow row) {
        ContentValues values = new ContentValues();
        values.put("type", row.type);
        values.put("ts", row.timestamp);
        values.put("lat", row.latitude);
        values.put("lon", row.longitude);
        values.put("detail", row.detail);
        getWritableDatabase().insertOrThrow("events", null, values);
    }

    @Override
    public List<EncryptedEventRow> all() {
        List<EncryptedEventRow> rows = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT type, ts, lat, lon, detail FROM events ORDER BY id", null)) {
            while (c.moveToNext()) {
                rows.add(new EncryptedEventRow(c.getString(0), c.getLong(1), c.getBlob(2), c.getBlob(3), c.getBlob(4)));
            }
        }
        return rows;
    }

    @Override
    public int count() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM events", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
