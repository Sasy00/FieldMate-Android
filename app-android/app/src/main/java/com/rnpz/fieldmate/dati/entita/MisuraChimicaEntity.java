package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Tabella «misura_chimica» (RF22, RF23): una misura per parametro della rilevazione di chimica. */
@Entity(tableName = "misura_chimica", indices = {@Index("rilevazione_id")},
        foreignKeys = @ForeignKey(entity = RilevazioneEntity.class, parentColumns = "id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class MisuraChimicaEntity {
    public static final String OK = "ok";
    public static final String FUORI_RANGE = "fuori_range";

    @PrimaryKey @NonNull public String id = "";
    @NonNull public String rilevazione_id = "";
    /** codice del parametro della configurazione (es. «ph») */
    @NonNull public String parametro = "";
    public double valore;
    @NonNull public String unita = "";
    public String strumento;
    /** «ok» oppure «fuori_range» (fuori dall'intervallo operativo: serve la nota) */
    @NonNull public String flag_qualita = OK;
    public String nota;
    public long misurata_il;
}
