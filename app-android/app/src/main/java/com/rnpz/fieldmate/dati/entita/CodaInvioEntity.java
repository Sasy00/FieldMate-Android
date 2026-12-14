package com.rnpz.fieldmate.dati.entita;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Tabella «coda_invio» (pattern outbox, D5 Sezione 3.2): le modifiche salvate sul telefono e non ancora inviate.
 * C'è una sola riga per elemento (riferimento_id): a ogni nuova modifica cambia id_modifica, e al momento
 * dell'invio si spedisce lo stato completo e aggiornato dell'elemento.
 */
@Entity(tableName = "coda_invio", indices = {@Index(value = "id_modifica", unique = true)})
public class CodaInvioEntity {
    public static final String RILEVAZIONE = "rilevazione";
    public static final String EVENTO_SOS = "evento_sos";

    @PrimaryKey(autoGenerate = true) public long id;
    /** UUID: il server applica una modifica una volta sola anche se la riceve due volte */
    @NonNull public String id_modifica = "";
    /** «rilevazione» oppure «evento_sos» */
    @NonNull public String tipo = RILEVAZIONE;
    /** id dell'elemento da inviare */
    @NonNull public String riferimento_id = "";
    /** versione del server da cui parte la modifica (si rilegge al momento dell'invio) */
    public Integer versione_base;
    public long creata_il;
    public int tentativi;
    public String ultimo_errore;
}
