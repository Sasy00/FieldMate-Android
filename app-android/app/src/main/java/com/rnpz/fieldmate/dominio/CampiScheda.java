package com.rnpz.fieldmate.dominio;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;

/**
 * Collega i codici dei campi della configurazione (es. «litologia») alle colonne delle schede.
 * La configurazione decide quali campi mostrare e quali sono obbligatori; le colonne invece sono fisse
 * (fieldmate_telefono.dbml), quindi un codice che non corrisponde a nessuna colonna viene ignorato.
 */
public final class CampiScheda {

    private CampiScheda() {
    }

    /** Valore attuale di un campo della scheda (null se è vuoto o se il codice non esiste). */
    public static Object leggi(RilevazioneCompleta r, String codice) {
        if (r.schedaGeologia != null) return leggiGeologia(r.schedaGeologia, codice);
        if (r.schedaBotanica != null) return leggiBotanica(r.schedaBotanica, codice);
        return null;
    }

    private static Object leggiGeologia(SchedaGeologiaEntity s, String codice) {
        switch (codice) {
            case "litologia":
                return s.litologia;
            case "strutture":
                return s.strutture;
            case "note":
                return s.note;
            default:
                return null;
        }
    }

    private static Object leggiBotanica(SchedaBotanicaEntity s, String codice) {
        switch (codice) {
            case "localita":
                return s.localita;
            case "tipo_fisionomico":
                return s.tipo_fisionomico;
            case "substrato":
                return s.substrato;
            case "esposizione":
                return s.esposizione;
            case "inclinazione_gradi":
                return s.inclinazione_gradi;
            case "copertura_totale":
                return s.copertura_totale;
            case "altezza_media_cm":
                return s.altezza_media_cm;
            case "note":
                return s.note;
            default:
                return null;
        }
    }

    /**
     * Scrive un valore (già controllato dal Validatore) nella scheda di geologia.
     *
     * @return false se il codice non corrisponde a nessuna colonna
     */
    public static boolean scriviGeologia(SchedaGeologiaEntity s, String codice, Object valore) {
        switch (codice) {
            case "litologia":
                s.litologia = testo(valore);
                return true;
            case "strutture":
                s.strutture = testo(valore);
                return true;
            case "note":
                s.note = testo(valore);
                return true;
            default:
                return false;
        }
    }

    /**
     * Scrive un valore (già controllato dal Validatore) nella scheda di botanica.
     *
     * @return false se il codice non corrisponde a nessuna colonna
     */
    public static boolean scriviBotanica(SchedaBotanicaEntity s, String codice, Object valore) {
        switch (codice) {
            case "localita":
                s.localita = testo(valore);
                return true;
            case "tipo_fisionomico":
                s.tipo_fisionomico = testo(valore);
                return true;
            case "substrato":
                s.substrato = testo(valore);
                return true;
            case "esposizione":
                s.esposizione = testo(valore);
                return true;
            case "inclinazione_gradi":
                s.inclinazione_gradi = Validatore.numero(valore);
                return true;
            case "copertura_totale":
                Double copertura = Validatore.numero(valore);
                s.copertura_totale = copertura == null ? null : (int) Math.round(copertura);
                return true;
            case "altezza_media_cm":
                s.altezza_media_cm = Validatore.numero(valore);
                return true;
            case "note":
                s.note = testo(valore);
                return true;
            default:
                return false;
        }
    }

    /** Testo ripulito dagli spazi; null se è vuoto. */
    private static String testo(Object valore) {
        if (valore == null) return null;
        String t = valore.toString().trim();
        return t.isEmpty() ? null : t;
    }
}
