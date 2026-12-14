package com.rnpz.fieldmate.dominio;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;

/**
 * Configurazione di un'attività (RF04), letta dal JSON della colonna attivita.campi.
 * Il docente decide campi obbligatori, unità e intervalli; app e server applicano le stesse regole
 * (server/src/services/validazione.js). Esempio per la chimica:
 * <pre>
 * { "punto_obbligatorio": true,
 *   "parametri": [ { "codice": "ph", "etichetta": "pH", "unita": "", "obbligatorio": true,
 *                    "dominio": [0, 14], "operativo": [4, 10] } ] }
 * </pre>
 * I nomi dei campi Java sono quelli del JSON, così Gson li riempie da solo.
 */
public class Configurazione {

    /** Campo di una scheda di geologia o di botanica. */
    public static class Campo {
        public static final String TESTO = "testo";
        public static final String NUMERO = "numero";
        public static final String SCELTA = "scelta";

        public String codice;
        public String etichetta;
        /** «testo», «numero» oppure «scelta» */
        public String tipo = TESTO;
        public String unita;
        public boolean obbligatorio;
        /** per i numeri: [minimo, massimo] dei valori possibili */
        public List<Double> dominio;
        /** per i numeri: true se sono ammessi solo interi */
        public boolean intero;
        /** per le scelte: i valori ammessi */
        public List<String> opzioni = new ArrayList<>();
    }

    /** Parametro di chimica (una misura per parametro). */
    public static class Parametro {
        public String codice;
        public String etichetta;
        public String unita = "";
        public boolean obbligatorio;
        /** valori possibili: fuori da qui la misura è rifiutata */
        public List<Double> dominio;
        /** valori attesi: fuori da qui la misura si accetta solo con una nota (flag «fuori_range») */
        public List<Double> operativo;
    }

    /** convenzione delle giaciture, per esempio «immersione_inclinazione» */
    public String convenzione = "immersione_inclinazione";
    public boolean posizione_obbligatoria;
    public boolean punto_obbligatorio;
    public int giaciture_minime;
    public int specie_minime;
    /** scala di abbondanza di Braun-Blanquet: r, +, 1, 2, 3, 4, 5 */
    public List<String> scala_abbondanza = new ArrayList<>();
    public List<Campo> campi = new ArrayList<>();
    public List<Parametro> parametri = new ArrayList<>();

    /** Legge la configurazione dal JSON; se il testo non è valido restituisce una configurazione vuota. */
    public static Configurazione da(String json) {
        try {
            Configurazione c = new Gson().fromJson(json, Configurazione.class);
            return c != null ? c : new Configurazione();
        } catch (JsonParseException e) {
            return new Configurazione();
        }
    }

    public Campo campo(String codice) {
        for (Campo c : campi) {
            if (c.codice.equals(codice)) return c;
        }
        return null;
    }

    public Parametro parametro(String codice) {
        for (Parametro p : parametri) {
            if (p.codice.equals(codice)) return p;
        }
        return null;
    }
}
