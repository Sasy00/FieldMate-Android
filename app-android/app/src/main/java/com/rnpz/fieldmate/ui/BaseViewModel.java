package com.rnpz.fieldmate.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.rnpz.fieldmate.FieldMateApp;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;

import java.util.function.Function;

/**
 * Base dei ViewModel di FieldMate: accesso ai repository e all'utente collegato.
 * I ViewModel non toccano mai le View: espongono LiveData che i Fragment osservano (MVVM, D5 Sezione 3.3).
 */
public abstract class BaseViewModel extends AndroidViewModel {

    protected final FieldMateApp app;
    /** l'utente collegato, con escursione e gruppo */
    public final LiveData<SessioneEntity> sessione;
    /** messaggi brevi da mostrare all'utente (Snackbar) */
    protected final MutableLiveData<Evento<String>> messaggio = new MutableLiveData<>();

    protected BaseViewModel(@NonNull Application application) {
        super(application);
        app = (FieldMateApp) application;
        sessione = app.sessioneRepository().osserva();
    }

    private LiveData<EscursioneEntity> escursione;
    private LiveData<String> sottotitolo;

    /** L'escursione scaricata sul telefono. */
    public LiveData<EscursioneEntity> escursione() {
        if (escursione == null) escursione = perEscursione(id -> app.escursioneRepository().osservaEscursione(id));
        return escursione;
    }

    /** «Passo Rolle – prova · G1»: escursione e gruppo, per il sottotitolo delle barre in cima. */
    public LiveData<String> sottotitolo() {
        if (sottotitolo == null) {
            sottotitolo = Transformations.map(escursione(), e -> {
                if (e == null) return "";
                SessioneEntity s = sessione.getValue();
                return s != null && s.gruppo_nome != null ? e.nome + " · " + s.gruppo_nome : e.nome;
            });
        }
        return sottotitolo;
    }

    public LiveData<Evento<String>> messaggio() {
        return messaggio;
    }

    protected void mostra(String testo) {
        messaggio.postValue(new Evento<>(testo));
    }

    /**
     * Dati che dipendono dall'escursione scaricata: si ricalcolano quando cambia la sessione.
     * Esempio: perEscursione(id -> repository.osservaContatti(id)).
     */
    protected <T> LiveData<T> perEscursione(Function<Integer, LiveData<T>> sorgente) {
        return Transformations.switchMap(sessione, s -> s == null || s.escursione_id == null
                ? new MutableLiveData<T>()
                : sorgente.apply(s.escursione_id));
    }
}
