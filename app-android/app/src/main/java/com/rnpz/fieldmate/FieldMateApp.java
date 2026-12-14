package com.rnpz.fieldmate;

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.rnpz.fieldmate.dati.FieldMateDatabase;
import com.rnpz.fieldmate.rete.ApiClient;
import com.rnpz.fieldmate.rete.ApiService;
import com.rnpz.fieldmate.repository.DocenteRepository;
import com.rnpz.fieldmate.repository.EscursioneRepository;
import com.rnpz.fieldmate.repository.RilevazioneRepository;
import com.rnpz.fieldmate.repository.SessioneRepository;
import com.rnpz.fieldmate.repository.SyncRepository;
import com.rnpz.fieldmate.servizi.PosizioneProvider;
import com.rnpz.fieldmate.servizi.SosManager;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Punto di partenza dell'app: crea una volta sola database, client di rete e repository,
 * e li mette a disposizione dei ViewModel (FieldMateApp.da(context).xxxRepository()).
 * Fornisce anche due esecutori: uno per il database (un solo thread, così i salvataggi
 * restano in ordine) e uno per la rete.
 */
public class FieldMateApp extends Application {

    private FieldMateDatabase database;
    private SessioneRepository sessioneRepository;
    private EscursioneRepository escursioneRepository;
    private RilevazioneRepository rilevazioneRepository;
    private SyncRepository syncRepository;
    private DocenteRepository docenteRepository;
    private PosizioneProvider posizioneProvider;
    private SosManager sosManager;

    private final ExecutorService esecutoreDatabase = Executors.newSingleThreadExecutor();
    private final ExecutorService esecutoreRete = Executors.newCachedThreadPool();
    private final Handler principale = new Handler(Looper.getMainLooper());

    public static FieldMateApp da(Context context) {
        return (FieldMateApp) context.getApplicationContext();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        database = FieldMateDatabase.crea(this);
        sessioneRepository = new SessioneRepository(this, database);
        ApiService api = ApiClient.crea(sessioneRepository);
        escursioneRepository = new EscursioneRepository(this, database, api);
        rilevazioneRepository = new RilevazioneRepository(this, database, sessioneRepository);
        syncRepository = new SyncRepository(database, sessioneRepository, api);
        docenteRepository = new DocenteRepository(api, syncRepository);
        posizioneProvider = new PosizioneProvider(this);
        sosManager = new SosManager(this, database);
        configuraMappa();
    }

    /** osmdroid: nome dell'app verso i server di OpenStreetMap e cache delle tessere nella memoria interna. */
    private void configuraMappa() {
        IConfigurationProvider configurazione = Configuration.getInstance();
        configurazione.setUserAgentValue(BuildConfig.APPLICATION_ID);
        File base = new File(getFilesDir(), "osmdroid");
        configurazione.setOsmdroidBasePath(base);
        configurazione.setOsmdroidTileCache(new File(base, "tessere"));
    }

    /** Esegue un'operazione sul database fuori dal thread principale (in ordine, una alla volta). */
    public void suDatabase(Runnable operazione) {
        esecutoreDatabase.execute(operazione);
    }

    /** Esegue un'operazione di rete fuori dal thread principale. */
    public void inRete(Runnable operazione) {
        esecutoreRete.execute(operazione);
    }

    /** Esegue un'operazione sul thread principale (per esempio aggiornare l'interfaccia). */
    public void sulPrincipale(Runnable operazione) {
        principale.post(operazione);
    }

    public FieldMateDatabase database() {
        return database;
    }

    public SessioneRepository sessioneRepository() {
        return sessioneRepository;
    }

    public EscursioneRepository escursioneRepository() {
        return escursioneRepository;
    }

    public RilevazioneRepository rilevazioneRepository() {
        return rilevazioneRepository;
    }

    public SyncRepository syncRepository() {
        return syncRepository;
    }

    public DocenteRepository docenteRepository() {
        return docenteRepository;
    }

    public PosizioneProvider posizioneProvider() {
        return posizioneProvider;
    }

    public SosManager sosManager() {
        return sosManager;
    }
}
