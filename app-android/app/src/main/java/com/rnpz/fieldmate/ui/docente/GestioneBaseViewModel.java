package com.rnpz.fieldmate.ui.docente;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.ui.BaseViewModel;

import java.io.IOException;

/**
 * Base dei ViewModel con cui il docente gestisce escursioni e gruppi: ogni operazione è una chiamata al server,
 * con la barra di caricamento mentre è in corso e un messaggio se non riesce.
 */
public abstract class GestioneBaseViewModel extends BaseViewModel {

    /** Operazione che usa la rete. */
    protected interface Chiamata {
        void esegui() throws IOException, ErroreServer;
    }

    private final MutableLiveData<Boolean> caricamento = new MutableLiveData<>(false);
    private final MutableLiveData<String> errore = new MutableLiveData<>();

    protected GestioneBaseViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Boolean> caricamento() {
        return caricamento;
    }

    public LiveData<String> errore() {
        return errore;
    }

    /** Esegue la chiamata fuori dal thread principale, una alla volta: un doppio tocco su «Salva» non salva due volte. */
    protected void chiama(Chiamata chiamata) {
        if (Boolean.TRUE.equals(caricamento.getValue())) return;
        caricamento.setValue(true);
        errore.setValue(null);
        app.inRete(() -> {
            try {
                chiamata.esegui();
            } catch (ErroreServer e) {
                errore.postValue(e.getMessage()); // permessi, regole dei gruppi, dati non validi...
            } catch (IOException e) {
                errore.postValue("Server non raggiungibile: per gestire escursioni e gruppi serve la rete");
            } finally {
                caricamento.postValue(false);
            }
        });
    }
}
