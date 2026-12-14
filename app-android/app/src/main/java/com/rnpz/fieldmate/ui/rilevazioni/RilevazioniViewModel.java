package com.rnpz.fieldmate.ui.rilevazioni;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;
import com.rnpz.fieldmate.servizi.SyncWorker;
import com.rnpz.fieldmate.ui.BaseViewModel;

import java.util.List;

/** Elenco delle rilevazioni e stato della sincronizzazione (RF27). */
public class RilevazioniViewModel extends BaseViewModel {

    public final LiveData<List<RilevazioneRiga>> elenco;
    public final LiveData<Integer> daInviare;
    public final LiveData<StatoSyncEntity> statoSync;

    public RilevazioniViewModel(@NonNull Application application) {
        super(application);
        elenco = perEscursione(id -> app.rilevazioneRepository().osservaElenco(id));
        statoSync = perEscursione(id -> app.escursioneRepository().osservaStatoSync(id));
        daInviare = app.database().codaInvioDao().osservaQuanti();
    }

    public void sincronizzaOra() {
        SyncWorker.sincronizzaOra(getApplication());
        mostra("Sincronizzazione avviata: partirà appena c'è rete");
    }
}
