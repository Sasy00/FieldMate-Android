package com.rnpz.fieldmate.dati;

import androidx.room.Embedded;
import androidx.room.Relation;

import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Una rilevazione con la sua scheda e i suoi elenchi (D5, Figura 10). Room la compone con le @Relation;
 * con la stessa forma viaggia in JSON verso il server (push) e dal server (pull).
 * Solo una delle parti è usata, secondo la disciplina: geologia (scheda + giaciture),
 * botanica (scheda + specie) o chimica (misure). Le foto valgono per tutte.
 */
public class RilevazioneCompleta {
    @Embedded
    public RilevazioneEntity rilevazione;

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public SchedaGeologiaEntity schedaGeologia;

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public List<GiacituraEntity> giaciture = new ArrayList<>();

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public SchedaBotanicaEntity schedaBotanica;

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public List<OsservazioneSpecieEntity> specie = new ArrayList<>();

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public List<MisuraChimicaEntity> misure = new ArrayList<>();

    @Relation(parentColumn = "id", entityColumn = "rilevazione_id")
    public List<FotoEntity> foto = new ArrayList<>();

    /** Misura di un parametro di chimica, oppure null se non è ancora stata inserita. */
    public MisuraChimicaEntity misura(String parametro) {
        if (misure == null) return null;
        for (MisuraChimicaEntity m : misure) {
            if (m.parametro.equals(parametro)) return m;
        }
        return null;
    }
}
