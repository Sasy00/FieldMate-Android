package com.rnpz.fieldmate.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.dao.CodaInvioDao;
import com.rnpz.fieldmate.dati.dao.PacchettoDao;
import com.rnpz.fieldmate.dati.dao.RilevazioneDao;
import com.rnpz.fieldmate.dati.entita.CodaInvioEntity;
import com.rnpz.fieldmate.dati.entita.EventoSosEntity;
import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;
import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Response;

/**
 * Sincronizzazione differita (RF27; D5 Sezione 3.2, SD3 e diagramma di attività della sincronizzazione):
 * 1. invio della coda a blocchi di 50 (push): ogni elemento porta lo stato completo e attuale
 *    dell'elemento, la versione da cui parte e un id_modifica che il server applica una volta sola;
 * 2. caricamento dei file delle foto, uno per richiesta;
 * 3. ricezione delle novità dal server (pull) a partire dal cursore salvato.
 * Una modifica rifiutata (per esempio perché superata) non si unisce ai dati del server: si avvisa l'utente
 * e si scarica di nuovo la versione del server.
 */
public class SyncRepository {

    /** Esito dell'invio della coda (D5: inviaCoda() : EsitoInvio). */
    public static class EsitoInvio {
        public int applicate;
        public final List<String> rifiutate = new ArrayList<>();
    }

    private static final int BLOCCO = 50;
    private static final MediaType JPEG = MediaType.get("image/jpeg");

    private final FieldMateDatabase database;
    private final RilevazioneDao rilevazioni;
    private final CodaInvioDao coda;
    private final PacchettoDao pacchetto;
    private final SessioneRepository sessione;
    private final ApiService api;
    /** messaggi per l'utente (modifiche rifiutate, sessione scaduta): li mostra MainActivity */
    private final MutableLiveData<String> avvisi = new MutableLiveData<>();

    public SyncRepository(FieldMateDatabase database, SessioneRepository sessione, ApiService api) {
        this.database = database;
        this.rilevazioni = database.rilevazioneDao();
        this.coda = database.codaInvioDao();
        this.pacchetto = database.pacchettoDao();
        this.sessione = sessione;
        this.api = api;
    }

    public LiveData<String> avvisi() {
        return avvisi;
    }

    public void avvisa(String messaggio) {
        avvisi.postValue(messaggio);
    }

    /** L'avviso è stato mostrato: non va ripetuto (per esempio dopo una rotazione dello schermo). */
    public void avvisoMostrato() {
        avvisi.setValue(null);
    }

    /**
     * Sincronizzazione completa. È «synchronized»: due sincronizzazioni non si sovrappongono mai.
     *
     * @return true se alla fine la coda è vuota (false se nel frattempo sono arrivate nuove modifiche)
     */
    public synchronized boolean sincronizza() throws IOException, ErroreServer {
        SessioneEntity s = sessione.sessione();
        if (s == null || s.escursione_id == null) return true; // niente da sincronizzare
        EsitoInvio esito = inviaCoda();
        if (!esito.rifiutate.isEmpty()) {
            avvisa("Il server ha rifiutato " + esito.rifiutate.size() + " modifiche: " + esito.rifiutate.get(0)
                    + ". Sul telefono torna la versione del server.");
        }
        caricaFoto();
        riceviAggiornamenti(s.escursione_id);
        return coda.quanti() == 0;
    }

    // ---------------------------------------------------------------- 1. push

    public EsitoInvio inviaCoda() throws IOException, ErroreServer {
        EsitoInvio esito = new EsitoInvio();
        while (true) {
            List<CodaInvioEntity> blocco = coda.prossimi(BLOCCO);
            if (blocco.isEmpty()) break;

            Messaggi.PushRichiesta richiesta = new Messaggi.PushRichiesta();
            List<String> orfani = new ArrayList<>();
            for (CodaInvioEntity elemento : blocco) {
                Messaggi.ElementoPush el = elementoDa(elemento);
                if (el == null) orfani.add(elemento.id_modifica); // l'elemento non esiste più sul telefono
                else richiesta.elementi.add(el);
            }
            if (!orfani.isEmpty()) coda.rimuovi(orfani);
            if (richiesta.elementi.isEmpty()) continue;

            Response<Messaggi.PushRisposta> risposta;
            try {
                risposta = api.push(richiesta).execute();
            } catch (IOException e) {
                coda.segnaErrore("Rete assente o server irraggiungibile");
                throw e;
            }
            if (!risposta.isSuccessful() || risposta.body() == null) {
                String messaggio = Messaggi.erroreDa(risposta);
                coda.segnaErrore(messaggio);
                throw new ErroreServer(risposta.code(), messaggio);
            }
            int rimossi = applicaEsiti(richiesta, risposta.body().risultati, esito);
            if (rimossi == 0) break; // nessun progresso: si riprova alla prossima sincronizzazione
        }
        return esito;
    }

    /** Costruisce l'elemento da inviare con lo stato attuale dell'elemento e la sua versione attuale. */
    private Messaggi.ElementoPush elementoDa(CodaInvioEntity elemento) {
        Messaggi.ElementoPush el = new Messaggi.ElementoPush();
        el.id_modifica = elemento.id_modifica;
        el.tipo = elemento.tipo;
        if (CodaInvioEntity.RILEVAZIONE.equals(elemento.tipo)) {
            RilevazioneCompleta c = rilevazioni.completa(elemento.riferimento_id);
            if (c == null) return null;
            el.rilevazione = c;
            el.versione_base = c.rilevazione.versione;
            return el;
        }
        if (CodaInvioEntity.EVENTO_SOS.equals(elemento.tipo)) {
            EventoSosEntity evento = database.sosDao().evento(elemento.riferimento_id);
            if (evento == null) return null;
            el.evento_sos = evento;
            return el;
        }
        return null;
    }

    /**
     * Applica gli esiti del server. Un elemento esce dalla coda solo se nel frattempo non è stato modificato
     * di nuovo (stesso id_modifica); altrimenti resta e partirà con la prossima sincronizzazione.
     *
     * @return quanti elementi sono usciti dalla coda
     */
    private int applicaEsiti(Messaggi.PushRichiesta richiesta, List<Messaggi.EsitoPush> risultati, EsitoInvio esito) {
        return database.runInTransaction(() -> {
            int rimossi = 0;
            boolean riscaricare = false;
            for (Messaggi.EsitoPush r : risultati) {
                Messaggi.ElementoPush inviato = cerca(richiesta, r.id_modifica);
                if (inviato == null) continue;
                boolean invariato = coda.perIdModifica(r.id_modifica) != null;
                if (invariato) {
                    coda.rimuovi(Collections.singletonList(r.id_modifica));
                    rimossi++;
                }
                boolean applicata = Messaggi.EsitoPush.APPLICATA.equals(r.esito);
                if (applicata) esito.applicate++;
                else esito.rifiutate.add(r.motivo != null ? r.motivo : "motivo sconosciuto");

                if (inviato.rilevazione != null) {
                    String id = inviato.rilevazione.rilevazione.id;
                    if (applicata && r.versione != null) {
                        // lo stato si aggiorna solo se non ci sono modifiche locali più recenti
                        if (invariato && r.stato != null) rilevazioni.aggiornaVersioneEStato(id, r.versione, r.stato);
                        else rilevazioni.aggiornaVersione(id, r.versione);
                    } else if (!applicata) {
                        riscaricare = true;
                    }
                }
            }
            // modifica rifiutata: si riparte dal cursore 0 e il pull riporta la versione del server
            if (riscaricare) pacchetto.azzeraCursori();
            return rimossi;
        });
    }

    private static Messaggi.ElementoPush cerca(Messaggi.PushRichiesta richiesta, String idModifica) {
        for (Messaggi.ElementoPush el : richiesta.elementi) {
            if (el.id_modifica.equals(idModifica)) return el;
        }
        return null;
    }

    // ---------------------------------------------------------------- 2. foto

    /** Carica i file delle foto i cui metadati sono già sul server, una foto per richiesta. */
    public void caricaFoto() throws IOException {
        for (FotoEntity f : rilevazioni.fotoDaCaricare()) {
            File file = new File(f.percorso_locale);
            if (!file.exists()) continue;
            Response<Void> risposta = api.caricaFoto(f.id, RequestBody.create(file, JPEG)).execute();
            if (risposta.isSuccessful()) rilevazioni.segnaFotoCaricata(f.id);
            // altrimenti si riprova alla prossima sincronizzazione
        }
    }

    // ---------------------------------------------------------------- 3. pull

    /**
     * Riceve le rilevazioni cambiate sul server dopo il cursore (D5: riceviAggiornamenti() : int).
     * Le copie locali con modifiche ancora in coda non vengono toccate: partiranno con il prossimo invio.
     *
     * @return quante rilevazioni sono state aggiornate sul telefono
     */
    public int riceviAggiornamenti(int escursioneId) throws IOException, ErroreServer {
        StatoSyncEntity stato = pacchetto.statoSync(escursioneId);
        long cursore = stato != null ? stato.cursore : 0;
        Response<Messaggi.PullRisposta> risposta = api.pull(escursioneId, cursore).execute();
        Messaggi.PullRisposta pull = risposta.body();
        if (!risposta.isSuccessful() || pull == null) {
            throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
        }
        return database.runInTransaction(() -> {
            int aggiornate = 0;
            for (RilevazioneCompleta c : pull.rilevazioni) {
                if (c == null || c.rilevazione == null) continue;
                if (coda.inCoda(c.rilevazione.id) > 0) continue;
                rilevazioni.sostituisci(c);
                aggiornate++;
            }
            for (String id : pull.rimosse) {
                if (coda.inCoda(id) == 0) rilevazioni.elimina(id);
            }
            // se durante la ricezione il cursore è stato azzerato (cambio di gruppo), resta azzerato:
            // la prossima volta si riceve tutto da capo
            StatoSyncEntity adesso = pacchetto.statoSync(escursioneId);
            boolean azzerato = adesso != null && adesso.cursore < cursore;
            pacchetto.aggiornaCursore(escursioneId, azzerato ? adesso.cursore : pull.cursore, System.currentTimeMillis());
            return aggiornate;
        });
    }
}
