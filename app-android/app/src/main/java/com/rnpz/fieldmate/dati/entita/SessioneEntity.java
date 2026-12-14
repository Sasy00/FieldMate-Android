package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Tabella «sessione»: una sola riga con l'utente collegato e il suo gruppo.
 * Sul telefono non c'è mai la password (CR-02): c'è solo il token di rinnovo, cifrato con il Keystore di Android.
 * I nomi dei campi sono quelli delle colonne del database (fieldmate_telefono.dbml).
 */
@Entity(tableName = "sessione")
public class SessioneEntity {
    @PrimaryKey @NonNull public String utente_id = "";
    @NonNull public String email = "";
    public String nome;
    public String cognome;
    /** «studente» oppure «docente» */
    @NonNull public String ruolo = "studente";
    /** token di rinnovo cifrato (vedi servizi/CifraturaToken) */
    @NonNull public String token_cifrato = "";
    /** scadenza del token di rinnovo, in millisecondi: fino ad allora la sessione vale anche offline */
    public Long scade_il;
    /** escursione scaricata sul telefono */
    public Integer escursione_id;
    public Integer gruppo_id;
    public String gruppo_nome;
    /** se è uguale a utente_id l'utente è il leader e può scrivere e consegnare (CR-01) */
    public String leader_id;

    public boolean isDocente() {
        return "docente".equals(ruolo);
    }

    public boolean isLeader() {
        return !isDocente() && utente_id.equals(leader_id);
    }

    public String nomeCompleto() {
        return (nome == null ? "" : nome) + " " + (cognome == null ? "" : cognome);
    }
}
