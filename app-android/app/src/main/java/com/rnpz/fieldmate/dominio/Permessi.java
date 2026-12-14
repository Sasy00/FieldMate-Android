package com.rnpz.fieldmate.dominio;

import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;

/**
 * Chi può modificare una rilevazione (CR-01): solo il leader del gruppo, e solo finché è in bozza o restituita.
 * Gli altri membri vedono le schede in sola lettura. Il server ripete lo stesso controllo.
 */
public final class Permessi {

    private Permessi() {
    }

    /** Motivo per cui la rilevazione è in sola lettura, oppure null se l'utente la può modificare. */
    public static String motivoSolaLettura(RilevazioneEntity r, SessioneEntity s) {
        if (s == null) return "Sessione assente: accedi di nuovo";
        if (s.isDocente()) {
            if (RilevazioneEntity.CONSEGNATA.equals(r.stato)) return "Area docente: la rilevazione si può restituire o pubblicare";
            if (RilevazioneEntity.PUBBLICATA.equals(r.stato)) return "Area docente: rilevazione pubblicata";
            return "Area docente: si potrà rivedere quando il gruppo la consegna";
        }
        if (r.solo_posizione == 1 || s.gruppo_id == null || r.gruppo_id != s.gruppo_id) {
            return "Rilevazione del gruppo " + r.gruppo_nome;
        }
        if (!s.isLeader()) return "Scrive e consegna solo il leader del gruppo";
        if (RilevazioneEntity.CONSEGNATA.equals(r.stato)) return "Consegnata: in attesa della revisione del docente";
        if (RilevazioneEntity.PUBBLICATA.equals(r.stato)) return "Pubblicata dal docente";
        return null;
    }

    public static boolean modificabile(RilevazioneEntity r, SessioneEntity s) {
        return motivoSolaLettura(r, s) == null;
    }
}
