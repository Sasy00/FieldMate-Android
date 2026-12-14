package com.rnpz.fieldmate.dati.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.rnpz.fieldmate.dati.entita.EventoSosEntity;

/** Eventi SOS lanciati dal telefono. */
@Dao
public interface SosDao {

    @Insert
    void inserisci(EventoSosEntity evento);

    @Query("SELECT * FROM evento_sos WHERE id = :id")
    EventoSosEntity evento(String id);

    /** Ora dell'ultimo SOS (null se non ce ne sono): serve a bloccare SOS ripetuti entro 2 minuti. */
    @Query("SELECT MAX(avvenuto_il) FROM evento_sos")
    Long ultimoSos();

    @Query("UPDATE evento_sos SET sms_inviato = 1 WHERE id = :id")
    void segnaSmsInviato(String id);
}
