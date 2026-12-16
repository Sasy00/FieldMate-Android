package com.rnpz.fieldmate.ui.escursioni;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.repository.EscursioneRepository;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.BaseViewModel;
import com.rnpz.fieldmate.ui.Formato;

import java.io.IOException;
import java.util.List;

/** Escursioni assegnate e download del pacchetto offline (RF03–RF05). */
public class EscursioniViewModel extends BaseViewModel {

    /** Riepilogo dell'escursione scaricata, per la schermata «pronto a partire». */
    public static class Riepilogo {
        public int escursioneId;
        public String escursione;
        public String dettaglio;
        public String gruppo;
        public String attivita;
        public String rientro;
        public boolean leader;
        public boolean docente;
        public int versioneConfig;
        public int specie;
        public int contatti;
    }

    private final EscursioneRepository repository;
    private final MutableLiveData<List<Messaggi.EscursioneAssegnata>> elenco = new MutableLiveData<>();
    private final MutableLiveData<Boolean> caricamento = new MutableLiveData<>(false);
    private final MutableLiveData<String> errore = new MutableLiveData<>();
    private final MutableLiveData<Riepilogo> riepilogo = new MutableLiveData<>();
    /** numero di studenti del gruppo: arriva solo con il pacchetto appena scaricato */
    private volatile Integer membri;

    public EscursioniViewModel(@NonNull Application application) {
        super(application);
        repository = app.escursioneRepository();
    }

    public LiveData<List<Messaggi.EscursioneAssegnata>> elenco() {
        return elenco;
    }

    public LiveData<Boolean> caricamento() {
        return caricamento;
    }

    public LiveData<String> errore() {
        return errore;
    }

    public LiveData<Riepilogo> riepilogo() {
        return riepilogo;
    }

    /** Da chiamare ogni volta che si apre la schermata: tornando dalla gestione i dati possono essere cambiati. */
    public void apri() {
        app.suDatabase(this::preparaRiepilogo);
        caricaElenco();
    }

    /** Chiede al server le escursioni assegnate (serve la rete). */
    public void caricaElenco() {
        caricamento.setValue(true);
        errore.setValue(null);
        app.inRete(() -> {
            try {
                List<Messaggi.EscursioneAssegnata> assegnate = repository.escursioniAssegnate();
                elenco.postValue(assegnate);
                if (scaricataNonPiuAssegnata(assegnate)) {
                    errore.postValue("Non partecipi più all'escursione scaricata su questo telefono: scegline un'altra");
                }
            } catch (ErroreServer e) {
                errore.postValue(e.getMessage());
            } catch (IOException e) {
                errore.postValue("Senza rete: puoi usare solo l'escursione già scaricata");
            } finally {
                caricamento.postValue(false);
            }
        });
    }

    /** true se il docente ha eliminato l'escursione scaricata o ne ha tolto l'utente. */
    private boolean scaricataNonPiuAssegnata(List<Messaggi.EscursioneAssegnata> assegnate) {
        SessioneEntity s = app.sessioneRepository().sessione();
        if (s == null || s.escursione_id == null) return false;
        for (Messaggi.EscursioneAssegnata e : assegnate) {
            if (e.id == s.escursione_id) return false;
        }
        return true;
    }

    /** Scarica (o aggiorna) il pacchetto offline dell'escursione. */
    public void scarica(Messaggi.EscursioneAssegnata escursione) {
        caricamento.setValue(true);
        errore.setValue(null);
        app.inRete(() -> {
            try {
                Messaggi.Pacchetto p = repository.scaricaPacchetto(escursione.id);
                membri = p.gruppo != null ? p.gruppo.membri : null;
                preparaRiepilogo();
                mostra("Pacchetto scaricato: ora l'escursione funziona anche senza rete");
            } catch (ErroreServer e) {
                errore.postValue(e.getMessage());
            } catch (IOException e) {
                errore.postValue("Download non riuscito: controlla la connessione e riprova");
            } finally {
                caricamento.postValue(false);
            }
        });
    }

    /** Legge dal telefono il riepilogo dell'escursione scaricata (da chiamare fuori dal thread principale). */
    private void preparaRiepilogo() {
        SessioneEntity s = app.sessioneRepository().sessione();
        EscursioneEntity e = s != null && s.escursione_id != null ? repository.escursione(s.escursione_id) : null;
        if (e == null) {
            riepilogo.postValue(null);
            return;
        }
        Riepilogo r = new Riepilogo();
        r.escursioneId = e.id;
        r.escursione = e.nome;
        r.dettaglio = Formato.tipoEscursione(e.tipo) + " · " + Formato.dataEscursione(e.data);
        r.docente = s.isDocente();
        r.leader = s.isLeader();
        if (r.docente) {
            r.gruppo = "Area docente";
        } else {
            r.gruppo = s.gruppo_nome != null ? s.gruppo_nome : "Nessun gruppo";
            if (membri != null) r.gruppo += " · " + membri + " studenti";
        }
        StringBuilder discipline = new StringBuilder();
        for (AttivitaEntity a : repository.attivitaDi(e.id)) {
            if (discipline.length() > 0) discipline.append(" · ");
            discipline.append(Formato.disciplina(a.disciplina));
        }
        r.attivita = discipline.toString();
        r.versioneConfig = e.versione_pacchetto;
        r.specie = repository.quanteSpecie();
        r.contatti = repository.contatti(e.id).size();
        r.rientro = e.orario_rientro != null ? "Rientro previsto alle " + e.orario_rientro : "";
        riepilogo.postValue(r);
    }
}
