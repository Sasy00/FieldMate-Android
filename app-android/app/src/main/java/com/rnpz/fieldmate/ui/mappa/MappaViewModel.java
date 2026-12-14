package com.rnpz.fieldmate.ui.mappa;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dominio.Configurazione;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.ui.BaseViewModel;
import com.rnpz.fieldmate.ui.Evento;
import com.rnpz.fieldmate.ui.Formato;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Mappa (RF06–RF08): posizione GPS, segnaposto e registrazione di un nuovo punto. */
public class MappaViewModel extends BaseViewModel {

    /** posizione GPS aggiornata ogni 2 secondi (D5: posizione) */
    public final LiveData<Posizione> posizione;
    /** segnaposto da disegnare (D5: punti) */
    public final MediatorLiveData<List<PuntoMappa>> punti = new MediatorLiveData<>();
    public final LiveData<List<AttivitaEntity>> attivita;
    public final LiveData<List<PuntoCampionamentoEntity>> puntiCampionamento;
    public final LiveData<Integer> daInviare;

    private final LiveData<List<RilevazioneRiga>> rilevazioni;
    /** id della rilevazione appena creata, da aprire */
    private final MutableLiveData<Evento<String>> apri = new MutableLiveData<>();
    /** titolo e testo della finestra «misure del punto» */
    private final MutableLiveData<Evento<String[]>> misureDelPunto = new MutableLiveData<>();

    public MappaViewModel(@NonNull Application application) {
        super(application);
        posizione = app.posizioneProvider().richiediPosizione();
        attivita = perEscursione(id -> app.escursioneRepository().osservaAttivita(id));
        puntiCampionamento = perEscursione(id -> app.escursioneRepository().osservaPunti(id));
        rilevazioni = perEscursione(id -> app.rilevazioneRepository().osservaElenco(id));
        daInviare = app.database().codaInvioDao().osservaQuanti();

        punti.addSource(puntiCampionamento, p -> componiPunti());
        punti.addSource(rilevazioni, r -> componiPunti());
        punti.addSource(sessione, s -> componiPunti());
    }

    public LiveData<Evento<String>> apri() {
        return apri;
    }

    public LiveData<Evento<String[]>> misureDelPunto() {
        return misureDelPunto;
    }

    /** Unisce punti di campionamento e rilevazioni con posizione in un solo elenco di segnaposto. */
    private void componiPunti() {
        List<PuntoMappa> elenco = new ArrayList<>();
        SessioneEntity s = sessione.getValue();
        List<PuntoCampionamentoEntity> pc = puntiCampionamento.getValue();
        if (pc != null) {
            for (PuntoCampionamentoEntity p : pc) {
                elenco.add(PuntoMappa.punto(p.id, p.codice, p.descrizione, p.lat, p.lon));
            }
        }
        List<RilevazioneRiga> righe = rilevazioni.getValue();
        if (righe != null) {
            for (RilevazioneRiga riga : righe) {
                RilevazioneEntity r = riga.rilevazione;
                if (r.lat == null || r.lon == null) continue;
                boolean altro = s == null || s.gruppo_id == null || r.gruppo_id != s.gruppo_id;
                String etichetta = Formato.disciplina(riga.disciplina) + " · " + r.gruppo_nome;
                String descrizione = r.solo_posizione == 1 ? "già rilevato (solo posizione)" : Formato.stato(r.stato);
                elenco.add(PuntoMappa.rilevazione(r.id, etichetta, descrizione, riga.disciplina, r.lat, r.lon,
                        altro, r.solo_posizione == 1));
            }
        }
        punti.setValue(elenco);
    }

    /**
     * Registra un nuovo punto: crea la rilevazione in bozza e poi la apre (D5: registraPunto).
     *
     * @param puntoId punto di campionamento per la chimica, altrimenti null
     */
    public void registraPunto(AttivitaEntity attivita, Posizione posizione, Integer puntoId) {
        app.suDatabase(() -> {
            try {
                String id = app.rilevazioneRepository().crea(attivita.id, posizione, puntoId);
                apri.postValue(new Evento<>(id));
            } catch (IllegalStateException e) {
                mostra(e.getMessage());
            }
        });
    }

    /** Prepara il testo con le misure fatte in un punto da tutti i gruppi visibili (RF08). */
    public void chiediMisureDelPunto(PuntoMappa punto) {
        SessioneEntity s = sessione.getValue();
        if (s == null || s.escursione_id == null || punto.puntoId == null) return;
        int escursioneId = s.escursione_id;
        app.suDatabase(() -> {
            List<RilevazioneCompleta> elenco = app.rilevazioneRepository().rilevazioniDelPunto(escursioneId, punto.puntoId);
            StringBuilder testo = new StringBuilder();
            if (punto.descrizione != null) testo.append(punto.descrizione).append("\n\n");
            if (elenco.isEmpty()) testo.append("Nessuna misura ancora disponibile in questo punto.");
            for (RilevazioneCompleta c : elenco) {
                Configurazione config = configurazioneDi(c.rilevazione.attivita_id);
                testo.append(c.rilevazione.gruppo_nome).append(" · ").append(Formato.dataOra(c.rilevazione.creata_il))
                        .append(" · ").append(Formato.stato(c.rilevazione.stato).toLowerCase(Locale.ITALY)).append('\n');
                for (MisuraChimicaEntity m : c.misure) {
                    Configurazione.Parametro p = config.parametro(m.parametro);
                    String nome = p != null ? p.etichetta : m.parametro;
                    testo.append("   ").append(nome).append(": ").append(Formato.numero(m.valore)).append(' ')
                            .append(m.unita);
                    if (MisuraChimicaEntity.FUORI_RANGE.equals(m.flag_qualita)) testo.append(" (fuori intervallo)");
                    testo.append('\n');
                }
                testo.append('\n');
            }
            misureDelPunto.postValue(new Evento<>(new String[]{punto.etichetta + " · misure del punto", testo.toString().trim()}));
        });
    }

    private Configurazione configurazioneDi(int attivitaId) {
        AttivitaEntity a = app.escursioneRepository().attivita(attivitaId);
        return a != null ? Configurazione.da(a.campi) : new Configurazione();
    }

    /** Il permesso di posizione è stato appena concesso: si accende il GPS. */
    public void permessoPosizioneConcesso() {
        app.posizioneProvider().permessoAppenaConcesso();
    }
}
