package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Tabella «rilevazione»: superclasse delle schede. I dati della disciplina stanno in scheda_geologia,
 * scheda_botanica o misura_chimica. Contiene sia le rilevazioni del proprio gruppo (modificabili dal leader)
 * sia quelle degli altri gruppi ricevute secondo le regole di visibilità.
 */
@Entity(tableName = "rilevazione", indices = {@Index("attivita_id")})
public class RilevazioneEntity {
    public static final String BOZZA = "bozza";
    public static final String CONSEGNATA = "consegnata";
    public static final String RESTITUITA = "restituita";
    public static final String PUBBLICATA = "pubblicata";

    /** UUID creato sul telefono, uguale sul server */
    @PrimaryKey @NonNull public String id = "";
    public int attivita_id;
    public int gruppo_id;
    @NonNull public String gruppo_nome = "";
    @NonNull public String autore_id = "";
    /** punto fisso del docente (obbligatorio in chimica) */
    public Integer punto_id;
    public Double lat;
    public Double lon;
    /** quota in metri (in botanica è l'«Alt. s.l.m.» della scheda) */
    public Double quota;
    public Double accuratezza_m;
    /** «gps», «manuale» oppure «non_attendibile» (posizione simulata) */
    public String fonte_posizione;
    @NonNull public String stato = BOZZA;
    /** ultima versione nota del server (0 = mai inviata) */
    public int versione;
    public int versione_config;
    public String commento_docente;
    /** 1 = punto di un altro gruppo di cui si vede solo la posizione */
    public int solo_posizione;
    public long creata_il;
    public long modificata_il;

    /** Una rilevazione consegnata o pubblicata non si modifica più (la può riaprire solo il docente restituendola). */
    public boolean isChiusa() {
        return CONSEGNATA.equals(stato) || PUBBLICATA.equals(stato);
    }
}
