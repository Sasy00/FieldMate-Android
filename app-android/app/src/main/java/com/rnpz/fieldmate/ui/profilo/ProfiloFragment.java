package com.rnpz.fieldmate.ui.profilo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.databinding.FragmentProfiloBinding;
import com.rnpz.fieldmate.ui.Formato;

/** Profilo: utente, gruppo, sincronizzazione, cambio escursione e uscita. */
public class ProfiloFragment extends Fragment {

    private FragmentProfiloBinding binding;
    private ProfiloViewModel viewModel;
    private int daInviare;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentProfiloBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(ProfiloViewModel.class);

        binding.pulsanteSincronizza.setOnClickListener(v -> viewModel.sincronizzaOra());
        binding.pulsanteCambiaEscursione.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.escursioniFragment));
        binding.pulsanteEsci.setOnClickListener(v -> chiediUscita());

        viewModel.sessione.observe(getViewLifecycleOwner(), this::mostraUtente);
        viewModel.escursione().observe(getViewLifecycleOwner(), e -> binding.testoEscursione.setText(
                e != null ? e.nome + " · " + Formato.dataEscursione(e.data) : getString(R.string.profilo_nessuna_escursione)));
        viewModel.daInviare.observe(getViewLifecycleOwner(), n -> {
            daInviare = n != null ? n : 0;
            binding.testoCoda.setText(daInviare > 0 ? getString(R.string.coda_in_attesa, daInviare) : getString(R.string.coda_vuota));
            binding.testoCoda.setTextColor(ContextCompat.getColor(requireContext(),
                    daInviare > 0 ? R.color.avviso_scuro : R.color.verde_scuro));
        });
        viewModel.statoSync.observe(getViewLifecycleOwner(), s -> binding.testoUltimaSync.setText(
                getString(R.string.ultima_sincronizzazione, Formato.quando(s != null ? s.ultima_sync : null))));
        viewModel.messaggio().observe(getViewLifecycleOwner(), evento -> {
            String testo = evento.prendi();
            if (testo != null) Snackbar.make(binding.getRoot(), testo, Snackbar.LENGTH_SHORT).show();
        });
    }

    private void mostraUtente(SessioneEntity s) {
        if (s == null) return;
        binding.testoNome.setText(s.nomeCompleto());
        binding.testoEmail.setText(s.email);
        binding.testoRuolo.setText(s.isDocente() ? R.string.ruolo_docente : R.string.ruolo_studente);
        if (s.isDocente()) {
            binding.testoGruppo.setText(R.string.profilo_area_docente);
        } else if (s.gruppo_nome == null) {
            binding.testoGruppo.setText(R.string.profilo_senza_gruppo);
        } else {
            binding.testoGruppo.setText(getString(s.isLeader() ? R.string.profilo_gruppo_leader : R.string.profilo_gruppo_membro,
                    s.gruppo_nome));
        }
    }

    /** Uscendo si cancellano i dati dal telefono: se ci sono modifiche non inviate lo si dice chiaramente. */
    private void chiediUscita() {
        String messaggio = daInviare > 0
                ? getResources().getQuantityString(R.plurals.profilo_esci_con_coda, daInviare, daInviare)
                : getString(R.string.profilo_esci_messaggio);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profilo_esci)
                .setMessage(messaggio)
                .setPositiveButton(R.string.profilo_esci, (d, i) -> viewModel.esci())
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
