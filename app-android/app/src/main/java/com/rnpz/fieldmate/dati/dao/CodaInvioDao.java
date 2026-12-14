package com.rnpz.fieldmate.dati.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.rnpz.fieldmate.dati.entita.CodaInvioEntity;

import java.util.List;
import java.util.UUID;

/** Coda di invio (outbox): le modifiche locali in attesa di rete. */
@Dao
public abstract class CodaInvioDao {

    /**
     * Mette in coda un elemento modificato. Se l'elemento è già in coda gli si dà un nuovo id_modifica:
     * al prossimo invio partirà il suo stato più recente, una volta sola.
     */
    @Transaction
    public void accoda(String tipo, String riferimentoId, Integer versioneBase) {
        CodaInvioEntity elemento = cerca(tipo, riferimentoId);
        if (elemento == null) {
            elemento = new CodaInvioEntity();
            elemento.tipo = tipo;
            elemento.riferimento_id = riferimentoId;
            elemento.creata_il = System.currentTimeMillis();
            elemento.id_modifica = UUID.randomUUID().toString();
            elemento.versione_base = versioneBase;
            inserisci(elemento);
        } else {
            elemento.id_modifica = UUID.randomUUID().toString();
            elemento.versione_base = versioneBase;
            elemento.tentativi = 0;
            elemento.ultimo_errore = null;
            aggiorna(elemento);
        }
    }

    @Insert
    public abstract long inserisci(CodaInvioEntity elemento);

    @Update
    public abstract void aggiorna(CodaInvioEntity elemento);

    /** I primi n elementi in ordine di arrivo (si inviano a blocchi di 50). */
    @Query("SELECT * FROM coda_invio ORDER BY id LIMIT :n")
    public abstract List<CodaInvioEntity> prossimi(int n);

    @Query("DELETE FROM coda_invio WHERE id_modifica IN (:idModifiche)")
    public abstract void rimuovi(List<String> idModifiche);

    @Query("SELECT * FROM coda_invio WHERE tipo = :tipo AND riferimento_id = :riferimentoId LIMIT 1")
    public abstract CodaInvioEntity cerca(String tipo, String riferimentoId);

    @Query("SELECT * FROM coda_invio WHERE id_modifica = :idModifica")
    public abstract CodaInvioEntity perIdModifica(String idModifica);

    @Query("SELECT COUNT(*) FROM coda_invio WHERE riferimento_id = :riferimentoId")
    public abstract int inCoda(String riferimentoId);

    @Query("SELECT COUNT(*) FROM coda_invio")
    public abstract int quanti();

    @Query("SELECT COUNT(*) FROM coda_invio")
    public abstract LiveData<Integer> osservaQuanti();

    /** Invio non riuscito (rete assente o server irraggiungibile): gli elementi restano in coda. */
    @Query("UPDATE coda_invio SET tentativi = tentativi + 1, ultimo_errore = :errore")
    public abstract void segnaErrore(String errore);
}
