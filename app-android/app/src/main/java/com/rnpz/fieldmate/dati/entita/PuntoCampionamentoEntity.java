package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «punto_campionamento»: punti fissi del docente (es. RV1). Gli stop riservati non arrivano agli studenti. */
@Entity(tableName = "punto_campionamento")
public class PuntoCampionamentoEntity {
    @PrimaryKey public int id;
    public int escursione_id;
    @NonNull public String codice = "";
    public String descrizione;
    public double lat;
    public double lon;
}
