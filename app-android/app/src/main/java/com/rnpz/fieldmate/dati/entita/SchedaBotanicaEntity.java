package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/** Tabella «scheda_botanica» (RF17–RF20): i campi della scheda cartacea del docente; la quota è rilevazione.quota. */
@Entity(tableName = "scheda_botanica",
        foreignKeys = @ForeignKey(entity = RilevazioneEntity.class, parentColumns = "id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class SchedaBotanicaEntity {
    @PrimaryKey @NonNull public String rilevazione_id = "";
    /** superficie ritrovabile negli anni (RF21, versione 1.1): nella 1.0 resta vuota */
    public String superficie_id;
    public String localita;
    /** tipo fisionomico di vegetazione */
    public String tipo_fisionomico;
    public String substrato;
    /** superficie del rilievo in m² (4 × 4 m) */
    public Double superficie_mq = 16.0;
    /** N, NE, E, SE, S, SO, O, NO, pianeggiante */
    public String esposizione;
    public Double inclinazione_gradi;
    /** copertura totale in % */
    public Integer copertura_totale;
    public Double altezza_media_cm;
    public String note;
}
