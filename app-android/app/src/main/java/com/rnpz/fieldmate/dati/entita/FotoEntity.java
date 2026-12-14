package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Tabella «foto»: foto della rilevazione con nota e posizione (RF13). Il file resta nella memoria dell'app. */
@Entity(tableName = "foto", indices = {@Index("rilevazione_id")},
        foreignKeys = @ForeignKey(entity = RilevazioneEntity.class, parentColumns = "id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class FotoEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String rilevazione_id = "";
    /** file nella memoria interna dell'app; vuoto se la foto è stata scattata su un altro telefono */
    @NonNull public String percorso_locale = "";
    /** 1 = il file è già sul server */
    public int caricata;
    public String nota;
    public Double lat;
    public Double lon;
    /** annotazioni sulla foto: previste per la 1.1, nella 1.0 restano vuote */
    public String annotazioni;
    public long scattata_il;
}
