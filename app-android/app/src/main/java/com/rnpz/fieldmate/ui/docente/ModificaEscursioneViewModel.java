package com.rnpz.fieldmate.ui.docente;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Evento;

import java.util.ArrayList;
import java.util.List;

/**
 * Creazione e modifica di un'escursione (UC03 del D3). I dati che il docente sta scrivendo stanno qui,
 * non nel Fragment: così non si perdono ruotando lo schermo.
 */
public class ModificaEscursioneViewModel extends GestioneBaseViewModel {

    private final MutableLiveData<Messaggi.DatiEscursione> dati = new MutableLiveData<>();
    private final MutableLiveData<Evento<Integer>> salvata = new MutableLiveData<>();
    /** gli altri docenti, da assegnare all'escursione insieme a chi la sta salvando */
    private List<Messaggi.Utente> colleghi = new ArrayList<>();

    public ModificaEscursioneViewModel(@NonNull Application application) {
        super(application);
    }

    /** I dati da modificare: il Fragment li mostra e li aggiorna a ogni scelta. */
    public LiveData<Messaggi.DatiEscursione> dati() {
        return dati;
    }

    /** Escursione salvata, con il suo id. */
    public LiveData<Evento<Integer>> salvata() {
        return salvata;
    }

    public List<Messaggi.Utente> colleghi() {
        return colleghi;
    }

    /** Prepara la schermata: vuota per un'escursione nuova (id 0), altrimenti con i dati attuali. */
    public void apri(int escursioneId) {
        if (dati.getValue() != null) return; // schermo ruotato: i dati ci sono già
        chiama(() -> {
            SessioneEntity s = app.sessioneRepository().sessione();
            Messaggi.DatiEscursione d = new Messaggi.DatiEscursione();
            List<String> assegnati = new ArrayList<>();
            if (escursioneId != 0) {
                Messaggi.DettaglioEscursione attuale = app.docenteRepository().dettaglio(escursioneId);
                assegnati = attuale.docenti;
                d.nome = attuale.nome;
                d.tipo = attuale.tipo;
                d.data = attuale.data;
                d.orario_rientro = attuale.orario_rientro;
                d.discipline.addAll(attuale.discipline);
            }
            List<Messaggi.Utente> altri = new ArrayList<>();
            for (Messaggi.Utente u : app.docenteRepository().utenti("docente")) {
                if (s != null && u.id.equals(s.utente_id)) continue; // chi salva è sempre assegnato
                altri.add(u);
                if (assegnati.contains(u.id)) d.docenti.add(u.id);
            }
            colleghi = altri;
            dati.postValue(d);
        });
    }

    public void salva(int escursioneId) {
        if (dati.getValue() == null) return;
        Messaggi.DatiEscursione d = dati.getValue().copia();
        chiama(() -> {
            int id = app.docenteRepository().salvaEscursione(escursioneId, d);
            app.escursioneRepository().aggiornaSeScaricata(id);
            salvata.postValue(new Evento<>(id));
        });
    }
}
