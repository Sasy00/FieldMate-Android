package com.rnpz.fieldmate.dati.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;
import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;

import java.util.List;

/** Dati del pacchetto offline (sola lettura per l'app) e stato della sincronizzazione. */
@Dao
public abstract class PacchettoDao {

    /** Sostituisce il pacchetto scaricato in precedenza con quello nuovo, tutto in una transazione. */
    @Transaction
    public void salva(EscursioneEntity escursione, List<AttivitaEntity> attivita, List<PuntoCampionamentoEntity> punti,
                      List<ContattoEmergenzaEntity> contatti, List<SpecieEntity> specie) {
        svuotaEscursioni();
        svuotaAttivita();
        svuotaPunti();
        svuotaContatti();
        svuotaSpecie();
        inserisciEscursione(escursione);
        inserisciAttivita(attivita);
        inserisciPunti(punti);
        inserisciContatti(contatti);
        inserisciSpecie(specie);
        StatoSyncEntity stato = new StatoSyncEntity();
        stato.escursione_id = escursione.id;
        inserisciStatoSync(stato); // ignorato se c'è già: il cursore resta quello di prima
    }

    // ---------------------------------------------------------------- escursione e attività

    @Query("SELECT * FROM escursione WHERE id = :id")
    public abstract EscursioneEntity escursione(int id);

    @Query("SELECT * FROM escursione WHERE id = :id")
    public abstract LiveData<EscursioneEntity> osservaEscursione(int id);

    @Query("SELECT * FROM attivita WHERE id = :id")
    public abstract AttivitaEntity attivita(int id);

    @Query("SELECT * FROM attivita WHERE escursione_id = :escursioneId ORDER BY id")
    public abstract List<AttivitaEntity> attivitaDi(int escursioneId);

    @Query("SELECT * FROM attivita WHERE escursione_id = :escursioneId ORDER BY id")
    public abstract LiveData<List<AttivitaEntity>> osservaAttivita(int escursioneId);

    // ---------------------------------------------------------------- punti, contatti, specie

    @Query("SELECT * FROM punto_campionamento WHERE escursione_id = :escursioneId ORDER BY codice")
    public abstract List<PuntoCampionamentoEntity> punti(int escursioneId);

    @Query("SELECT * FROM punto_campionamento WHERE escursione_id = :escursioneId ORDER BY codice")
    public abstract LiveData<List<PuntoCampionamentoEntity>> osservaPunti(int escursioneId);

    @Query("SELECT * FROM punto_campionamento WHERE id = :id")
    public abstract PuntoCampionamentoEntity punto(int id);

    @Query("SELECT * FROM contatto_emergenza WHERE escursione_id = :escursioneId ORDER BY id")
    public abstract List<ContattoEmergenzaEntity> contatti(int escursioneId);

    @Query("SELECT * FROM contatto_emergenza WHERE escursione_id = :escursioneId ORDER BY id")
    public abstract LiveData<List<ContattoEmergenzaEntity>> osservaContatti(int escursioneId);

    @Query("SELECT * FROM specie ORDER BY nome_accettato")
    public abstract List<SpecieEntity> specie();

    @Query("SELECT COUNT(*) FROM specie")
    public abstract int quanteSpecie();

    // ---------------------------------------------------------------- stato della sincronizzazione

    @Query("SELECT * FROM stato_sync WHERE escursione_id = :escursioneId")
    public abstract StatoSyncEntity statoSync(int escursioneId);

    @Query("SELECT * FROM stato_sync WHERE escursione_id = :escursioneId")
    public abstract LiveData<StatoSyncEntity> osservaStatoSync(int escursioneId);

    @Query("UPDATE stato_sync SET cursore = :cursore, ultima_sync = :ora WHERE escursione_id = :escursioneId")
    public abstract void aggiornaCursore(int escursioneId, long cursore, long ora);

    /** Dopo una modifica rifiutata si riparte da zero: il pull riporta la versione del server. */
    @Query("UPDATE stato_sync SET cursore = 0")
    public abstract void azzeraCursori();

    /** Lo studente ha cambiato gruppo: cambia ciò che può vedere, quindi va ricevuto tutto da capo. */
    @Query("UPDATE stato_sync SET cursore = 0 WHERE escursione_id = :escursioneId")
    public abstract void azzeraCursore(int escursioneId);

    // ---------------------------------------------------------------- scritture usate da salva()

    @Query("DELETE FROM escursione")
    public abstract void svuotaEscursioni();

    @Query("DELETE FROM attivita")
    public abstract void svuotaAttivita();

    @Query("DELETE FROM punto_campionamento")
    public abstract void svuotaPunti();

    @Query("DELETE FROM contatto_emergenza")
    public abstract void svuotaContatti();

    @Query("DELETE FROM specie")
    public abstract void svuotaSpecie();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciEscursione(EscursioneEntity escursione);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciAttivita(List<AttivitaEntity> attivita);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciPunti(List<PuntoCampionamentoEntity> punti);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciContatti(List<ContattoEmergenzaEntity> contatti);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void inserisciSpecie(List<SpecieEntity> specie);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract void inserisciStatoSync(StatoSyncEntity stato);
}
