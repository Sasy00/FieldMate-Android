package com.rnpz.fieldmate.ui.profilo;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;
import com.rnpz.fieldmate.servizi.SyncWorker;
import com.rnpz.fieldmate.ui.BaseViewModel;

/** Profilo dell'utente, stato della sincronizzazione e uscita (logout). */
public class ProfiloViewModel extends BaseViewModel {

    public final LiveData<Integer> daInviare;
    public final LiveData<StatoSyncEntity> statoSync;

    public ProfiloViewModel(@NonNull Application application) {
        super(application);
        daInviare = app.database().codaInvioDao().osservaQuanti();
        statoSync = perEscursione(id -> app.escursioneRepository().osservaStatoSync(id));
    }

    public void sincronizzaOra() {
        SyncWorker.sincronizzaOra(getApplication());
        mostra("Sincronizzazione avviata: partirà appena c'è rete");
    }

    /**
     * Esce: cancella dal telefono sessione, dati e foto. MainActivity vede sparire la sessione
     * e torna da sola alla schermata di accesso.
     */
    public void esci() {
        app.suDatabase(() -> app.sessioneRepository().esci());
    }
}
