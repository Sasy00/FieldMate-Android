package com.rnpz.fieldmate.servizi;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.SmsManager;

import androidx.core.content.ContextCompat;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.dati.entita.CodaInvioEntity;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.dati.entita.EventoSosEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.dominio.Posizione;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * SOS (RF30, SD5): registra l'evento, manda un SMS con la posizione ai docenti della rubrica e mette
 * l'evento nella coda di invio. La chiamata al 112 la apre la schermata dell'SOS.
 * L'SOS dell'app affianca il 112, non lo sostituisce. L'SMS non ha bisogno di internet.
 */
public class SosManager {

    /** un nuovo SOS è bloccato se l'ultimo è di meno di 2 minuti fa (evita invii doppi per errore) */
    public static final long INTERVALLO_MINIMO_MS = 2 * 60 * 1000L;

    /** Risultato del lancio, da mostrare all'utente. */
    public static class Esito {
        public int docenti;
        public int smsInviati;
        public boolean permessoSms;
        /** numeri dei docenti, per aprire l'app dei messaggi se l'invio automatico non è possibile */
        public final List<String> numeriDocenti = new ArrayList<>();
        public String testoSms;
    }

    private final Context context;
    private final FieldMateDatabase database;

    public SosManager(Context context, FieldMateDatabase database) {
        this.context = context.getApplicationContext();
        this.database = database;
    }

    /** Millisecondi da attendere prima di poter lanciare un nuovo SOS (0 = si può). */
    public long attesaResidua() {
        Long ultimo = database.sosDao().ultimoSos();
        if (ultimo == null) return 0;
        long trascorso = System.currentTimeMillis() - ultimo;
        return Math.max(0, INTERVALLO_MINIMO_MS - trascorso);
    }

    public boolean permessoSms() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Lancia l'SOS. Da chiamare fuori dal thread principale. */
    public Esito lancia(Posizione posizione) {
        SessioneEntity s = database.sessioneDao().sessione();
        Esito esito = new Esito();
        esito.testoSms = testoSms(s, posizione);

        EventoSosEntity evento = new EventoSosEntity();
        evento.id = UUID.randomUUID().toString();
        evento.avvenuto_il = System.currentTimeMillis();
        if (posizione != null) {
            evento.lat = posizione.lat;
            evento.lon = posizione.lon;
            evento.accuratezza_m = posizione.accuratezza;
        }
        boolean conGruppo = s != null && s.gruppo_id != null;
        if (conGruppo) {
            evento.gruppo_id = s.gruppo_id;
            database.runInTransaction(() -> {
                database.sosDao().inserisci(evento);
                database.codaInvioDao().accoda(CodaInvioEntity.EVENTO_SOS, evento.id, null);
            });
        }

        // SMS ai docenti della rubrica
        if (s != null && s.escursione_id != null) {
            for (ContattoEmergenzaEntity c : database.pacchettoDao().contatti(s.escursione_id)) {
                if (ContattoEmergenzaEntity.RUOLO_DOCENTE.equalsIgnoreCase(c.ruolo)) {
                    esito.numeriDocenti.add(numeroPulito(c.telefono));
                }
            }
        }
        esito.docenti = esito.numeriDocenti.size();
        esito.permessoSms = permessoSms();
        if (esito.permessoSms) {
            for (String numero : esito.numeriDocenti) {
                if (inviaSms(numero, esito.testoSms)) esito.smsInviati++;
            }
        }
        if (conGruppo) {
            if (esito.smsInviati > 0) database.sosDao().segnaSmsInviato(evento.id);
            SyncWorker.pianifica(context);
        }
        return esito;
    }

    private boolean inviaSms(String numero, String testo) {
        try {
            SmsManager sms = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ? context.getSystemService(SmsManager.class)
                    : SmsManager.getDefault();
            if (sms == null) return false;
            sms.sendMultipartTextMessage(numero, null, sms.divideMessage(testo), null, null);
            return true;
        } catch (RuntimeException e) {
            return false; // telefono senza SIM o servizio SMS non disponibile
        }
    }

    /** Testo dell'SMS: chi, gruppo, posizione con accuratezza, ora e link alla mappa. */
    static String testoSms(SessioneEntity s, Posizione p) {
        StringBuilder testo = new StringBuilder("SOS FieldMate: ");
        if (s != null) {
            testo.append(s.nomeCompleto().trim());
            if (s.gruppo_nome != null) testo.append(" (gruppo ").append(s.gruppo_nome).append(")");
            testo.append(" chiede aiuto. ");
        } else {
            testo.append("richiesta di aiuto. ");
        }
        if (p != null) {
            String lat = String.format(Locale.US, "%.5f", p.lat);
            String lon = String.format(Locale.US, "%.5f", p.lon);
            testo.append("Posizione ").append(lat).append(", ").append(lon);
            if (p.accuratezza != null) testo.append(" (±").append(Math.round(p.accuratezza)).append(" m)");
            testo.append(". https://www.openstreetmap.org/?mlat=").append(lat).append("&mlon=").append(lon);
        } else {
            testo.append("Posizione non disponibile.");
        }
        testo.append(" Ore ").append(new SimpleDateFormat("HH:mm", Locale.ITALY).format(new Date()));
        return testo.toString();
    }

    /** «+39 000 000 0001» → «+390000000001» */
    static String numeroPulito(String telefono) {
        return telefono.replaceAll("[^+0-9]", "");
    }
}
