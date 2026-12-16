package com.rnpz.fieldmate.ui.docente;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Evento;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Composizione di un gruppo (UC02 del D3): nome, studenti e leader. Come per l'escursione, i dati che il
 * docente sta scegliendo stanno qui e non si perdono ruotando lo schermo.
 */
public class ModificaGruppoViewModel extends GestioneBaseViewModel {

    /** D5: un gruppo ha da 1 a 7 studenti (lo controlla anche il server) */
    public static final int MAX_STUDENTI = 7;

    private final MutableLiveData<Messaggi.DatiGruppo> dati = new MutableLiveData<>();
    private final MutableLiveData<Evento<Boolean>> chiudi = new MutableLiveData<>();
    /** studenti che si possono scegliere: quelli del gruppo e quelli senza gruppo */
    private List<Messaggi.Utente> disponibili = new ArrayList<>();

    public ModificaGruppoViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Messaggi.DatiGruppo> dati() {
        return dati;
    }

    /** Gruppo salvato o eliminato: la schermata si chiude. */
    public LiveData<Evento<Boolean>> chiudi() {
        return chiudi;
    }

    public List<Messaggi.Utente> disponibili() {
        return disponibili;
    }

    /** Prepara la schermata: vuota per un gruppo nuovo (id 0), altrimenti con nome, studenti e leader attuali. */
    public void apri(int escursioneId, int gruppoId) {
        if (dati.getValue() != null) return; // schermo ruotato: i dati ci sono già
        chiama(() -> {
            Messaggi.DatiGruppo d = new Messaggi.DatiGruppo();
            Set<String> nelGruppo = new HashSet<>();
            Set<String> occupati = new HashSet<>(); // studenti già in un altro gruppo dell'escursione
            for (Messaggi.GruppoConStudenti g : app.docenteRepository().dettaglio(escursioneId).gruppi) {
                for (Messaggi.Utente u : g.studenti) {
                    if (g.id == gruppoId) nelGruppo.add(u.id);
                    else occupati.add(u.id);
                }
                if (g.id == gruppoId) {
                    d.nome = g.nome;
                    d.leader_id = g.leader_id;
                }
            }
            List<Messaggi.Utente> liberi = new ArrayList<>();
            for (Messaggi.Utente u : app.docenteRepository().utenti("studente")) {
                if (occupati.contains(u.id)) continue;
                liberi.add(u);
                if (nelGruppo.contains(u.id)) d.studenti.add(u.id);
            }
            disponibili = liberi;
            dati.postValue(d);
        });
    }

    /** Nuova scelta degli studenti: se il leader non c'è più bisogna sceglierne un altro. */
    public void scegliStudenti(List<String> studenti) {
        Messaggi.DatiGruppo d = dati.getValue();
        if (d == null) return;
        d.studenti = studenti;
        if (!studenti.contains(d.leader_id)) d.leader_id = null;
        dati.setValue(d);
    }

    public void salva(int escursioneId, int gruppoId) {
        if (dati.getValue() == null) return;
        Messaggi.DatiGruppo d = dati.getValue().copia();
        chiama(() -> {
            app.docenteRepository().salvaGruppo(escursioneId, gruppoId, d);
            chiudi.postValue(new Evento<>(true));
        });
    }

    public void elimina(int gruppoId) {
        chiama(() -> {
            app.docenteRepository().eliminaGruppo(gruppoId);
            chiudi.postValue(new Evento<>(true));
        });
    }
}
