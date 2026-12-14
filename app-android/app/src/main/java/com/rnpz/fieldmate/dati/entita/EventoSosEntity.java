package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «evento_sos»: ogni SOS lanciato dal telefono; si invia al server con la coda (RF30). */
@Entity(tableName = "evento_sos")
public class EventoSosEntity {
    @PrimaryKey @NonNull public String id = "";
    public int gruppo_id;
    public Double lat;
    public Double lon;
    public Double accuratezza_m;
    public long avvenuto_il;
    /** 1 = SMS ai docenti partito */
    public int sms_inviato;
}
