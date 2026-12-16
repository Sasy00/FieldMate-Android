package com.rnpz.fieldmate.ui;

import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Formattazione di numeri, date e nomi per l'interfaccia (in italiano). */
public final class Formato {

    private static final Locale ITALIANO = Locale.ITALY;

    private Formato() {
    }

    /**
     * Numero all'italiana: virgola decimale e senza zeri inutili (7.50 → «7,5»).
     * Si usa anche nei campi modificabili: il Validatore accetta sia la virgola sia il punto.
     */
    public static String numero(Double n) {
        if (n == null) return "";
        return BigDecimal.valueOf(n).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** Valore di un campo della scheda come testo da mettere nel campo modificabile. */
    public static String testoCampo(Object valore) {
        if (valore == null) return "";
        if (valore instanceof Double) return numero((Double) valore);
        return valore.toString();
    }

    public static String ora(long millisecondi) {
        return new SimpleDateFormat("HH:mm", ITALIANO).format(new Date(millisecondi));
    }

    public static String dataOra(long millisecondi) {
        return new SimpleDateFormat("dd/MM · HH:mm", ITALIANO).format(new Date(millisecondi));
    }

    /** Data dell'escursione: il server la manda come mezzanotte UTC del giorno. */
    public static String dataEscursione(long millisecondi) {
        SimpleDateFormat formato = new SimpleDateFormat("d MMMM yyyy", ITALIANO);
        formato.setTimeZone(TimeZone.getTimeZone("UTC"));
        return formato.format(new Date(millisecondi));
    }

    /** Giorno scelto nel calendario → mezzanotte UTC in millisecondi, come la vuole il server (mese da 0 a 11). */
    public static long giorno(int anno, int mese, int giorno) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(anno, mese, giorno);
        return c.getTimeInMillis();
    }

    /** «oggi alle 08:12», «15/06 alle 08:12» oppure «mai». */
    public static String quando(Long millisecondi) {
        if (millisecondi == null) return "mai";
        Calendar adesso = Calendar.getInstance();
        Calendar allora = Calendar.getInstance();
        allora.setTimeInMillis(millisecondi);
        boolean oggi = adesso.get(Calendar.YEAR) == allora.get(Calendar.YEAR)
                && adesso.get(Calendar.DAY_OF_YEAR) == allora.get(Calendar.DAY_OF_YEAR);
        String giorno = oggi ? "oggi" : new SimpleDateFormat("dd/MM", ITALIANO).format(new Date(millisecondi));
        return giorno + " alle " + ora(millisecondi);
    }

    /** «46,3126 N 11,7481 E» */
    public static String coordinate(double lat, double lon) {
        return String.format(ITALIANO, "%.4f %s %.4f %s", Math.abs(lat), lat >= 0 ? "N" : "S",
                Math.abs(lon), lon >= 0 ? "E" : "O");
    }

    /** «± 7 m» */
    public static String accuratezza(Double metri) {
        return metri == null ? "" : "± " + Math.round(metri) + " m";
    }

    /** «1.890 m» */
    public static String quota(Double metri) {
        return metri == null ? "" : NumberFormat.getIntegerInstance(ITALIANO).format(Math.round(metri)) + " m";
    }

    /** «geologia» → «Geologia» */
    public static String disciplina(String disciplina) {
        return maiuscola(disciplina);
    }

    /** Prima lettera maiuscola. */
    public static String maiuscola(String testo) {
        if (testo == null || testo.isEmpty()) return "";
        return testo.substring(0, 1).toUpperCase(ITALIANO) + testo.substring(1);
    }

    /** true se il testo è null o fatto solo di spazi. */
    public static boolean vuoto(String testo) {
        return testo == null || testo.trim().isEmpty();
    }

    public static String stato(String stato) {
        if (RilevazioneEntity.CONSEGNATA.equals(stato)) return "Consegnata";
        if (RilevazioneEntity.RESTITUITA.equals(stato)) return "Restituita";
        if (RilevazioneEntity.PUBBLICATA.equals(stato)) return "Pubblicata";
        return "Bozza";
    }

    public static String tipoEscursione(String tipo) {
        if ("giornata_intera".equals(tipo)) return "Giornata intera";
        if ("mezza_giornata".equals(tipo)) return "Mezza giornata";
        return tipo == null ? "" : tipo;
    }

    /** «4 misure», «1 giacitura», «3 specie» */
    public static String elementi(String disciplina, int n) {
        if (AttivitaEntity.CHIMICA.equals(disciplina)) return n + (n == 1 ? " misura" : " misure");
        if (AttivitaEntity.GEOLOGIA.equals(disciplina)) return n + (n == 1 ? " giacitura" : " giaciture");
        return n + " specie";
    }
}
