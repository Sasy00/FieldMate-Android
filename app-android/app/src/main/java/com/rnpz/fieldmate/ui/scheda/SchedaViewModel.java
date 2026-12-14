package com.rnpz.fieldmate.ui.scheda;

import android.app.Application;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;
import com.rnpz.fieldmate.dominio.CampiScheda;
import com.rnpz.fieldmate.dominio.Configurazione;
import com.rnpz.fieldmate.dominio.Permessi;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.dominio.Validatore;
import com.rnpz.fieldmate.repository.RilevazioneRepository;
import com.rnpz.fieldmate.repository.SessioneRepository;
import com.rnpz.fieldmate.rete.ErroreServer;
import com.rnpz.fieldmate.servizi.Immagini;
import com.rnpz.fieldmate.ui.BaseViewModel;
import com.rnpz.fieldmate.ui.Evento;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Scheda di una rilevazione (D5, Figura 10: SchedaViewModel). Tiene insieme rilevazione, attività,
 * configurazione e permessi; controlla ogni valore con il Validatore prima di salvarlo (RF12, RF22)
 * e gestisce la consegna (RF26) e, per il docente, la revisione (RF28).
 */
public class SchedaViewModel extends BaseViewModel {

    /** Nome dell'argomento di navigazione con l'id della rilevazione (nav_graph.xml). */
    public static final String ARG_ID = "rilevazioneId";
    private static final String CHIAVE_FOTO = "fotoInCorso";

    /** Tutto quello che serve per disegnare la scheda, ricalcolato a ogni salvataggio. */
    public static class Vista {
        public RilevazioneCompleta completa;
        public AttivitaEntity attivita;
        public Configurazione configurazione;
        /** motivo della sola lettura, oppure null se l'utente può modificare */
        public String solaLettura;
        public List<String> mancanti;
        public boolean docente;
        public PuntoCampionamentoEntity punto;
    }

    public final String rilevazioneId;
    public final MediatorLiveData<Vista> vista = new MediatorLiveData<>();
    public final LiveData<List<PuntoCampionamentoEntity>> puntiCampionamento;
    /** posizione GPS: osservarla tiene acceso il GPS mentre la scheda è aperta */
    public final LiveData<Posizione> posizione;
    private final MutableLiveData<List<SpecieEntity>> catalogo = new MutableLiveData<>();
    private final MutableLiveData<Evento<Boolean>> chiudi = new MutableLiveData<>();

    private final RilevazioneRepository repository;
    private final SavedStateHandle stato;
    private final Validatore validatore = new Validatore();
    private final LiveData<RilevazioneCompleta> rilevazione;
    private final LiveData<List<AttivitaEntity>> attivita;
    /** configurazione già letta dal JSON, per non rileggerla a ogni salvataggio */
    private Configurazione configurazione;
    private int configurazioneDi = -1;

    public SchedaViewModel(@NonNull Application application, @NonNull SavedStateHandle stato) {
        super(application);
        this.stato = stato;
        repository = app.rilevazioneRepository();
        rilevazioneId = stato.get(ARG_ID);
        rilevazione = repository.osserva(rilevazioneId);
        attivita = perEscursione(id -> app.escursioneRepository().osservaAttivita(id));
        puntiCampionamento = perEscursione(id -> app.escursioneRepository().osservaPunti(id));
        posizione = app.posizioneProvider().richiediPosizione();

        vista.addSource(rilevazione, r -> ricalcola());
        vista.addSource(attivita, a -> ricalcola());
        vista.addSource(sessione, s -> ricalcola());
        vista.addSource(puntiCampionamento, p -> ricalcola());

        app.suDatabase(() -> catalogo.postValue(app.escursioneRepository().specie()));
    }

    public LiveData<List<SpecieEntity>> catalogo() {
        return catalogo;
    }

    /** Evento: la rilevazione non esiste più (per esempio è stata tolta dal server). */
    public LiveData<Evento<Boolean>> chiudi() {
        return chiudi;
    }

    /** Ricompone la Vista quando cambia una delle sue parti (sul thread principale: sono solo calcoli). */
    private void ricalcola() {
        RilevazioneCompleta c = rilevazione.getValue();
        List<AttivitaEntity> elenco = attivita.getValue();
        if (c == null) {
            // la LiveData della rilevazione emette null quando la riga viene cancellata
            if (vista.getValue() != null) chiudi.setValue(new Evento<>(true));
            return;
        }
        if (elenco == null) return;
        AttivitaEntity a = null;
        for (AttivitaEntity x : elenco) {
            if (x.id == c.rilevazione.attivita_id) a = x;
        }
        if (a == null) return;
        if (configurazioneDi != a.id) {
            configurazione = Configurazione.da(a.campi);
            configurazioneDi = a.id;
        }
        SessioneEntity s = sessione.getValue();
        Vista v = new Vista();
        v.completa = c;
        v.attivita = a;
        v.configurazione = configurazione;
        v.solaLettura = Permessi.motivoSolaLettura(c.rilevazione, s);
        v.mancanti = validatore.campiMancanti(c, configurazione);
        v.docente = s != null && s.isDocente();
        List<PuntoCampionamentoEntity> punti = puntiCampionamento.getValue();
        if (punti != null && c.rilevazione.punto_id != null) {
            for (PuntoCampionamentoEntity p : punti) {
                if (p.id == c.rilevazione.punto_id) v.punto = p;
            }
        }
        vista.setValue(v);
    }

    private boolean modificabile() {
        Vista v = vista.getValue();
        return v != null && v.solaLettura == null;
    }

    // ---------------------------------------------------------------- campi e misure

    /**
     * Controlla e salva un campo della scheda di geologia o botanica.
     *
     * @return il messaggio di errore da mostrare sotto il campo, oppure null se il valore va bene
     */
    public String salvaCampo(String codice, String testo) {
        Vista v = vista.getValue();
        if (v == null || v.solaLettura != null) return null;
        Configurazione.Campo campo = v.configurazione.campo(codice);
        if (campo == null) return null;
        Validatore.Esito esito = validatore.valida(codice, testo, v.configurazione);
        if (!esito.salvabile()) return validatore.messaggio(esito, campo.dominio, null);
        if (uguale(CampiScheda.leggi(v.completa, codice), testo, campo)) return null; // niente da salvare
        esegui(() -> repository.salvaCampo(rilevazioneId, codice, testo));
        return null;
    }

    /** true se il testo scritto equivale al valore già salvato (così non si accoda una modifica inutile). */
    private static boolean uguale(Object salvato, String testo, Configurazione.Campo campo) {
        if (Configurazione.Campo.NUMERO.equals(campo.tipo)) {
            Double a = Validatore.numero(salvato);
            Double b = Validatore.numero(testo);
            return Objects.equals(a, b);
        }
        String a = salvato == null ? "" : salvato.toString().trim();
        String b = testo == null ? "" : testo.trim();
        return a.equals(b);
    }

    /** Esito del controllo di una misura di chimica. */
    public static class EsitoMisura {
        /** messaggio sotto il valore, oppure null */
        public String errore;
        /** true se il valore è fuori dall'intervallo operativo: va mostrata la nota */
        public boolean serveNota;
    }

    /**
     * Controlla e salva la misura di un parametro di chimica (RF22). Un valore impossibile non si salva;
     * uno fuori dall'intervallo operativo si salva solo insieme a una nota. Con il valore vuoto la misura si toglie.
     */
    public EsitoMisura salvaMisura(String codice, String testoValore, String nota) {
        EsitoMisura risultato = new EsitoMisura();
        Vista v = vista.getValue();
        if (v == null || v.solaLettura != null) return risultato;
        Configurazione.Parametro p = v.configurazione.parametro(codice);
        if (p == null) return risultato;
        Validatore.Esito esito = validatore.valida(codice, testoValore, v.configurazione);
        risultato.serveNota = esito == Validatore.Esito.FUORI_RANGE;
        if (esito == Validatore.Esito.NON_NUMERICO || esito == Validatore.Esito.FUORI_DOMINIO) {
            risultato.errore = validatore.messaggio(esito, p.dominio, p.operativo);
            return risultato;
        }
        if (risultato.serveNota && Validatore.vuoto(nota)) {
            risultato.errore = validatore.messaggio(esito, p.dominio, p.operativo);
            return risultato; // si salva quando arriva la nota
        }
        Double valore = Validatore.numero(testoValore);
        MisuraChimicaEntity attuale = v.completa.misura(codice);
        String notaPulita = Validatore.vuoto(nota) ? null : nota.trim();
        boolean invariata = attuale == null ? valore == null
                : valore != null && attuale.valore == valore && Objects.equals(attuale.nota, notaPulita);
        if (!invariata) {
            boolean fuori = risultato.serveNota;
            esegui(() -> repository.salvaMisura(rilevazioneId, p, valore, notaPulita, fuori));
        }
        return risultato;
    }

    // ---------------------------------------------------------------- posizione e punto

    /** Sostituisce la posizione della rilevazione con quella GPS attuale. */
    public void usaPosizioneAttuale() {
        Posizione p = posizione.getValue();
        if (p == null) p = app.posizioneProvider().ultimaPosizione();
        if (p == null) {
            mostra("Posizione GPS non ancora disponibile: attendi qualche secondo all'aperto");
            return;
        }
        Posizione scelta = p;
        esegui(() -> repository.impostaPunto(rilevazioneId, scelta));
        if (scelta.imprecisa()) mostra("Posizione salvata, ma poco precisa (± " + Math.round(scelta.accuratezza) + " m)");
    }

    public void impostaPuntoCampionamento(PuntoCampionamentoEntity punto) {
        Vista v = vista.getValue();
        if (v == null || Objects.equals(v.completa.rilevazione.punto_id, punto.id)) return;
        esegui(() -> repository.impostaPuntoCampionamento(rilevazioneId, punto.id));
    }

    // ---------------------------------------------------------------- giaciture e specie

    /** Messaggi di errore dei due campi della giacitura (null = valore corretto). */
    public static class EsitoGiacitura {
        public String direzione;
        public String inclinazione;

        public boolean valida() {
            return direzione == null && inclinazione == null;
        }
    }

    /** Controlla (direzione 0–360°, inclinazione 0–90°) e aggiunge una giacitura. */
    public EsitoGiacitura aggiungiGiacitura(String tipo, String direzione, String inclinazione) {
        EsitoGiacitura esito = new EsitoGiacitura();
        esito.direzione = erroreIntervallo(direzione, 0, 360);
        esito.inclinazione = erroreIntervallo(inclinazione, 0, 90);
        Vista v = vista.getValue();
        if (!esito.valida() || v == null || v.solaLettura != null) return esito;
        // una cifra decimale, come nel database del server
        double dir = arrotonda(Validatore.numero(direzione));
        double incl = arrotonda(Validatore.numero(inclinazione));
        String convenzione = v.configurazione.convenzione;
        esegui(() -> repository.aggiungiGiacitura(rilevazioneId, Validatore.vuoto(tipo) ? null : tipo, dir, incl, convenzione));
        return esito;
    }

    private String erroreIntervallo(String testo, double min, double max) {
        Validatore.Esito e = validatore.validaIntervallo(testo, min, max);
        if (e == Validatore.Esito.VUOTO) return "Valore obbligatorio";
        if (e == Validatore.Esito.NON_NUMERICO) return "Serve un numero";
        if (e == Validatore.Esito.FUORI_DOMINIO) return "Ammesso da " + (int) min + " a " + (int) max + "°";
        return null;
    }

    private static double arrotonda(double n) {
        return Math.round(n * 10) / 10.0;
    }

    public void eliminaGiacitura(String giacituraId) {
        if (modificabile()) esegui(() -> repository.eliminaGiacitura(rilevazioneId, giacituraId));
    }

    public void aggiungiSpecie(SpecieEntity specie, String abbondanza) {
        if (!modificabile()) return;
        esegui(() -> {
            if (!repository.aggiungiSpecie(rilevazioneId, specie.id, abbondanza)) {
                mostra(specie.nome_accettato + " è già nell'elenco");
            }
        });
    }

    public void eliminaSpecie(String osservazioneId) {
        if (modificabile()) esegui(() -> repository.eliminaSpecie(rilevazioneId, osservazioneId));
    }

    // ---------------------------------------------------------------- foto

    /**
     * Prepara il file in cui la fotocamera salverà la foto (cartella privata dell'app).
     * Il percorso resta nel SavedStateHandle: sopravvive anche se Android chiude l'app mentre la fotocamera è aperta.
     */
    public File nuovoFileFoto() {
        File cartella = SessioneRepository.cartellaFoto(getApplication());
        if (!cartella.exists() && !cartella.mkdirs()) return null;
        File file = new File(cartella, UUID.randomUUID() + ".jpg");
        stato.set(CHIAVE_FOTO, file.getAbsolutePath());
        return file;
    }

    /** La fotocamera ha finito: se la foto c'è, si riduce e si salva con la nota. */
    public void fotoScattata(boolean riuscita, String nota) {
        String percorso = stato.get(CHIAVE_FOTO);
        stato.remove(CHIAVE_FOTO);
        if (percorso == null) return;
        File file = new File(percorso);
        if (!riuscita || !file.exists() || file.length() == 0) {
            //noinspection ResultOfMethodCallIgnored
            file.delete(); // foto annullata: niente file vuoti nella cartella
            return;
        }
        Posizione dove = posizione.getValue() != null ? posizione.getValue() : app.posizioneProvider().ultimaPosizione();
        esegui(() -> {
            try {
                Immagini.riduci(file); // massimo 1600 px: meno spazio e invio più veloce
            } catch (IOException e) {
                // si tiene la foto originale
            }
            repository.aggiungiFoto(rilevazioneId, file, nota, dove);
        });
    }

    /** true se c'è una foto scattata in attesa della nota. */
    public boolean fotoInAttesa() {
        return stato.get(CHIAVE_FOTO) != null;
    }

    // ---------------------------------------------------------------- consegna (leader)

    public void consegna() {
        Vista v = vista.getValue();
        if (v == null || v.solaLettura != null) return;
        Configurazione config = v.configurazione;
        esegui(() -> {
            List<String> mancanti = repository.consegna(rilevazioneId, config);
            if (mancanti.isEmpty()) mostra("Consegnata: sarà inviata al docente appena c'è rete");
            else mostra("Mancano ancora: " + TextUtils.join(", ", mancanti));
        });
    }

    // ---------------------------------------------------------------- revisione (docente, serve la rete)

    public void restituisci(String commento) {
        revisione(true, commento);
    }

    public void pubblica() {
        revisione(false, null);
    }

    private void revisione(boolean restituisci, String commento) {
        SessioneEntity s = sessione.getValue();
        if (s == null || s.escursione_id == null) return;
        int escursioneId = s.escursione_id;
        app.inRete(() -> {
            try {
                if (restituisci) app.docenteRepository().restituisci(escursioneId, rilevazioneId, commento);
                else app.docenteRepository().pubblica(escursioneId, rilevazioneId);
                mostra(restituisci ? "Restituita al gruppo con il commento" : "Pubblicata nel dataset dell'escursione");
            } catch (ErroreServer e) {
                mostra(e.getMessage());
            } catch (IOException e) {
                mostra("Serve la rete per rivedere le rilevazioni");
            }
        });
    }

    // ---------------------------------------------------------------- utilità

    /**
     * Esegue un salvataggio sul thread del database. Le operazioni vanno in fila in ordine:
     * così la consegna parte sempre dopo il salvataggio dell'ultimo campo modificato.
     */
    private void esegui(Runnable operazione) {
        app.suDatabase(() -> {
            try {
                operazione.run();
            } catch (IllegalStateException e) {
                mostra(e.getMessage()); // per esempio: «Scrive e consegna solo il leader del gruppo»
            } catch (RuntimeException e) {
                mostra("Salvataggio non riuscito: " + e.getMessage());
            }
        });
    }
}
