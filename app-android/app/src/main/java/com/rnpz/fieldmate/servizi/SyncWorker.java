package com.rnpz.fieldmate.servizi;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.rnpz.fieldmate.FieldMateApp;
import com.rnpz.fieldmate.rete.ErroreServer;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Lavoro in background che sincronizza i dati (WorkManager). Parte solo quando c'è rete e, se l'invio
 * non riesce, viene ripetuto con attesa crescente (backoff esponenziale, D5 Sezione 3.2).
 */
public class SyncWorker extends Worker {

    private static final String NOME = "sincronizzazione";
    private static final String NOME_PERIODICA = "sincronizzazione_periodica";

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters parametri) {
        super(context, parametri);
    }

    @NonNull
    @Override
    public Result doWork() {
        FieldMateApp app = (FieldMateApp) getApplicationContext();
        try {
            boolean codaVuota = app.syncRepository().sincronizza();
            // se durante l'invio sono arrivate altre modifiche si ripete tra poco
            return codaVuota ? Result.success() : Result.retry();
        } catch (ErroreServer e) {
            if (e.sessioneScaduta()) {
                app.syncRepository().avvisa("Sessione scaduta: accedi di nuovo per inviare i dati");
                return Result.failure();
            }
            if (e.codice == 403) { // il docente ha tolto l'utente dall'escursione, oppure l'ha eliminata
                app.syncRepository().avvisa("Non partecipi più a questa escursione: scegline un'altra dal profilo");
                return Result.failure();
            }
            return Result.retry();
        } catch (IOException e) {
            return Result.retry(); // rete assente o server irraggiungibile
        }
    }

    private static Constraints conRete() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    /**
     * Da chiamare dopo ogni modifica salvata. Se una sincronizzazione è già in attesa non se ne aggiunge
     * un'altra (KEEP); il breve ritardo raccoglie in un solo invio i salvataggi ravvicinati.
     */
    public static void pianifica(Context context) {
        OneTimeWorkRequest richiesta = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(conRete())
                .setInitialDelay(5, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(NOME, ExistingWorkPolicy.KEEP, richiesta);
    }

    /** Sincronizzazione subito (pulsante «Sincronizza ora», dopo il download del pacchetto). */
    public static void sincronizzaOra(Context context) {
        OneTimeWorkRequest richiesta = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(conRete())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(NOME, ExistingWorkPolicy.REPLACE, richiesta);
    }

    /** Sincronizzazione periodica (ogni 15 minuti, quando c'è rete): riceve le novità anche senza modifiche locali. */
    public static void avviaPeriodica(Context context) {
        PeriodicWorkRequest richiesta = new PeriodicWorkRequest.Builder(SyncWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(conRete())
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NOME_PERIODICA, ExistingPeriodicWorkPolicy.KEEP, richiesta);
    }

    /** All'uscita dall'account. */
    public static void annulla(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(NOME);
        WorkManager.getInstance(context).cancelUniqueWork(NOME_PERIODICA);
    }
}
