package com.rnpz.fieldmate.rete;

import com.google.gson.Gson;
import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dati.entita.EscursioneEntity;
import com.rnpz.fieldmate.dati.entita.EventoSosEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Response;

/**
 * Messaggi JSON scambiati con il server (API REST in server/src/routes). Gson li converte in automatico:
 * i nomi dei campi sono quelli del JSON. Dove possibile si usano direttamente le entità di Room.
 */
public final class Messaggi {

    private Messaggi() {
    }

    // ---------------------------------------------------------------- accesso (POST auth/login, auth/refresh)

    public static class LoginRichiesta {
        public String email;
        public String password;

        public LoginRichiesta(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static class Utente {
        public String id;
        public String email;
        public String nome;
        public String cognome;
        public String ruolo;
    }

    public static class LoginRisposta {
        /** token di accesso (dura un'ora) */
        public String token;
        /** token di rinnovo (dura 7 giorni): si salva cifrato */
        public String token_rinnovo;
        public long rinnovo_scade_il;
        public Utente utente;
    }

    public static class RinnovoRichiesta {
        public String token_rinnovo;

        public RinnovoRichiesta(String tokenRinnovo) {
            this.token_rinnovo = tokenRinnovo;
        }
    }

    public static class RinnovoRisposta {
        public String token;
    }

    // ---------------------------------------------------------------- escursioni (GET escursioni, pacchetto, avanzamento)

    /** Escursione assegnata all'utente; per lo studente anche il suo gruppo. */
    public static class EscursioneAssegnata {
        public int id;
        public String nome;
        public String tipo;
        public long data;
        public String orario_rientro;
        public Integer gruppo_id;
        public String gruppo_nome;
        public String leader_id;
    }

    public static class Gruppo {
        public int id;
        public String nome;
        public String leader_id;
        public int membri;
    }

    /** Pacchetto offline: tutto ciò che serve sul campo senza rete (RF05). */
    public static class Pacchetto {
        public EscursioneEntity escursione;
        /** null per il docente */
        public Gruppo gruppo;
        public List<AttivitaEntity> attivita = new ArrayList<>();
        public List<PuntoCampionamentoEntity> punti = new ArrayList<>();
        public List<ContattoEmergenzaEntity> contatti = new ArrayList<>();
        public List<SpecieEntity> specie = new ArrayList<>();
    }

    /** Avanzamento di un gruppo per l'area docente. */
    public static class AvanzamentoGruppo {
        public int gruppo_id;
        public String gruppo;
        public int bozze;
        public int consegnate;
        public int restituite;
        public int pubblicate;
        public Long ultima_sync;
    }

    // ---------------------------------------------------------------- sincronizzazione (POST sync/push, GET sync/pull)

    /** Un elemento della coda di invio: una rilevazione completa oppure un evento SOS. */
    public static class ElementoPush {
        public String id_modifica;
        public String tipo;
        public Integer versione_base;
        public RilevazioneCompleta rilevazione;
        public EventoSosEntity evento_sos;
    }

    public static class PushRichiesta {
        public List<ElementoPush> elementi = new ArrayList<>();
    }

    /** Esito di un elemento: «applicata» (con la nuova versione) oppure «rifiutata» (con il motivo). */
    public static class EsitoPush {
        public static final String APPLICATA = "applicata";

        public String id_modifica;
        public String esito;
        public Integer versione;
        public String stato;
        public String motivo;
    }

    public static class PushRisposta {
        public List<EsitoPush> risultati = new ArrayList<>();
    }

    public static class PullRisposta {
        /** nuovo cursore da salvare in stato_sync */
        public long cursore;
        public List<RilevazioneCompleta> rilevazioni = new ArrayList<>();
        /** rilevazioni da togliere dal telefono (per esempio non più visibili) */
        public List<String> rimosse = new ArrayList<>();
    }

    // ---------------------------------------------------------------- revisione del docente

    public static class Commento {
        public String commento;

        public Commento(String commento) {
            this.commento = commento;
        }
    }

    public static class CambioStato {
        public String stato;
        public int versione;
    }

    /** Corpo delle risposte di errore del server: { "errore": "..." } */
    public static class Errore {
        public String errore;
    }

    /** Messaggio di errore leggibile da una risposta non riuscita. */
    public static String erroreDa(Response<?> risposta) {
        try {
            if (risposta.errorBody() != null) {
                Errore e = new Gson().fromJson(risposta.errorBody().charStream(), Errore.class);
                if (e != null && e.errore != null) return e.errore;
            }
        } catch (RuntimeException ignorata) {
            // corpo non in JSON: si usa il messaggio generico
        }
        return "Errore del server (" + risposta.code() + ")";
    }
}
