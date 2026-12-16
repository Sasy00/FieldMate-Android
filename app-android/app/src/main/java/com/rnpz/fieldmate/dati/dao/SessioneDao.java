package com.rnpz.fieldmate.dati.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.rnpz.fieldmate.dati.entita.SessioneEntity;

/** Accesso alla tabella sessione (una sola riga). */
@Dao
public interface SessioneDao {

    @Query("SELECT * FROM sessione LIMIT 1")
    SessioneEntity sessione();

    @Query("SELECT * FROM sessione LIMIT 1")
    LiveData<SessioneEntity> osserva();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void salva(SessioneEntity sessione);

    /** Dopo il download del pacchetto: escursione, gruppo e leader dell'utente. */
    @Query("UPDATE sessione SET escursione_id = :escursioneId, gruppo_id = :gruppoId, "
            + "gruppo_nome = :gruppoNome, leader_id = :leaderId")
    void impostaEscursione(int escursioneId, Integer gruppoId, String gruppoNome, String leaderId);

    /** L'escursione scaricata è stata eliminata: l'utente resta collegato ma senza escursione. */
    @Query("UPDATE sessione SET escursione_id = NULL, gruppo_id = NULL, gruppo_nome = NULL, leader_id = NULL")
    void togliEscursione();

    @Query("DELETE FROM sessione")
    void elimina();
}
