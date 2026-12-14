package com.rnpz.fieldmate.ui;

/**
 * Contenuto di un LiveData da usare una volta sola (un messaggio, una navigazione):
 * dopo una rotazione dello schermo non viene ripetuto.
 */
public class Evento<T> {
    private final T contenuto;
    private boolean gestito;

    public Evento(T contenuto) {
        this.contenuto = contenuto;
    }

    /** Il contenuto la prima volta, null le volte successive. */
    public T prendi() {
        if (gestito) return null;
        gestito = true;
        return contenuto;
    }
}
