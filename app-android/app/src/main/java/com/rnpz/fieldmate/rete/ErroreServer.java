package com.rnpz.fieldmate.rete;

/** Il server ha risposto con un errore (credenziali errate, permessi, dati non validi...). */
public class ErroreServer extends Exception {
    /** codice HTTP della risposta */
    public final int codice;

    public ErroreServer(int codice, String messaggio) {
        super(messaggio);
        this.codice = codice;
    }

    /** 401: la sessione non è più valida e bisogna accedere di nuovo. */
    public boolean sessioneScaduta() {
        return codice == 401;
    }
}
