package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Tabella «giacitura»: una o più misure di direzione e inclinazione per scheda di geologia (RF15). */
@Entity(tableName = "giacitura", indices = {@Index("rilevazione_id")},
        foreignKeys = @ForeignKey(entity = SchedaGeologiaEntity.class, parentColumns = "rilevazione_id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class GiacituraEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String rilevazione_id = "";
    /** strato, faglia, frattura, ... */
    public String tipo;
    /** 0–360° */
    public double direzione;
    /** 0–90° */
    public double inclinazione;
    /** convenzione dell'escursione, per esempio «immersione_inclinazione» */
    @NonNull public String convenzione = "";
    /** nella versione 1.0 sempre «manuale» (il sensore è previsto per la 1.1) */
    @NonNull public String fonte = "manuale";
}
