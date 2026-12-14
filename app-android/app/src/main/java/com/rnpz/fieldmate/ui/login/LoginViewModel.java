package com.rnpz.fieldmate.ui.login;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.ui.BaseViewModel;

import java.io.IOException;

/** Accesso con email e password (RF01). Dopo l'accesso è MainActivity a portare alla schermata giusta. */
public class LoginViewModel extends BaseViewModel {

    private final MutableLiveData<Boolean> inCorso = new MutableLiveData<>(false);
    private final MutableLiveData<String> errore = new MutableLiveData<>();

    public LoginViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Boolean> inCorso() {
        return inCorso;
    }

    public LiveData<String> errore() {
        return errore;
    }

    public void accedi(String email, String password) {
        if (email.trim().isEmpty() || password.isEmpty()) {
            errore.setValue("Inserisci email e password");
            return;
        }
        if (Boolean.TRUE.equals(inCorso.getValue())) return;
        inCorso.setValue(true);
        errore.setValue(null);
        app.inRete(() -> {
            try {
                app.sessioneRepository().accedi(email.trim(), password);
            } catch (ErroreServer e) {
                errore.postValue(e.getMessage()); // credenziali errate, account bloccato...
            } catch (IOException e) {
                Log.w("FieldMate", "Accesso: server non raggiungibile", e);
                errore.postValue("Server non raggiungibile: per il primo accesso serve la rete");
            } catch (RuntimeException e) {
                Log.e("FieldMate", "Accesso non riuscito", e);
                errore.postValue("Accesso non riuscito: riprova");
            } finally {
                inCorso.postValue(false);
            }
        });
    }
}
