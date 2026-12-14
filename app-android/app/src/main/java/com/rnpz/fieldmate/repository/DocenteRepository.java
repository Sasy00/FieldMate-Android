package com.rnpz.fieldmate.repository;

import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;

import java.io.IOException;
import java.util.List;

import retrofit2.Response;

/**
 * Area docente minima (RF28): avanzamento dei gruppi e revisione delle rilevazioni consegnate
 * (pubblica oppure restituisci con un commento). Queste operazioni richiedono la rete.
 */
public class DocenteRepository {

    private final ApiService api;
    private final SyncRepository sync;

    public DocenteRepository(ApiService api, SyncRepository sync) {
        this.api = api;
        this.sync = sync;
    }

    public List<Messaggi.AvanzamentoGruppo> avanzamento(int escursioneId) throws IOException, ErroreServer {
        Response<List<Messaggi.AvanzamentoGruppo>> risposta = api.avanzamento(escursioneId).execute();
        if (!risposta.isSuccessful() || risposta.body() == null) {
            throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
        }
        return risposta.body();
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

    private static void verifica(Response<?> risposta) throws ErroreServer {
        if (!risposta.isSuccessful()) throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
    }
}
