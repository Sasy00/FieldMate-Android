package com.rnpz.fieldmate.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;

import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;

/** Colori della guida di stile: uno per disciplina e uno per stato della rilevazione. */
public final class Colori {

    private Colori() {
    }

    @ColorRes
    public static int disciplina(String disciplina) {
        if (AttivitaEntity.GEOLOGIA.equals(disciplina)) return R.color.geologia;
        if (AttivitaEntity.CHIMICA.equals(disciplina)) return R.color.chimica;
        return R.color.botanica;
    }

    @ColorRes
    public static int disciplinaChiaro(String disciplina) {
        if (AttivitaEntity.GEOLOGIA.equals(disciplina)) return R.color.geologia_chiaro;
        if (AttivitaEntity.CHIMICA.equals(disciplina)) return R.color.chimica_chiaro;
        return R.color.botanica_chiaro;
    }

    /** Colora l'etichetta dello stato (bozza gialla, consegnata e pubblicata verdi, restituita rossa). */
    public static void etichettaStato(View etichetta, String stato) {
        int sfondo;
        int testo;
        if (RilevazioneEntity.CONSEGNATA.equals(stato) || RilevazioneEntity.PUBBLICATA.equals(stato)) {
            sfondo = R.color.verde_chiaro;
            testo = R.color.verde_scuro;
        } else if (RilevazioneEntity.RESTITUITA.equals(stato)) {
            sfondo = R.color.sos_chiaro;
            testo = R.color.sos;
        } else {
            sfondo = R.color.avviso_chiaro;
            testo = R.color.avviso_scuro;
        }
        colora(etichetta, sfondo);
        if (etichetta instanceof android.widget.TextView) {
            ((android.widget.TextView) etichetta).setTextColor(ContextCompat.getColor(etichetta.getContext(), testo));
        }
    }

    /** Cambia il colore di sfondo di una vista mantenendone la forma (angoli arrotondati). */
    public static void colora(View vista, @ColorRes int colore) {
        Context c = vista.getContext();
        ViewCompat.setBackgroundTintList(vista, ColorStateList.valueOf(ContextCompat.getColor(c, colore)));
    }
}
