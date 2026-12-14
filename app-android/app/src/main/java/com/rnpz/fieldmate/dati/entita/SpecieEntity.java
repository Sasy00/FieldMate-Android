package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «specie»: il catalogo delle specie scaricato con il pacchetto (RF17). */
@Entity(tableName = "specie")
public class SpecieEntity {
    @PrimaryKey public int id;
    @NonNull public String nome_accettato = "";
    public String famiglia;
    public int versione_catalogo;

    /** testo mostrato nell'elenco a scomparsa della ricerca */
    @NonNull
    @Override
    public String toString() {
        return nome_accettato;
    }
}
