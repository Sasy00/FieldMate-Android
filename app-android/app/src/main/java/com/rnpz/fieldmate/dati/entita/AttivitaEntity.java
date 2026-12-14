package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Tabella «attivita»: attività dell'escursione con la sua configurazione più recente.
 * «campi» è il JSON della configurazione (campi obbligatori, unità, intervalli, scala): lo legge dominio/Configurazione.
 */
@Entity(tableName = "attivita")
public class AttivitaEntity {
    public static final String GEOLOGIA = "geologia";
    public static final String BOTANICA = "botanica";
    public static final String CHIMICA = "chimica";

    @PrimaryKey public int id;
    public int escursione_id;
    /** «geologia», «botanica» oppure «chimica» */
    @NonNull public String disciplina = "";
    @NonNull public String nome = "";
    public int versione_config;
    @NonNull public String campi = "{}";
    @NonNull public String regole_visibilita = "{}";
}
