package com.rnpz.fieldmate.dominio;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Controlli sui valori delle schede (RF12, RF22, RF26), fatti mentre si compila:
 * un valore impossibile non si salva, un valore fuori dall'intervallo operativo richiede una nota,
 * e la consegna è possibile solo quando non mancano campi obbligatori.
 * Il server ripete gli stessi controlli (server/src/services/validazione.js).
 * Classe in Java puro: si prova con i test JUnit (ValidatoreTest).
 */
public class Validatore {

    /** Esito del controllo di un valore. */
    public enum Esito {
        /** valore corretto */
        VALIDO,
        /** nessun valore: non è un errore, al massimo è un campo mancante */
        VUOTO,
        /** serviva un numero */
        NON_NUMERICO,
        /** serviva un numero intero */
        NON_INTERO,
        /** valore impossibile (fuori dal dominio): non si salva */
        FUORI_DOMINIO,
        /** fuori dall'intervallo operativo: si salva solo con una nota */
        FUORI_RANGE,
        /** valore non tra le opzioni della scelta */
        NON_AMMESSO,
        /** il codice non è nella configurazione */
        CAMPO_SCONOSCIUTO;

        /** true se il valore si può salvare così com'è */
        public boolean salvabile() {
            return this == VALIDO || this == VUOTO;
        }
    }

    /**
     * Controlla il valore di un campo della scheda o di un parametro di chimica.
     *
     * @param codice codice del campo o del parametro nella configurazione
     * @param valore testo scritto dall'utente (o un numero)
     */
    public Esito valida(String codice, Object valore, Configurazione configurazione) {
        Configurazione.Campo campo = configurazione.campo(codice);
        if (campo != null) return validaCampo(campo, valore);
        Configurazione.Parametro parametro = configurazione.parametro(codice);
        if (parametro != null) return validaParametro(parametro, valore);
        return Esito.CAMPO_SCONOSCIUTO;
    }

    private Esito validaCampo(Configurazione.Campo campo, Object valore) {
        if (vuoto(valore)) return Esito.VUOTO;
        if (Configurazione.Campo.NUMERO.equals(campo.tipo)) {
            Double n = numero(valore);
            if (n == null) return Esito.NON_NUMERICO;
            if (campo.intero && n != Math.floor(n)) return Esito.NON_INTERO;
            if (fuori(n, campo.dominio)) return Esito.FUORI_DOMINIO;
            return Esito.VALIDO;
        }
        if (Configurazione.Campo.SCELTA.equals(campo.tipo)) {
            return campo.opzioni.contains(valore.toString().trim()) ? Esito.VALIDO : Esito.NON_AMMESSO;
        }
        return Esito.VALIDO;
    }

    private Esito validaParametro(Configurazione.Parametro parametro, Object valore) {
        if (vuoto(valore)) return Esito.VUOTO;
        Double n = numero(valore);
        if (n == null) return Esito.NON_NUMERICO;
        if (fuori(n, parametro.dominio)) return Esito.FUORI_DOMINIO;
        if (fuori(n, parametro.operativo)) return Esito.FUORI_RANGE;
        return Esito.VALIDO;
    }

    /** Controlla un valore numerico in un intervallo fisso (per esempio la direzione di una giacitura, 0–360°). */
    public Esito validaIntervallo(Object valore, double minimo, double massimo) {
        if (vuoto(valore)) return Esito.VUOTO;
        Double n = numero(valore);
        if (n == null) return Esito.NON_NUMERICO;
        return n < minimo || n > massimo ? Esito.FUORI_DOMINIO : Esito.VALIDO;
    }

    /**
     * Campi obbligatori ancora vuoti, con le etichette da mostrare all'utente.
     * Se l'elenco è vuoto la rilevazione si può consegnare (RF26).
     */
    public List<String> campiMancanti(RilevazioneCompleta r, Configurazione c) {
        List<String> mancanti = new ArrayList<>();
        RilevazioneEntity ril = r.rilevazione;
        if (c.posizione_obbligatoria && (ril.lat == null || ril.lon == null)) mancanti.add("Posizione");
        if (c.punto_obbligatorio && ril.punto_id == null) mancanti.add("Punto di campionamento");
        for (Configurazione.Campo campo : c.campi) {
            if (campo.obbligatorio && vuoto(CampiScheda.leggi(r, campo.codice))) mancanti.add(campo.etichetta);
        }
        for (Configurazione.Parametro p : c.parametri) {
            if (p.obbligatorio && r.misura(p.codice) == null) mancanti.add(p.etichetta);
        }
        if (quanti(r.giaciture) < c.giaciture_minime) mancanti.add("Giaciture");
        if (quanti(r.specie) < c.specie_minime) mancanti.add("Specie");
        return mancanti;
    }

    /** Messaggio da mostrare sotto il campo per un esito non valido (null se il valore va bene). */
    public String messaggio(Esito esito, List<Double> dominio, List<Double> operativo) {
        switch (esito) {
            case NON_NUMERICO:
                return "Serve un numero";
            case NON_INTERO:
                return "Serve un numero intero";
            case FUORI_DOMINIO:
                return dominio != null && dominio.size() == 2
                        ? "Valore impossibile: ammesso da " + testo(dominio.get(0)) + " a " + testo(dominio.get(1))
                        : "Valore impossibile";
            case FUORI_RANGE:
                return operativo != null && operativo.size() == 2
                        ? "Fuori dall'intervallo operativo " + testo(operativo.get(0)) + "–" + testo(operativo.get(1))
                        + ": aggiungi una nota"
                        : "Fuori dall'intervallo operativo: aggiungi una nota";
            case NON_AMMESSO:
                return "Scegli uno dei valori proposti";
            case CAMPO_SCONOSCIUTO:
                return "Campo non previsto dalla configurazione";
            default:
                return null;
        }
    }

    // ---------------------------------------------------------------- utilità

    /**
     * Converte in numero un valore scritto dall'utente; accetta sia la virgola sia il punto decimale.
     * Restituisce null se il testo non è un numero.
     */
    public static Double numero(Object valore) {
        if (valore == null) return null;
        if (valore instanceof Number) return ((Number) valore).doubleValue();
        String testo = valore.toString().trim().replace(',', '.');
        if (testo.isEmpty()) return null;
        try {
            double n = Double.parseDouble(testo);
            return Double.isNaN(n) || Double.isInfinite(n) ? null : n;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean vuoto(Object valore) {
        return valore == null || valore.toString().trim().isEmpty();
    }

    private static boolean fuori(double n, List<Double> intervallo) {
        return intervallo != null && intervallo.size() == 2 && (n < intervallo.get(0) || n > intervallo.get(1));
    }

    private static int quanti(List<?> lista) {
        return lista == null ? 0 : lista.size();
    }

    /** 4.0 → «4», 7.5 → «7,5» */
    private static String testo(double n) {
        return n == Math.floor(n) ? String.valueOf((long) n) : String.valueOf(n).replace('.', ',');
    }
}
