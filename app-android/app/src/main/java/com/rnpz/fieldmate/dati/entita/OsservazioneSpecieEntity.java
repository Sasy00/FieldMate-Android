package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Tabella «osservazione_specie»: elenco delle specie del rilievo di botanica con l'abbondanza (RF17). */
@Entity(tableName = "osservazione_specie",
        indices = {@Index(value = {"rilevazione_id", "specie_id"}, unique = true)},
        foreignKeys = @ForeignKey(entity = SchedaBotanicaEntity.class, parentColumns = "rilevazione_id",
                childColumns = "rilevazione_id", onDelete = ForeignKey.CASCADE))
public class OsservazioneSpecieEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String rilevazione_id = "";
    /** specie del catalogo */
    public Integer specie_id;
    /** specie non in catalogo (prevista per la 1.1: la 1.0 non la usa) */
    public String nome_provvisorio;
    /** scala di Braun-Blanquet: r, +, 1, 2, 3, 4, 5 */
    @NonNull public String abbondanza = "";
}
