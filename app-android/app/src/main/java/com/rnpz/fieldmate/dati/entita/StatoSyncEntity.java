package com.rnpz.fieldmate.dati.entita;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «stato_sync»: fino a dove il telefono ha già ricevuto le modifiche del server (cursore del pull). */
@Entity(tableName = "stato_sync")
public class StatoSyncEntity {
    @PrimaryKey public int escursione_id;
    /** ultimo seq ricevuto con il pull */
    public long cursore;
    /** ora dell'ultima sincronizzazione riuscita, in millisecondi */
    public Long ultima_sync;
}
