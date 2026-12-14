package com.rnpz.fieldmate.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.dao.CodaInvioDao;
import com.rnpz.fieldmate.dati.dao.RilevazioneDao;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.CodaInvioEntity;
import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dominio.CampiScheda;
import com.rnpz.fieldmate.dominio.Configurazione;
import com.rnpz.fieldmate.dominio.Permessi;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.dominio.Validatore;
import com.rnpz.fieldmate.servizi.SyncWorker;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Rilevazioni sul telefono (D5, Figura 10). Ogni salvataggio va subito nel database locale
 * (offline-first, RF12) e mette la rilevazione nella coda di invio: la sincronizzazione parte da sola
 * quando c'è rete. Ogni scrittura è una transazione e verifica che l'utente sia il leader (CR-01).
 * I metodi vanno chiamati fuori dal thread principale (i ViewModel usano l'esecutore di FieldMateApp).
 */
public class RilevazioneRepository {

    private final Context context;
    private final FieldMateDatabase database;
    private final RilevazioneDao dao;
    private final CodaInvioDao coda;
    private final SessioneRepository sessione;

    public RilevazioneRepository(Context context, FieldMateDatabase database, SessioneRepository sessione) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.dao = database.rilevazioneDao();
        this.coda = database.codaInvioDao();
        this.sessione = sessione;
    }

    // ---------------------------------------------------------------- letture

    /** La rilevazione completa, aggiornata a ogni salvataggio. */
    public LiveData<RilevazioneCompleta> osserva(String id) {
        return dao.osservaCompleta(id);
    }

    public LiveData<List<RilevazioneRiga>> osservaElenco(int escursioneId) {
        return dao.osservaElenco(escursioneId);
    }

    public List<RilevazioneCompleta> rilevazioniDelPunto(int escursioneId, int puntoId) {
        return dao.rilevazioniDelPunto(escursioneId, puntoId);
    }

    // ---------------------------------------------------------------- creazione

    /**
     * Crea una nuova rilevazione in bozza per l'attività, nella posizione indicata (RF06, RF07).
     * Per geologia e botanica crea subito anche la scheda vuota.
     *
     * @param puntoId punto di campionamento (chimica), oppure null
     * @return l'id (UUID) della nuova rilevazione
     */
    public String crea(int attivitaId, Posizione posizione, Integer puntoId) {
        SessioneEntity s = sessione.sessione();
        if (s == null || !s.isLeader() || s.gruppo_id == null) {
            throw new IllegalStateException("Solo il leader del gruppo può registrare un punto");
        }
        AttivitaEntity attivita = database.pacchettoDao().attivita(attivitaId);
        if (attivita == null) throw new IllegalStateException("Attività inesistente");

        long ora = System.currentTimeMillis();
        RilevazioneEntity r = new RilevazioneEntity();
        r.id = UUID.randomUUID().toString();
        r.attivita_id = attivitaId;
        r.gruppo_id = s.gruppo_id;
        r.gruppo_nome = s.gruppo_nome != null ? s.gruppo_nome : "";
        r.autore_id = s.utente_id;
        r.punto_id = puntoId;
        r.stato = RilevazioneEntity.BOZZA;
        r.versione = 0; // mai inviata
        r.versione_config = attivita.versione_config;
        r.creata_il = ora;
        r.modificata_il = ora;
        if (posizione != null) applicaPosizione(r, posizione);

        database.runInTransaction(() -> {
            dao.inserisci(r);
            if (AttivitaEntity.GEOLOGIA.equals(attivita.disciplina)) {
                SchedaGeologiaEntity scheda = new SchedaGeologiaEntity();
                scheda.rilevazione_id = r.id;
                dao.inserisciSchedaGeologia(scheda);
            } else if (AttivitaEntity.BOTANICA.equals(attivita.disciplina)) {
                SchedaBotanicaEntity scheda = new SchedaBotanicaEntity();
                scheda.rilevazione_id = r.id;
                dao.inserisciSchedaBotanica(scheda);
            }
            coda.accoda(CodaInvioEntity.RILEVAZIONE, r.id, r.versione);
        });
        SyncWorker.pianifica(context);
        return r.id;
    }

    // ---------------------------------------------------------------- salvataggio dei campi

    /**
     * Salva un campo della scheda di geologia o botanica (valore già controllato dal Validatore).
     * D5: salvaCampo(id, campo, valore).
     */
    public void salvaCampo(String id, String codice, Object valore) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            boolean scritto = false;
            if (c.schedaGeologia != null) {
                scritto = CampiScheda.scriviGeologia(c.schedaGeologia, codice, valore);
                if (scritto) dao.aggiornaSchedaGeologia(c.schedaGeologia);
            } else if (c.schedaBotanica != null) {
                scritto = CampiScheda.scriviBotanica(c.schedaBotanica, codice, valore);
                if (scritto) dao.aggiornaSchedaBotanica(c.schedaBotanica);
            }
            if (scritto) registraModifica(c.rilevazione);
        });
    }

    /**
     * Salva la misura di un parametro di chimica (una per parametro, RF22). Con valore null la misura si cancella.
     *
     * @param fuoriRange true se il valore è fuori dall'intervallo operativo: allora la nota è obbligatoria
     */
    public void salvaMisura(String id, Configurazione.Parametro parametro, Double valore, String nota, boolean fuoriRange) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            MisuraChimicaEntity m = dao.misura(id, parametro.codice);
            if (valore == null) {
                if (m != null) dao.eliminaMisura(m.id);
            } else {
                if (m == null) {
                    m = new MisuraChimicaEntity();
                    m.id = UUID.randomUUID().toString();
                    m.rilevazione_id = id;
                    m.parametro = parametro.codice;
                }
                m.valore = valore;
                m.unita = parametro.unita != null ? parametro.unita : "";
                m.nota = Validatore.vuoto(nota) ? null : nota.trim();
                m.flag_qualita = fuoriRange ? MisuraChimicaEntity.FUORI_RANGE : MisuraChimicaEntity.OK;
                m.misurata_il = System.currentTimeMillis();
                dao.inserisciMisura(m);
            }
            registraModifica(c.rilevazione);
        });
    }

    /** Imposta la posizione della rilevazione (GPS o indicata sulla mappa). D5: impostaPunto(id, p). */
    public void impostaPunto(String id, Posizione posizione) {
        database.runInTransaction(() -> {
            RilevazioneEntity r = completaModificabile(id).rilevazione;
            applicaPosizione(r, posizione);
            registraModifica(r);
        });
    }

    /** Collega la rilevazione a un punto di campionamento del docente (chimica). */
    public void impostaPuntoCampionamento(String id, Integer puntoId) {
        database.runInTransaction(() -> {
            RilevazioneEntity r = completaModificabile(id).rilevazione;
            r.punto_id = puntoId;
            registraModifica(r);
        });
    }

    // ---------------------------------------------------------------- elenchi: giaciture, specie, foto

    public void aggiungiGiacitura(String id, String tipo, double direzione, double inclinazione, String convenzione) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            if (c.schedaGeologia == null) throw new IllegalStateException("Non è una scheda di geologia");
            GiacituraEntity g = new GiacituraEntity();
            g.id = UUID.randomUUID().toString();
            g.rilevazione_id = id;
            g.tipo = tipo;
            g.direzione = direzione;
            g.inclinazione = inclinazione;
            g.convenzione = convenzione;
            g.fonte = "manuale";
            dao.inserisciGiacitura(g);
            registraModifica(c.rilevazione);
        });
    }

    public void eliminaGiacitura(String id, String giacituraId) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            dao.eliminaGiacitura(giacituraId);
            registraModifica(c.rilevazione);
        });
    }

    /**
     * Aggiunge una specie del catalogo con la sua abbondanza (RF17).
     *
     * @return false se la specie è già nel rilievo (niente doppioni)
     */
    public boolean aggiungiSpecie(String id, int specieId, String abbondanza) {
        return database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            if (c.schedaBotanica == null) throw new IllegalStateException("Non è una scheda di botanica");
            for (OsservazioneSpecieEntity o : c.specie) {
                if (o.specie_id != null && o.specie_id == specieId) return false;
            }
            OsservazioneSpecieEntity o = new OsservazioneSpecieEntity();
            o.id = UUID.randomUUID().toString();
            o.rilevazione_id = id;
            o.specie_id = specieId;
            o.abbondanza = abbondanza;
            dao.inserisciSpecie(o);
            registraModifica(c.rilevazione);
            return true;
        });
    }

    public void eliminaSpecie(String id, String osservazioneId) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            dao.eliminaSpecie(osservazioneId);
            registraModifica(c.rilevazione);
        });
    }

    /** Aggiunge una foto (già ridotta) con nota e posizione (RF13). */
    public void aggiungiFoto(String id, File file, String nota, Posizione posizione) {
        database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            FotoEntity f = new FotoEntity();
            f.id = UUID.randomUUID().toString();
            f.rilevazione_id = id;
            f.percorso_locale = file.getAbsolutePath();
            f.caricata = 0;
            f.nota = Validatore.vuoto(nota) ? null : nota.trim();
            if (posizione != null) {
                f.lat = posizione.lat;
                f.lon = posizione.lon;
            }
            f.scattata_il = System.currentTimeMillis();
            dao.inserisciFoto(f);
            registraModifica(c.rilevazione);
        });
    }

    // ---------------------------------------------------------------- consegna

    /**
     * Consegna la rilevazione (RF26): solo se non mancano campi obbligatori. Dopo la consegna è in sola lettura.
     *
     * @return i campi mancanti; se l'elenco è vuoto la consegna è stata registrata
     */
    public List<String> consegna(String id, Configurazione configurazione) {
        return database.runInTransaction(() -> {
            RilevazioneCompleta c = completaModificabile(id);
            List<String> mancanti = new Validatore().campiMancanti(c, configurazione);
            if (!mancanti.isEmpty()) return mancanti;
            c.rilevazione.stato = RilevazioneEntity.CONSEGNATA;
            registraModifica(c.rilevazione);
            return Collections.<String>emptyList();
        });
    }

    // ---------------------------------------------------------------- utilità

    /** Legge la rilevazione e controlla che l'utente la possa modificare; altrimenti lancia un'eccezione. */
    private RilevazioneCompleta completaModificabile(String id) {
        RilevazioneCompleta c = dao.completa(id);
        if (c == null) throw new IllegalStateException("Rilevazione inesistente");
        String motivo = Permessi.motivoSolaLettura(c.rilevazione, sessione.sessione());
        if (motivo != null) throw new IllegalStateException(motivo);
        return c;
    }

    /** Aggiorna l'ora di modifica e mette la rilevazione nella coda di invio. */
    private void registraModifica(RilevazioneEntity r) {
        r.modificata_il = System.currentTimeMillis();
        dao.aggiorna(r);
        coda.accoda(CodaInvioEntity.RILEVAZIONE, r.id, r.versione);
        SyncWorker.pianifica(context);
    }

    private static void applicaPosizione(RilevazioneEntity r, Posizione p) {
        r.lat = p.lat;
        r.lon = p.lon;
        r.quota = p.quota;
        r.accuratezza_m = p.accuratezza;
        r.fonte_posizione = p.fonte;
    }
}
