package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/** Tabella «scheda_geologia» (RF15): sottoclasse di rilevazione, stessa chiave. */
@Entity(tableName = "scheda_geologia",
        foreignKeys = @ForeignKey(entity = RilevazioneEntity.class, parentColumns = "id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class SchedaGeologiaEntity {
    @PrimaryKey @NonNull public String rilevazione_id = "";
    public String litologia;
    /** strutture deformative */
    public String strutture;
    public String note;
}
