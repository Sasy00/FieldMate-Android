package com.rnpz.fieldmate.ui.mappa;

/**
 * Un segnaposto da disegnare sulla mappa (D5, Figura 10: MappaViewModel.punti).
 * Può essere un punto di campionamento del docente oppure una rilevazione (propria o di un altro gruppo).
 */
public class PuntoMappa {

    public enum Tipo { PUNTO_CAMPIONAMENTO, RILEVAZIONE }

    public final Tipo tipo;
    public final double lat;
    public final double lon;
    /** testo del segnaposto, per esempio «RV1» oppure «Chimica · G2» */
    public final String etichetta;
    public final String descrizione;
    /** geologia, botanica o chimica (null per i punti di campionamento) */
    public final String disciplina;
    /** id del punto di campionamento (solo per PUNTO_CAMPIONAMENTO) */
    public final Integer puntoId;
    /** id della rilevazione (solo per RILEVAZIONE) */
    public final String rilevazioneId;
    /** true se la rilevazione è di un altro gruppo */
    public final boolean altroGruppo;
    /** true se dell'altro gruppo si vede solo la posizione */
    public final boolean soloPosizione;

    private PuntoMappa(Tipo tipo, double lat, double lon, String etichetta, String descrizione, String disciplina,
                       Integer puntoId, String rilevazioneId, boolean altroGruppo, boolean soloPosizione) {
        this.tipo = tipo;
        this.lat = lat;
        this.lon = lon;
        this.etichetta = etichetta;
        this.descrizione = descrizione;
        this.disciplina = disciplina;
        this.puntoId = puntoId;
        this.rilevazioneId = rilevazioneId;
        this.altroGruppo = altroGruppo;
        this.soloPosizione = soloPosizione;
    }

    public static PuntoMappa punto(int id, String codice, String descrizione, double lat, double lon) {
        return new PuntoMappa(Tipo.PUNTO_CAMPIONAMENTO, lat, lon, codice, descrizione, null, id, null, false, false);
    }

    public static PuntoMappa rilevazione(String id, String etichetta, String descrizione, String disciplina,
                                         double lat, double lon, boolean altroGruppo, boolean soloPosizione) {
        return new PuntoMappa(Tipo.RILEVAZIONE, lat, lon, etichetta, descrizione, disciplina, null, id,
                altroGruppo, soloPosizione);
    }
}
