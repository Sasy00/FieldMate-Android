package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «contatto_emergenza»: la rubrica di emergenza dell'escursione, disponibile anche senza rete (RF31). */
@Entity(tableName = "contatto_emergenza")
public class ContattoEmergenzaEntity {
    /** ruolo dei contatti a cui l'SOS manda l'SMS */
    public static final String RUOLO_DOCENTE = "Docente";

    @PrimaryKey public int id;
    public int escursione_id;
    @NonNull public String nome = "";
    public String ruolo;
    @NonNull public String telefono = "";
}
