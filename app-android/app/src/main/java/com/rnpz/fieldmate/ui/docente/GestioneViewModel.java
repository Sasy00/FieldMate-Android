package com.rnpz.fieldmate.ui.docente;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Evento;

/** Un'escursione vista dal docente che la gestisce: dati, gruppi ed eliminazione (RF03, RF04). */
public class GestioneViewModel extends GestioneBaseViewModel {

    private final MutableLiveData<Messaggi.DettaglioEscursione> dettaglio = new MutableLiveData<>();
    /** escursione eliminata: true se sul telefono ne resta una scaricata */
    private final MutableLiveData<Evento<Boolean>> eliminata = new MutableLiveData<>();

    public GestioneViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Messaggi.DettaglioEscursione> dettaglio() {
        return dettaglio;
    }

    public LiveData<Evento<Boolean>> eliminata() {
        return eliminata;
    }

    /** Da chiamare ogni volta che si apre la schermata: al ritorno da una modifica i dati sono cambiati. */
    public void carica(int escursioneId) {
        chiama(() -> dettaglio.postValue(app.docenteRepository().dettaglio(escursioneId)));
    }

    public void elimina(int escursioneId) {
        chiama(() -> {
            app.docenteRepository().eliminaEscursione(escursioneId);
            app.escursioneRepository().dimentica(escursioneId);
            SessioneEntity s = app.sessioneRepository().sessione();
            eliminata.postValue(new Evento<>(s != null && s.escursione_id != null));
        });
    }
}
