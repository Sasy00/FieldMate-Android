package com.rnpz.fieldmate;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.snackbar.Snackbar;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.databinding.ActivityMainBinding;

/**
 * Unica Activity dell'app (Single Activity + Navigation). Si occupa di:
 * - portare l'utente alla schermata giusta: accesso, scelta dell'escursione oppure mappa;
 * - mostrare la barra in basso e il pulsante SOS solo dove servono;
 * - lanciare l'SOS dopo 3 secondi di pressione (RF30);
 * - mostrare gli avvisi della sincronizzazione.
 */
public class MainActivity extends AppCompatActivity {

    private static final String CHIAVE_INSTRADATO = "instradato";
    private static final long PRESSIONE_SOS_MS = 3000;

    private ActivityMainBinding binding;
    private NavController navigazione;
    private SessioneEntity sessione;
    /** true quando l'utente è già stato portato alla sua schermata iniziale */
    private boolean instradato;

    private final Handler gestore = new Handler(Looper.getMainLooper());
    private final Runnable lanciaSos = this::apriSos;
    private ValueAnimator animazioneSos;
    private boolean sosAperto;

    @Override
    protected void onCreate(Bundle statoSalvato) {
        // disegno «edge-to-edge»: icone chiare sulla barra di stato verde
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(statoSalvato);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (statoSalvato != null) instradato = statoSalvato.getBoolean(CHIAVE_INSTRADATO);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.navHost);
        navigazione = host.getNavController();
        NavigationUI.setupWithNavController(binding.navigazione, navigazione);
        navigazione.addOnDestinationChangedListener((controller, destinazione, argomenti) -> aggiornaInterfaccia());

        // spazi per barra di stato, barra di navigazione del telefono e tastiera
        ViewCompat.setOnApplyWindowInsetsListener(binding.radice, (vista, insets) -> {
            Insets barre = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets tastiera = insets.getInsets(WindowInsetsCompat.Type.ime());
            vista.setPadding(barre.left, barre.top, barre.right, 0);
            boolean conBarraInBasso = binding.navigazione.getVisibility() == View.VISIBLE;
            int basso = conBarraInBasso ? 0 : Math.max(barre.bottom, tastiera.bottom);
            binding.contenuto.setPadding(0, 0, 0, basso);
            return insets; // la barra in basso usa gli stessi valori per il proprio spazio
        });

        preparaPulsanteSos();

        FieldMateApp app = FieldMateApp.da(this);
        app.sessioneRepository().osserva().observe(this, s -> {
            sessione = s;
            instrada(s);
            aggiornaInterfaccia();
        });
        app.syncRepository().avvisi().observe(this, avviso -> {
            if (avviso == null) return;
            Snackbar.make(binding.contenuto, avviso, Snackbar.LENGTH_LONG).show();
            app.syncRepository().avvisoMostrato();
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle stato) {
        super.onSaveInstanceState(stato);
        stato.putBoolean(CHIAVE_INSTRADATO, instradato);
    }

    /**
     * Porta l'utente alla schermata giusta:
     * nessuna sessione valida → accesso; nessuna escursione scaricata → escursioni; altrimenti mappa
     * (il docente va all'avanzamento). Anche dopo «Esci» la sessione sparisce e si torna all'accesso.
     */
    private void instrada(SessioneEntity s) {
        int corrente = destinazioneCorrente();
        boolean valida = s != null && s.scade_il != null && s.scade_il > System.currentTimeMillis();
        if (!valida) {
            instradato = false;
            if (corrente != R.id.loginFragment) navigazione.navigate(R.id.loginFragment, null, svuotaPila());
            return;
        }
        if (instradato) return;
        instradato = true;
        if (s.escursione_id == null) {
            if (corrente != R.id.escursioniFragment) navigazione.navigate(R.id.escursioniFragment, null, svuotaPila());
        } else if (corrente == R.id.loginFragment) {
            vaiAllaHome(s.isDocente());
        }
        /*else if (s.isDocente() && corrente == R.id.mappaFragment) {
            navigazione.navigate(R.id.avanzamentoFragment);
        }*/
    }

    /** Schermata iniziale dopo l'accesso o il download del pacchetto. */
    public void vaiAllaHome(boolean docente) {
        navigazione.navigate(R.id.mappaFragment, null, svuotaPila());
        // come se il docente toccasse «Avanzamento» nella barra in basso: con un semplice navigate() la schermata
        // resterebbe «dentro» la sezione della mappa e il pulsante «Mappa» riaprirebbe sempre Avanzamento
        if (docente) binding.navigazione.setSelectedItemId(R.id.avanzamentoFragment);
    }

    /** Il docente ha eliminato l'escursione scaricata: ne sceglie un'altra prima di usare il resto dell'app. */
    public void vaiAlleEscursioni() {
        navigazione.navigate(R.id.escursioniFragment, null, svuotaPila());
    }

    /** Opzioni di navigazione che tolgono tutte le schermate precedenti (il tasto indietro esce dall'app). */
    private static NavOptions svuotaPila() {
        return new NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build();
    }

    private int destinazioneCorrente() {
        NavDestination d = navigazione.getCurrentDestination();
        return d != null ? d.getId() : 0;
    }

    /** Barra in basso e SOS visibili solo nelle schermate principali; «Avanzamento» solo per il docente. */
    private void aggiornaInterfaccia() {
        int id = destinazioneCorrente();
        boolean docente = sessione != null && sessione.isDocente();
        boolean principale = id == R.id.mappaFragment || id == R.id.rilevazioniFragment || id == R.id.rubricaFragment
                || id == R.id.profiloFragment || id == R.id.avanzamentoFragment;
        binding.navigazione.setVisibility(principale ? View.VISIBLE : View.GONE);
        binding.navigazione.getMenu().findItem(R.id.avanzamentoFragment).setVisible(docente);

        boolean conSos = sessione != null && !docente && (principale || id == R.id.schedaFragment);
        binding.gruppoSos.setVisibility(conSos ? View.VISIBLE : View.GONE);
        binding.radice.setBackgroundColor(ContextCompat.getColor(this, id == R.id.sosFragment ? R.color.sos : R.color.verde));
        ViewCompat.requestApplyInsets(binding.radice);
    }

    // ---------------------------------------------------------------- SOS: pressione di 3 secondi

    @SuppressLint("ClickableViewAccessibility")
    private void preparaPulsanteSos() {
        binding.pulsanteSos.setOnTouchListener((vista, evento) -> {
            switch (evento.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    iniziaPressioneSos();
                    return true;
                case MotionEvent.ACTION_UP:
                    vista.performClick();
                    fermaPressioneSos(true);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    fermaPressioneSos(false);
                    return true;
                default:
                    return true;
            }
        });
    }

    private void iniziaPressioneSos() {
        sosAperto = false;
        binding.pulsanteSos.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        animazioneSos = ValueAnimator.ofInt(0, 100);
        animazioneSos.setDuration(PRESSIONE_SOS_MS);
        animazioneSos.addUpdateListener(a -> binding.progressoSos.setProgressCompat((int) a.getAnimatedValue(), false));
        animazioneSos.start();
        gestore.postDelayed(lanciaSos, PRESSIONE_SOS_MS);
    }

    private void fermaPressioneSos(boolean rilasciato) {
        gestore.removeCallbacks(lanciaSos);
        if (animazioneSos != null) animazioneSos.cancel();
        binding.progressoSos.setProgressCompat(0, false);
        if (rilasciato && !sosAperto) {
            Toast.makeText(this, R.string.sos_tieni_premuto, Toast.LENGTH_SHORT).show();
        }
    }

    private void apriSos() {
        sosAperto = true;
        binding.pulsanteSos.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (destinazioneCorrente() != R.id.sosFragment) navigazione.navigate(R.id.sosFragment);
    }

    @Override
    protected void onDestroy() {
        gestore.removeCallbacks(lanciaSos);
        if (animazioneSos != null) animazioneSos.cancel();
        super.onDestroy();
    }
}
