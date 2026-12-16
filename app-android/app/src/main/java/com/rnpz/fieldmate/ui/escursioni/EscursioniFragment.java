package com.rnpz.fieldmate.ui.escursioni;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.rnpz.fieldmate.MainActivity;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.databinding.FragmentEscursioniBinding;
import com.rnpz.fieldmate.databinding.ItemEscursioneBinding;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Colori;
import com.rnpz.fieldmate.ui.Formato;
import com.rnpz.fieldmate.ui.docente.GestioneFragment;

import java.util.List;
import java.util.Map;

/** Escursioni assegnate e «pronto a partire» (mockup b). */
public class EscursioniFragment extends Fragment {

    private FragmentEscursioniBinding binding;
    private EscursioniViewModel viewModel;
    private EscursioniViewModel.Riepilogo riepilogo;
    /** il docente può anche creare e gestire le escursioni (RF03) */
    private boolean docente;

    /** Richiesta dei permessi di posizione e SMS: serve averli prima di partire, perché sul campo manca la rete. */
    private final ActivityResultLauncher<String[]> richiestaPermessi = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::permessiRisposti);

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentEscursioniBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(EscursioniViewModel.class);

        // freccia indietro solo se si arriva dal profilo
        if (NavHostFragment.findNavController(this).getPreviousBackStackEntry() != null) {
            binding.barra.setNavigationIcon(R.drawable.ic_indietro);
            binding.barra.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        }
        binding.pulsanteRicarica.setOnClickListener(v -> viewModel.caricaElenco());
        binding.pulsantePermessi.setOnClickListener(v -> chiediPermessi());
        binding.pulsanteInizia.setOnClickListener(v -> {
            if (riepilogo != null) ((MainActivity) requireActivity()).vaiAllaHome(riepilogo.docente);
        });

        binding.pulsanteNuova.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.modificaEscursioneFragment, GestioneFragment.argomenti(0)));

        viewModel.sessione.observe(getViewLifecycleOwner(), s -> {
            binding.barra.setSubtitle(s != null ? s.nomeCompleto() : null);
            docente = s != null && s.isDocente();
            binding.pulsanteNuova.setVisibility(docente ? View.VISIBLE : View.GONE);
            mostraElenco(viewModel.elenco().getValue()); // «Gestisci» c'è solo per il docente
        });
        viewModel.caricamento().observe(getViewLifecycleOwner(),
                c -> binding.caricamento.setVisibility(c ? View.VISIBLE : View.GONE));
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
        viewModel.elenco().observe(getViewLifecycleOwner(), this::mostraElenco);
        viewModel.riepilogo().observe(getViewLifecycleOwner(), r -> {
            riepilogo = r;
            mostraRiepilogo();
            mostraElenco(viewModel.elenco().getValue()); // «Scarica» diventa «Aggiorna» per quella scaricata
        });
        viewModel.messaggio().observe(getViewLifecycleOwner(), evento -> {
            String testo = evento.prendi();
            if (testo != null) Snackbar.make(binding.getRoot(), testo, Snackbar.LENGTH_LONG).show();
        });
        viewModel.apri();
    }

    @Override
    public void onResume() {
        super.onResume();
        mostraRiepilogo(); // i permessi possono essere cambiati dalle impostazioni
    }

    private void mostraElenco(List<Messaggi.EscursioneAssegnata> elenco) {
        binding.elencoEscursioni.removeAllViews();
        boolean vuoto = elenco == null || elenco.isEmpty();
        binding.testoVuoto.setVisibility(elenco != null && vuoto ? View.VISIBLE : View.GONE);
        if (vuoto) return;
        for (Messaggi.EscursioneAssegnata e : elenco) {
            ItemEscursioneBinding riga = ItemEscursioneBinding.inflate(getLayoutInflater(), binding.elencoEscursioni, false);
            riga.testoNome.setText(e.nome);
            String dettaglio = Formato.tipoEscursione(e.tipo) + " · " + Formato.dataEscursione(e.data);
            if (e.gruppo_nome != null) dettaglio += " · gruppo " + e.gruppo_nome;
            riga.testoDettaglio.setText(dettaglio);
            boolean scaricata = riepilogo != null && riepilogo.escursioneId == e.id;
            riga.pulsanteScarica.setText(scaricata ? R.string.escursioni_aggiorna : R.string.escursioni_scarica);
            riga.pulsanteScarica.setOnClickListener(v -> viewModel.scarica(e));
            riga.pulsanteGestisci.setVisibility(docente ? View.VISIBLE : View.GONE);
            riga.pulsanteGestisci.setOnClickListener(v -> NavHostFragment.findNavController(this)
                    .navigate(R.id.gestioneFragment, GestioneFragment.argomenti(e.id)));
            binding.elencoEscursioni.addView(riga.getRoot());
        }
    }

    private void mostraRiepilogo() {
        if (binding == null) return;
        EscursioniViewModel.Riepilogo r = riepilogo;
        binding.sezionePronto.setVisibility(r == null ? View.GONE : View.VISIBLE);
        if (r == null) return;
        binding.testoEscursione.setText(r.escursione);
        binding.testoDettaglio.setText(r.dettaglio);
        binding.testoGruppo.setText(r.gruppo);
        binding.etichettaLeader.setVisibility(r.docente ? View.GONE : View.VISIBLE);
        binding.etichettaLeader.setText(r.leader ? R.string.leader_tu : R.string.leader_altro);
        Colori.colora(binding.etichettaLeader, r.leader ? R.color.verde_chiaro : R.color.avviso_chiaro);
        binding.testoAttivita.setText(r.attivita);
        binding.testoRientro.setText(r.rientro);

        riga(binding.rigaConfigurazione, true, getString(R.string.pronto_configurazione, r.versioneConfig));
        riga(binding.rigaSpecie, r.specie > 0, getString(R.string.pronto_specie, r.specie));
        riga(binding.rigaRubrica, r.contatti > 0, getString(R.string.pronto_rubrica, r.contatti));
        binding.rigaMappa.setText("•  " + getString(R.string.pronto_mappa)); // promemoria, non un controllo
        boolean posizione = concesso(Manifest.permission.ACCESS_FINE_LOCATION);
        boolean sms = concesso(Manifest.permission.SEND_SMS);
        riga(binding.rigaPosizione, posizione, getString(posizione ? R.string.pronto_gps_ok : R.string.pronto_gps_manca));
        binding.rigaSms.setVisibility(r.docente ? View.GONE : View.VISIBLE);
        riga(binding.rigaSms, sms, getString(sms ? R.string.pronto_sms_ok : R.string.pronto_sms_manca));
        boolean mancanoPermessi = !posizione || (!r.docente && !sms);
        binding.pulsantePermessi.setVisibility(mancanoPermessi ? View.VISIBLE : View.GONE);
    }

    /** Riga della lista di controllo: ✓ verde se è tutto a posto, ! giallo se manca qualcosa. */
    private void riga(TextView riga, boolean ok, String testo) {
        riga.setText((ok ? "✓  " : "!  ") + testo);
        riga.setTextColor(ContextCompat.getColor(requireContext(), ok ? R.color.testo : R.color.avviso_scuro));
    }

    private boolean concesso(String permesso) {
        return ContextCompat.checkSelfPermission(requireContext(), permesso) == PackageManager.PERMISSION_GRANTED;
    }

    private void chiediPermessi() {
        boolean docente = riepilogo != null && riepilogo.docente;
        richiestaPermessi.launch(docente
                ? new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.SEND_SMS});
    }

    private void permessiRisposti(Map<String, Boolean> risultato) {
        mostraRiepilogo();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
