package com.rnpz.fieldmate.dati;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.rnpz.fieldmate.dati.dao.CodaInvioDao;
import com.rnpz.fieldmate.dati.dao.PacchettoDao;
import com.rnpz.fieldmate.dati.dao.RilevazioneDao;
import com.rnpz.fieldmate.dati.dao.SessioneDao;
import com.rnpz.fieldmate.dati.dao.SosDao;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.CodaInvioEntity;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.EventoSosEntity;
import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;
import com.rnpz.fieldmate.dati.entita.StatoSyncEntity;

/**
 * Database locale del telefono (Room/SQLite), schema in fieldmate_telefono.dbml.
 * Le tabelle mappa_offline, sinonimo, superficie, dato_storico e check_in servono a funzioni
 * della versione 1.1 e nella 1.0 non sono create.
 * Nessuna cifratura del database (CR-02): i dati restano nella memoria privata dell'app e il backup è disattivato.
 */
@Database(
        entities = {
                SessioneEntity.class, CodaInvioEntity.class, StatoSyncEntity.class,
                EscursioneEntity.class, AttivitaEntity.class, PuntoCampionamentoEntity.class,
                ContattoEmergenzaEntity.class, SpecieEntity.class,
                RilevazioneEntity.class, SchedaGeologiaEntity.class, GiacituraEntity.class,
                SchedaBotanicaEntity.class, OsservazioneSpecieEntity.class, MisuraChimicaEntity.class,
                FotoEntity.class, EventoSosEntity.class
        },
        version = 1,
        exportSchema = false)
public abstract class FieldMateDatabase extends RoomDatabase {

    public abstract RilevazioneDao rilevazioneDao();

    public abstract CodaInvioDao codaInvioDao();

    public abstract SessioneDao sessioneDao();

    public abstract PacchettoDao pacchettoDao();

    public abstract SosDao sosDao();

    public static FieldMateDatabase crea(Context context) {
        return Room.databaseBuilder(context, FieldMateDatabase.class, "fieldmate.db").build();
    }
}
