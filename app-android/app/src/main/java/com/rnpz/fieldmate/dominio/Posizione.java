package com.rnpz.fieldmate.dominio;

/** Una posizione letta dal GPS o indicata a mano sulla mappa (RF07). */
public class Posizione {
    public static final String GPS = "gps";
    public static final String MANUALE = "manuale";
    /** posizione simulata (app di «mock location»): si salva, ma segnata come non attendibile */
    public static final String NON_ATTENDIBILE = "non_attendibile";

    /** oltre questa accuratezza (in metri) la posizione si segnala come imprecisa */
    public static final double SOGLIA_IMPRECISA_M = 20;

    public final double lat;
    public final double lon;
    /** quota in metri, se il GPS la fornisce */
    public final Double quota;
    /** accuratezza in metri (null per la posizione manuale) */
    public final Double accuratezza;
    public final String fonte;
    /** ora della lettura, in millisecondi */
    public final long ora;

    public Posizione(double lat, double lon, Double quota, Double accuratezza, String fonte, long ora) {
        this.lat = lat;
        this.lon = lon;
        this.quota = quota;
        this.accuratezza = accuratezza;
        this.fonte = fonte;
        this.ora = ora;
    }

    public static Posizione manuale(double lat, double lon) {
        return new Posizione(lat, lon, null, null, MANUALE, System.currentTimeMillis());
    }

    public boolean imprecisa() {
        return accuratezza != null && accuratezza > SOGLIA_IMPRECISA_M;
    }
}
