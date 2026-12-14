package com.rnpz.fieldmate.ui.rilevazioni;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.databinding.FragmentRilevazioniBinding;
import com.rnpz.fieldmate.ui.Formato;
import com.rnpz.fieldmate.ui.scheda.SchedaFragment;

/** Rilevazioni del gruppo (e degli altri gruppi visibili) con lo stato della coda di invio (mockup g). */
public class RilevazioniFragment extends Fragment {

    private FragmentRilevazioniBinding binding;
    private RilevazioniViewModel viewModel;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentRilevazioniBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(RilevazioniViewModel.class);

        RilevazioniAdapter adapter = new RilevazioniAdapter(riga -> NavHostFragment.findNavController(this)
                .navigate(R.id.schedaFragment, SchedaFragment.argomenti(riga.rilevazione.id)));
        binding.lista.setAdapter(adapter);
        binding.pulsanteSincronizza.setOnClickListener(v -> viewModel.sincronizzaOra());

        viewModel.sottotitolo().observe(getViewLifecycleOwner(), binding.barra::setSubtitle);
        viewModel.sessione.observe(getViewLifecycleOwner(), s -> adapter.impostaGruppo(s != null ? s.gruppo_id : null));
        viewModel.elenco.observe(getViewLifecycleOwner(), elenco -> {
            adapter.submitList(elenco);
            boolean vuoto = elenco == null || elenco.isEmpty();
            binding.testoVuoto.setVisibility(vuoto ? View.VISIBLE : View.GONE);
        });
        viewModel.daInviare.observe(getViewLifecycleOwner(), n -> {
            int quanti = n != null ? n : 0;
            binding.testoStatoCoda.setText(quanti > 0
                    ? getString(R.string.coda_in_attesa, quanti)
                    : getString(R.string.coda_vuota));
        });
        viewModel.statoSync.observe(getViewLifecycleOwner(), s -> binding.testoUltimaSync.setText(
                getString(R.string.ultima_sincronizzazione, Formato.quando(s != null ? s.ultima_sync : null))));
        viewModel.messaggio().observe(getViewLifecycleOwner(), evento -> {
            String testo = evento.prendi();
            if (testo != null) Snackbar.make(binding.getRoot(), testo, Snackbar.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
