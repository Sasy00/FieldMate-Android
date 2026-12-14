package com.rnpz.fieldmate.ui.rubrica;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.ui.BaseViewModel;

import java.util.List;

/** Rubrica di emergenza (RF31): è nel pacchetto offline, quindi funziona anche senza rete. */
public class RubricaViewModel extends BaseViewModel {

    public final LiveData<List<ContattoEmergenzaEntity>> contatti;

    public RubricaViewModel(@NonNull Application application) {
        super(application);
        contatti = perEscursione(id -> app.escursioneRepository().osservaContatti(id));
    }
}
