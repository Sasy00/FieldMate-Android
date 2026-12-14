package com.rnpz.fieldmate.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.dati.dao.SessioneDao;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.rete.ApiClient;
import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.servizi.CifraturaToken;
import com.rnpz.fieldmate.servizi.SyncWorker;

import java.io.File;
import java.io.IOException;

import retrofit2.Response;

/**
 * Sessione dell'utente (RF01, RF02): accesso con email e password, sessione che vale anche offline,
 * token di accesso e di rinnovo.
 * - Il token di accesso (1 ora) resta solo in memoria.
 * - Il token di rinnovo (7 giorni) si salva nel database cifrato con il Keystore (CR-02).
 * - La password non si salva mai.
 * I metodi che leggono il database o usano la rete vanno chiamati fuori dal thread principale.
 */
public class SessioneRepository implements ApiClient.FornitoreToken {

    /** il server dà al token di accesso un'ora di validità: lo si rinnova qualche minuto prima */
    private static final long DURATA_TOKEN_ACCESSO_MS = 55 * 60 * 1000L;

    private final Context context;
    private final FieldMateDatabase database;
    private final SessioneDao dao;
    /** client senza token, per login e rinnovo */
    private final ApiService apiAccesso;

    private String tokenAccesso;
    private long scadenzaTokenAccesso;

    public SessioneRepository(Context context, FieldMateDatabase database) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.dao = database.sessioneDao();
        this.apiAccesso = ApiClient.crea(null);
    }

    /** L'utente collegato, oppure null. */
    public SessioneEntity sessione() {
        return dao.sessione();
    }

    public LiveData<SessioneEntity> osserva() {
        return dao.osserva();
    }

    /** true se l'utente è il leader del suo gruppo (CR-01). */
    public boolean isLeader() {
        SessioneEntity s = dao.sessione();
        return s != null && s.isLeader();
    }

    /** La sessione vale, anche senza rete, finché non scade il token di rinnovo. */
    public boolean sessioneValida() {
        SessioneEntity s = dao.sessione();
        return s != null && s.scade_il != null && s.scade_il > System.currentTimeMillis();
    }

    /**
     * Accesso con le credenziali di ateneo. Se prima era collegato un altro utente, i suoi dati
     * vengono cancellati dal telefono.
     */
    public SessioneEntity accedi(String email, String password) throws IOException, ErroreServer {
        Response<Messaggi.LoginRisposta> risposta = apiAccesso.login(new Messaggi.LoginRichiesta(email, password)).execute();
        Messaggi.LoginRisposta login = risposta.body();
        if (!risposta.isSuccessful() || login == null) {
            throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
        }

        SessioneEntity precedente = dao.sessione();
        boolean stessoUtente = precedente != null && precedente.utente_id.equals(login.utente.id);
        if (!stessoUtente) {
            SyncWorker.annulla(context);
            database.clearAllTables();
            eliminaFoto();
        }

        SessioneEntity s = new SessioneEntity();
        s.utente_id = login.utente.id;
        s.email = login.utente.email;
        s.nome = login.utente.nome;
        s.cognome = login.utente.cognome;
        s.ruolo = login.utente.ruolo;
        s.token_cifrato = CifraturaToken.cifra(login.token_rinnovo);
        s.scade_il = login.rinnovo_scade_il;
        if (stessoUtente) { // escursione e gruppo già scaricati restano validi
            s.escursione_id = precedente.escursione_id;
            s.gruppo_id = precedente.gruppo_id;
            s.gruppo_nome = precedente.gruppo_nome;
            s.leader_id = precedente.leader_id;
        }
        dao.salva(s);
        synchronized (this) {
            tokenAccesso = login.token;
            scadenzaTokenAccesso = System.currentTimeMillis() + DURATA_TOKEN_ACCESSO_MS;
        }
        SyncWorker.avviaPeriodica(context);
        return s;
    }

    /** Esce: cancella dal telefono sessione, dati e foto (eventuali modifiche non inviate vanno perse). */
    public void esci() {
        synchronized (this) {
            tokenAccesso = null;
        }
        SyncWorker.annulla(context);
        database.clearAllTables();
        eliminaFoto();
    }

    // ---------------------------------------------------------------- token per le chiamate al server

    @Override
    public synchronized String tokenValido() {
        if (tokenAccesso != null && System.currentTimeMillis() < scadenzaTokenAccesso) return tokenAccesso;
        return rinnovaToken();
    }

    @Override
    public synchronized String rinnovaToken() {
        tokenAccesso = null;
        SessioneEntity s = dao.sessione();
        if (s == null) return null;
        String tokenRinnovo = CifraturaToken.decifra(s.token_cifrato);
        if (tokenRinnovo == null) return null;
        try {
            Response<Messaggi.RinnovoRisposta> risposta =
                    apiAccesso.rinnova(new Messaggi.RinnovoRichiesta(tokenRinnovo)).execute();
            if (risposta.isSuccessful() && risposta.body() != null) {
                tokenAccesso = risposta.body().token;
                scadenzaTokenAccesso = System.currentTimeMillis() + DURATA_TOKEN_ACCESSO_MS;
            }
        } catch (IOException e) {
            // senza rete: la richiesta partirà senza token e fallirà, la coda resta com'è
        }
        return tokenAccesso;
    }

    /** Cartella delle foto nella memoria interna dell'app. */
    public static File cartellaFoto(Context context) {
        return new File(context.getFilesDir(), "foto");
    }

    private void eliminaFoto() {
        File[] file = cartellaFoto(context).listFiles();
        if (file == null) return;
        for (File f : file) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
