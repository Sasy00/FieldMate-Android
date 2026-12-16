package com.rnpz.fieldmate.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.dati.dao.PacchettoDao;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;
import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;
import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.servizi.SyncWorker;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

import retrofit2.Response;

/**
 * Escursioni assegnate e pacchetto offline (RF03–RF05): configurazione, punti, specie e rubrica
 * si scaricano una volta con la rete e poi si usano sul campo senza rete.
 */
public class EscursioneRepository {

    private final Context context;
    private final FieldMateDatabase database;
    private final PacchettoDao dao;
    private final ApiService api;

    public EscursioneRepository(Context context, FieldMateDatabase database, ApiService api) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.dao = database.pacchettoDao();
        this.api = api;
    }

    /** Escursioni assegnate all'utente (serve la rete). */
    public List<Messaggi.EscursioneAssegnata> escursioniAssegnate() throws IOException, ErroreServer {
        Response<List<Messaggi.EscursioneAssegnata>> risposta = api.escursioni().execute();
        if (!risposta.isSuccessful() || risposta.body() == null) {
            throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
        }
        return risposta.body();
    }

    /** Scarica il pacchetto dell'escursione e lo salva sul telefono, insieme al gruppo e al leader. */
    public Messaggi.Pacchetto scaricaPacchetto(int escursioneId) throws IOException, ErroreServer {
        Response<Messaggi.Pacchetto> risposta = api.pacchetto(escursioneId).execute();
        Messaggi.Pacchetto p = risposta.body();
        if (!risposta.isSuccessful() || p == null || p.escursione == null) {
            throw new ErroreServer(risposta.code(), Messaggi.erroreDa(risposta));
        }
        Integer gruppoId = p.gruppo != null ? p.gruppo.id : null;
        database.runInTransaction(() -> {
            SessioneEntity prima = database.sessioneDao().sessione();
            dao.salva(p.escursione, p.attivita, p.punti, p.contatti, p.specie);
            // con un gruppo diverso si vedono rilevazioni diverse: la prossima ricezione riparte dall'inizio
            if (prima != null && !Objects.equals(prima.gruppo_id, gruppoId)) dao.azzeraCursore(p.escursione.id);
            database.sessioneDao().impostaEscursione(p.escursione.id,
                    gruppoId,
                    p.gruppo != null ? p.gruppo.nome : null,
                    p.gruppo != null ? p.gruppo.leader_id : null);
        });
        SyncWorker.sincronizzaOra(context); // riceve subito le rilevazioni già presenti sul server
        return p;
    }

    /** Il docente ha modificato l'escursione: se è quella scaricata su questo telefono, aggiorna il pacchetto. */
    public void aggiornaSeScaricata(int escursioneId) throws IOException, ErroreServer {
        if (scaricata(escursioneId)) scaricaPacchetto(escursioneId);
    }

    /** Il docente ha eliminato l'escursione: se è quella scaricata su questo telefono, la si toglie. */
    public void dimentica(int escursioneId) {
        database.runInTransaction(() -> {
            if (!scaricata(escursioneId)) return;
            dao.svuotaEscursioni();
            dao.svuotaAttivita();
            dao.svuotaPunti();
            dao.svuotaContatti();
            database.sessioneDao().togliEscursione();
        });
    }

    private boolean scaricata(int escursioneId) {
        SessioneEntity s = database.sessioneDao().sessione();
        return s != null && s.escursione_id != null && s.escursione_id == escursioneId;
    }

    // ---------------------------------------------------------------- dati del pacchetto, letti dal telefono

    public EscursioneEntity escursione(int id) {
        return dao.escursione(id);
    }

    public LiveData<EscursioneEntity> osservaEscursione(int id) {
        return dao.osservaEscursione(id);
    }

    public AttivitaEntity attivita(int id) {
        return dao.attivita(id);
    }

    public List<AttivitaEntity> attivitaDi(int escursioneId) {
        return dao.attivitaDi(escursioneId);
    }

    public LiveData<List<AttivitaEntity>> osservaAttivita(int escursioneId) {
        return dao.osservaAttivita(escursioneId);
    }

    public List<PuntoCampionamentoEntity> punti(int escursioneId) {
        return dao.punti(escursioneId);
    }

    public LiveData<List<PuntoCampionamentoEntity>> osservaPunti(int escursioneId) {
        return dao.osservaPunti(escursioneId);
    }

    public PuntoCampionamentoEntity punto(int id) {
        return dao.punto(id);
    }

    public List<ContattoEmergenzaEntity> contatti(int escursioneId) {
        return dao.contatti(escursioneId);
    }

    public LiveData<List<ContattoEmergenzaEntity>> osservaContatti(int escursioneId) {
        return dao.osservaContatti(escursioneId);
    }

    public List<SpecieEntity> specie() {
        return dao.specie();
    }

    public int quanteSpecie() {
        return dao.quanteSpecie();
    }

    public LiveData<StatoSyncEntity> osservaStatoSync(int escursioneId) {
        return dao.osservaStatoSync(escursioneId);
    }
}
