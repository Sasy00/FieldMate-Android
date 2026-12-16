package com.rnpz.fieldmate.repository;

import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;

import java.io.IOException;
import java.util.List;

import retrofit2.Response;

/**
 * Area docente: avanzamento dei gruppi e revisione delle rilevazioni consegnate (RF28), gestione di
 * escursioni, gruppi e leader (RF03, RF04). Queste operazioni richiedono la rete: i dati stanno sul server,
 * che controlla i permessi e le regole (server/src/services/gestioneService.js).
 */
public class DocenteRepository {

    private final ApiService api;
    private final SyncRepository sync;

    public DocenteRepository(ApiService api, SyncRepository sync) {
        this.api = api;
        this.sync = sync;
    }

    public List<Messaggi.AvanzamentoGruppo> avanzamento(int escursioneId) throws IOException, ErroreServer {
        return corpo(api.avanzamento(escursioneId).execute());
    }

    /** Restituisce la rilevazione al gruppo con un commento: il leader la ritrova modificabile. */
    public void restituisci(int escursioneId, String rilevazioneId, String commento) throws IOException, ErroreServer {
        verifica(api.restituisci(rilevazioneId, new Messaggi.Commento(commento)).execute());
        sync.riceviAggiornamenti(escursioneId);
    }

    /** Pubblica la rilevazione: entra nel dataset dell'escursione. */
    public void pubblica(int escursioneId, String rilevazioneId) throws IOException, ErroreServer {
        verifica(api.pubblica(rilevazioneId).execute());
        sync.riceviAggiornamenti(escursioneId);
    }

    // ---------------------------------------------------------------- escursioni

    /** Utenti da scegliere: ruolo «studente» per i gruppi, «docente» per assegnare un'escursione ai colleghi. */
    public List<Messaggi.Utente> utenti(String ruolo) throws IOException, ErroreServer {
        return corpo(api.utenti(ruolo).execute());
    }

    public Messaggi.DettaglioEscursione dettaglio(int escursioneId) throws IOException, ErroreServer {
        return corpo(api.dettaglioEscursione(escursioneId).execute());
    }

    /**
     * Crea un'escursione (escursioneId = 0) oppure modifica quella indicata.
     *
     * @return l'id dell'escursione salvata
     */
    public int salvaEscursione(int escursioneId, Messaggi.DatiEscursione dati) throws IOException, ErroreServer {
        return corpo(escursioneId == 0
                ? api.creaEscursione(dati).execute()
                : api.modificaEscursione(escursioneId, dati).execute()).id;
    }

    /** Il server rifiuta se i gruppi hanno già registrato dei dati. */
    public void eliminaEscursione(int escursioneId) throws IOException, ErroreServer {
        verifica(api.eliminaEscursione(escursioneId).execute());
    }

    // ---------------------------------------------------------------- gruppi

    /** Crea un gruppo nell'escursione (gruppoId = 0) oppure modifica quello indicato. */
    public void salvaGruppo(int escursioneId, int gruppoId, Messaggi.DatiGruppo dati) throws IOException, ErroreServer {
        verifica(gruppoId == 0
                ? api.creaGruppo(escursioneId, dati).execute()
                : api.modificaGruppo(gruppoId, dati).execute());
    }

    public void eliminaGruppo(int gruppoId) throws IOException, ErroreServer {
        verifica(api.eliminaGruppo(gruppoId).execute());
    }

    // ---------------------------------------------------------------- risposte del server

    private static void verifica(Response<?> risposta) throws ErroreServer {
        if (!risposta.isSuccessful()) throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
    }

    /** Il contenuto di una risposta riuscita. */
    private static <T> T corpo(Response<T> risposta) throws ErroreServer {
        verifica(risposta);
        if (risposta.body() == null) throw new ErroreServer(risposta.code(), "Risposta del server vuota");
        return risposta.body();
    }
}
