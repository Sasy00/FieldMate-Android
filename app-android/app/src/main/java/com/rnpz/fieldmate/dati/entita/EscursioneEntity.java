package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Tabella «escursione»: l'escursione scaricata con il pacchetto offline (sola lettura). */
@Entity(tableName = "escursione")
public class EscursioneEntity {
    @PrimaryKey public int id;
    @NonNull public String nome = "";
    /** «mezza_giornata» oppure «giornata_intera» */
    @NonNull public String tipo = "";
    /** data dell'escursione, in millisecondi */
    public long data;
    /** ora di rientro al punto di ritrovo, per esempio «17:30» */
    public String orario_rientro;
    public int versione_pacchetto;
}
