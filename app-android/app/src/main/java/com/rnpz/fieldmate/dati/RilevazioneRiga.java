package com.rnpz.fieldmate.dati;

import androidx.room.Embedded;

import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;

/** Riga dell'elenco delle rilevazioni (schermata Rilevazioni e mappa): la rilevazione più qualche dato di riepilogo. */
public class RilevazioneRiga {
    @Embedded
    public RilevazioneEntity rilevazione;
    /** disciplina dell'attività: geologia, botanica o chimica */
    public String disciplina;
    /** codice del punto di campionamento (es. RV1), se c'è */
    public String punto_codice;
    /** quante misure, giaciture o specie contiene */
    public int elementi;
    /** true se ci sono modifiche ancora da inviare al server */
    public boolean in_coda;
}
