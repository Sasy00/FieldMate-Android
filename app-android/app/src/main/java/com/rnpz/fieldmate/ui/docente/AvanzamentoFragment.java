package com.rnpz.fieldmate.ui.docente;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.databinding.FragmentAvanzamentoBinding;
import com.rnpz.fieldmate.databinding.ItemGruppoBinding;
import com.rnpz.fieldmate.databinding.ItemRilevazioneBinding;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Formato;
import com.rnpz.fieldmate.ui.rilevazioni.RilevazioniAdapter;
import com.rnpz.fieldmate.ui.scheda.SchedaFragment;

import java.util.List;

/** Area docente (mockup l): avanzamento per gruppo e rilevazioni da rivedere. */
public class AvanzamentoFragment extends Fragment {

    private FragmentAvanzamentoBinding binding;
    private AvanzamentoViewModel viewModel;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentAvanzamentoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(AvanzamentoViewModel.class);

        binding.pulsanteAggiorna.setOnClickListener(v -> viewModel.aggiorna());
        binding.pulsanteGestisci.setOnClickListener(v -> {
            SessioneEntity s = viewModel.sessione.getValue();
            if (s == null || s.escursione_id == null) return;
            NavHostFragment.findNavController(this).navigate(R.id.gestioneFragment, GestioneFragment.argomenti(s.escursione_id));
        });
        viewModel.sottotitolo().observe(getViewLifecycleOwner(), binding.barra::setSubtitle);
        viewModel.caricamento().observe(getViewLifecycleOwner(),
                c -> binding.caricamento.setVisibility(c ? View.VISIBLE : View.GONE));
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
        viewModel.gruppi().observe(getViewLifecycleOwner(), this::mostraGruppi);
        viewModel.daRivedere.observe(getViewLifecycleOwner(), this::mostraDaRivedere);
        viewModel.aggiorna(); // anche al ritorno dalla gestione, dove i gruppi possono essere cambiati
    }

    private void mostraGruppi(List<Messaggi.AvanzamentoGruppo> gruppi) {
        binding.elencoGruppi.removeAllViews();
        if (gruppi == null) return;
        binding.testoNessunGruppo.setVisibility(gruppi.isEmpty() ? View.VISIBLE : View.GONE);
        for (Messaggi.AvanzamentoGruppo g : gruppi) {
            ItemGruppoBinding riga = ItemGruppoBinding.inflate(getLayoutInflater(), binding.elencoGruppi, false);
            int totale = g.bozze + g.consegnate + g.restituite + g.pubblicate;
            int fatte = g.consegnate + g.pubblicate;
            riga.testoGruppo.setText(g.gruppo);
            riga.testoUltimaSync.setText(g.ultima_sync != null ? Formato.ora(g.ultima_sync) : "—");
            riga.progresso.setMax(Math.max(totale, 1));
            riga.progresso.setProgressCompat(fatte, false);
            riga.testoConteggi.setText(getString(R.string.docente_conteggi, totale, g.bozze, g.consegnate,
                    g.restituite, g.pubblicate));
            binding.elencoGruppi.addView(riga.getRoot());
        }
    }

    private void mostraDaRivedere(List<RilevazioneRiga> elenco) {
        binding.elencoDaRivedere.removeAllViews();
        boolean vuoto = elenco == null || elenco.isEmpty();
        binding.testoNessunaDaRivedere.setVisibility(vuoto ? View.VISIBLE : View.GONE);
        if (vuoto) return;
        for (RilevazioneRiga r : elenco) {
            ItemRilevazioneBinding riga = ItemRilevazioneBinding.inflate(getLayoutInflater(), binding.elencoDaRivedere, false);
            RilevazioniAdapter.collega(riga, r, null);
            riga.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this)
                    .navigate(R.id.schedaFragment, SchedaFragment.argomenti(r.rilevazione.id)));
            binding.elencoDaRivedere.addView(riga.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
