package com.rnpz.fieldmate.ui.docente;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.BaseViewModel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Area docente minima (RF28): avanzamento dei gruppi (dal server) e rilevazioni consegnate da rivedere
 * (dal database del telefono, riempito dalla sincronizzazione).
 */
public class AvanzamentoViewModel extends BaseViewModel {

    private final MutableLiveData<List<Messaggi.AvanzamentoGruppo>> gruppi = new MutableLiveData<>();
    private final MutableLiveData<Boolean> caricamento = new MutableLiveData<>(false);
    private final MutableLiveData<String> errore = new MutableLiveData<>();
    /** rilevazioni nello stato «consegnata»: il docente le pubblica o le restituisce */
    public final LiveData<List<RilevazioneRiga>> daRivedere;

    public AvanzamentoViewModel(@NonNull Application application) {
        super(application);
        LiveData<List<RilevazioneRiga>> tutte = perEscursione(id -> app.rilevazioneRepository().osservaElenco(id));
        daRivedere = Transformations.map(tutte, elenco -> {
            List<RilevazioneRiga> consegnate = new ArrayList<>();
            if (elenco != null) {
                for (RilevazioneRiga r : elenco) {
                    if (RilevazioneEntity.CONSEGNATA.equals(r.rilevazione.stato)) consegnate.add(r);
                }
            }
            return consegnate;
        });
        aggiorna();
    }

    public LiveData<List<Messaggi.AvanzamentoGruppo>> gruppi() {
        return gruppi;
    }

    public LiveData<Boolean> caricamento() {
        return caricamento;
    }

    public LiveData<String> errore() {
        return errore;
    }

    /** Chiede al server l'avanzamento e scarica le rilevazioni nuove (serve la rete). */
    public void aggiorna() {
        caricamento.setValue(true);
        errore.setValue(null);
        app.inRete(() -> {
            try {
                SessioneEntity s = app.sessioneRepository().sessione();
                if (s == null || s.escursione_id == null) return;
                gruppi.postValue(app.docenteRepository().avanzamento(s.escursione_id));
                app.syncRepository().riceviAggiornamenti(s.escursione_id);
            } catch (ErroreServer e) {
                errore.postValue(e.getMessage());
            } catch (IOException e) {
                errore.postValue("Senza rete: i dati mostrati sono quelli dell'ultima sincronizzazione");
            } finally {
                caricamento.postValue(false);
            }
        });
    }
}
