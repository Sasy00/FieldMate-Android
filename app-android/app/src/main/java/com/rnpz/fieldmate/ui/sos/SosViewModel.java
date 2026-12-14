package com.rnpz.fieldmate.ui.sos;

import android.app.Application;
import android.os.CountDownTimer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.servizi.SosManager;
import com.rnpz.fieldmate.ui.BaseViewModel;
import com.rnpz.fieldmate.ui.Evento;

import java.util.List;

/**
 * SOS (RF30, D5: SosViewModel). Dopo la pressione di 3 secondi sul pulsante parte un conto alla rovescia
 * di 5 secondi che si può annullare; poi si registra l'evento (che va al server con la coda di invio),
 * si mandano gli SMS ai docenti e si apre il telefono con il 112.
 * Il conto alla rovescia è nel ViewModel: continua anche se si ruota lo schermo.
 */
public class SosViewModel extends BaseViewModel {

    public static final int SECONDI = 5;

    public enum Fase {
        /** si sta controllando se un SOS è appena stato inviato */
        PREPARAZIONE,
        CONTO_ALLA_ROVESCIA,
        INVIO,
        INVIATO,
        /** un SOS è già partito meno di 2 minuti fa: non si ripetono gli SMS */
        GIA_INVIATO,
        ANNULLATO
    }

    private final MutableLiveData<Fase> fase = new MutableLiveData<>();
    private final MutableLiveData<Integer> secondi = new MutableLiveData<>(SECONDI);
    private final MutableLiveData<SosManager.Esito> esito = new MutableLiveData<>();
    private final MutableLiveData<Evento<Boolean>> chiama112 = new MutableLiveData<>();
    /** posizione GPS: osservarla tiene acceso il GPS durante l'SOS */
    public final LiveData<Posizione> posizione;
    /** numero di docenti in rubrica, che riceveranno l'SMS */
    public final LiveData<Integer> docenti;
    private CountDownTimer timer;

    public SosViewModel(@NonNull Application application) {
        super(application);
        posizione = app.posizioneProvider().richiediPosizione();
        LiveData<List<ContattoEmergenzaEntity>> contatti = perEscursione(id -> app.escursioneRepository().osservaContatti(id));
        docenti = Transformations.map(contatti, elenco -> {
            int n = 0;
            if (elenco != null) {
                for (ContattoEmergenzaEntity c : elenco) {
                    if (ContattoEmergenzaEntity.RUOLO_DOCENTE.equalsIgnoreCase(c.ruolo)) n++;
                }
            }
            return n;
        });
        avvia();
    }

    public LiveData<Fase> fase() {
        return fase;
    }

    public LiveData<Integer> secondi() {
        return secondi;
    }

    public LiveData<SosManager.Esito> esito() {
        return esito;
    }

    /** Evento: aprire il telefono con il 112 (una volta sola). */
    public LiveData<Evento<Boolean>> chiama112() {
        return chiama112;
    }

    private void avvia() {
        fase.setValue(Fase.PREPARAZIONE);
        app.suDatabase(() -> {
            long attesa = app.sosManager().attesaResidua();
            app.sulPrincipale(() -> {
                if (fase.getValue() != Fase.PREPARAZIONE) return; // annullato nel frattempo
                if (attesa > 0) fase.setValue(Fase.GIA_INVIATO);
                else iniziaContoAllaRovescia();
            });
        });
    }

    private void iniziaContoAllaRovescia() {
        fase.setValue(Fase.CONTO_ALLA_ROVESCIA);
        timer = new CountDownTimer(SECONDI * 1000L, 250) {
            @Override
            public void onTick(long millisecondiRimasti) {
                secondi.setValue((int) Math.ceil(millisecondiRimasti / 1000.0));
            }

            @Override
            public void onFinish() {
                secondi.setValue(0);
                invia();
            }
        }.start();
    }

    public void annulla() {
        if (timer != null) timer.cancel();
        fase.setValue(Fase.ANNULLATO);
    }

    private void invia() {
        fase.setValue(Fase.INVIO);
        Posizione p = posizione.getValue() != null ? posizione.getValue() : app.posizioneProvider().ultimaPosizione();
        app.suDatabase(() -> {
            SosManager.Esito risultato = app.sosManager().lancia(p);
            esito.postValue(risultato);
            fase.postValue(Fase.INVIATO);
            chiama112.postValue(new Evento<>(true));
        });
    }

    @Override
    protected void onCleared() {
        // uscendo dalla schermata durante il conto alla rovescia l'SOS non parte
        if (timer != null) timer.cancel();
    }
}
