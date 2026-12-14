package com.rnpz.fieldmate.dati.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rilevazioni, schede ed elenchi (D5, Figura 10: osservaCompleta, aggiorna, inserisciMisura, sostituisci). */
@Dao
public abstract class RilevazioneDao {

    // ---------------------------------------------------------------- letture

    /** La rilevazione completa, osservata: la scheda si aggiorna da sola a ogni salvataggio. */
    @Transaction
    @Query("SELECT * FROM rilevazione WHERE id = :id")
    public abstract LiveData<RilevazioneCompleta> osservaCompleta(String id);

    @Transaction
    @Query("SELECT * FROM rilevazione WHERE id = :id")
    public abstract RilevazioneCompleta completa(String id);

    @Query("SELECT * FROM rilevazione WHERE id = :id")
    public abstract RilevazioneEntity rilevazione(String id);

    /** Elenco delle rilevazioni dell'escursione, dalla più recente, con il riepilogo per ogni riga. */
    @Query("SELECT r.*, a.disciplina AS disciplina, p.codice AS punto_codice, "
            + "(SELECT COUNT(*) FROM misura_chimica m WHERE m.rilevazione_id = r.id) "
            + "+ (SELECT COUNT(*) FROM giacitura g WHERE g.rilevazione_id = r.id) "
            + "+ (SELECT COUNT(*) FROM osservazione_specie o WHERE o.rilevazione_id = r.id) AS elementi, "
            + "EXISTS (SELECT 1 FROM coda_invio c WHERE c.riferimento_id = r.id) AS in_coda "
            + "FROM rilevazione r JOIN attivita a ON a.id = r.attivita_id "
            + "LEFT JOIN punto_campionamento p ON p.id = r.punto_id "
            + "WHERE a.escursione_id = :escursioneId ORDER BY r.creata_il DESC")
    public abstract LiveData<List<RilevazioneRiga>> osservaElenco(int escursioneId);

    /** Misure di chimica fatte in un punto da tutti i gruppi visibili (RF08: «misure del punto» sulla mappa). */
    @Transaction
    @Query("SELECT r.* FROM rilevazione r JOIN attivita a ON a.id = r.attivita_id "
            + "WHERE a.escursione_id = :escursioneId AND a.disciplina = 'chimica' "
            + "AND r.punto_id = :puntoId AND r.solo_posizione = 0 ORDER BY r.gruppo_nome")
    public abstract List<RilevazioneCompleta> rilevazioniDelPunto(int escursioneId, int puntoId);

    @Query("SELECT * FROM misura_chimica WHERE rilevazione_id = :rilevazioneId AND parametro = :parametro LIMIT 1")
    public abstract MisuraChimicaEntity misura(String rilevazioneId, String parametro);

    @Query("SELECT * FROM foto WHERE rilevazione_id = :rilevazioneId")
    public abstract List<FotoEntity> fotoDi(String rilevazioneId);

    /** Foto con il file ancora da caricare, la cui rilevazione è già arrivata al server (non è più in coda). */
    @Query("SELECT f.* FROM foto f WHERE f.caricata = 0 AND f.percorso_locale != '' "
            + "AND NOT EXISTS (SELECT 1 FROM coda_invio c WHERE c.riferimento_id = f.rilevazione_id)")
    public abstract List<FotoEntity> fotoDaCaricare();

    // ---------------------------------------------------------------- scritture della scheda

    @Insert
    public abstract void inserisci(RilevazioneEntity rilevazione);

    @Update
    public abstract void aggiorna(RilevazioneEntity rilevazione);

    // Le schede si modificano con @Update e non con «INSERT OR REPLACE»: REPLACE cancella la riga e la reinserisce,
    // e la cancellazione si porterebbe via (ON DELETE CASCADE) le giaciture o le specie collegate.
    @Insert
    public abstract void inserisciSchedaGeologia(SchedaGeologiaEntity scheda);

    @Update
    public abstract void aggiornaSchedaGeologia(SchedaGeologiaEntity scheda);

    @Insert
    public abstract void inserisciSchedaBotanica(SchedaBotanicaEntity scheda);

    @Update
    public abstract void aggiornaSchedaBotanica(SchedaBotanicaEntity scheda);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciGiacitura(GiacituraEntity giacitura);

    @Query("DELETE FROM giacitura WHERE id = :id")
    public abstract void eliminaGiacitura(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciSpecie(OsservazioneSpecieEntity osservazione);

    @Query("DELETE FROM osservazione_specie WHERE id = :id")
    public abstract void eliminaSpecie(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciMisura(MisuraChimicaEntity misura);

    @Query("DELETE FROM misura_chimica WHERE id = :id")
    public abstract void eliminaMisura(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciFoto(FotoEntity foto);

    @Query("UPDATE foto SET caricata = 1 WHERE id = :id")
    public abstract void segnaFotoCaricata(String id);

    // ---------------------------------------------------------------- scritture della sincronizzazione

    /** Il server ha applicato la modifica: si annota la nuova versione (e lo stato deciso dal server). */
    @Query("UPDATE rilevazione SET versione = :versione, stato = :stato WHERE id = :id")
    public abstract void aggiornaVersioneEStato(String id, int versione, String stato);

    @Query("UPDATE rilevazione SET versione = :versione WHERE id = :id")
    public abstract void aggiornaVersione(String id, int versione);

    /** Elimina la rilevazione; scheda, elenchi e foto se ne vanno con lei (ON DELETE CASCADE). */
    @Query("DELETE FROM rilevazione WHERE id = :id")
    public abstract void elimina(String id);

    /**
     * Sostituisce la copia locale con quella ricevuta dal server (pull).
     * Il file di una foto non viaggia con il pull: si conserva il percorso locale delle foto già sul telefono.
     */
    @Transaction
    public void sostituisci(RilevazioneCompleta c) {
        String id = c.rilevazione.id;
        Map<String, String> percorsi = new HashMap<>();
        for (FotoEntity f : fotoDi(id)) percorsi.put(f.id, f.percorso_locale);

        elimina(id);
        inserisci(c.rilevazione);
        // prima le schede, poi gli elenchi che fanno riferimento a loro
        if (c.schedaGeologia != null) {
            inserisciSchedaGeologia(c.schedaGeologia);
            if (c.giaciture != null) {
                for (GiacituraEntity g : c.giaciture) inserisciGiacitura(g);
            }
        }
        if (c.schedaBotanica != null) {
            inserisciSchedaBotanica(c.schedaBotanica);
            if (c.specie != null) {
                for (OsservazioneSpecieEntity o : c.specie) inserisciSpecie(o);
            }
        }
        if (c.misure != null) {
            for (MisuraChimicaEntity m : c.misure) inserisciMisura(m);
        }
        if (c.foto != null) {
            for (FotoEntity f : c.foto) {
                String percorso = percorsi.get(f.id);
                f.percorso_locale = percorso != null ? percorso : "";
                inserisciFoto(f);
            }
        }
    }
}
