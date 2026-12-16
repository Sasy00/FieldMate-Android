package com.rnpz.fieldmate.ui.docente;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.databinding.FragmentModificaGruppoBinding;
import com.rnpz.fieldmate.rete.Messaggi;

import java.util.ArrayList;
import java.util.List;

/** Modulo per creare o modificare un gruppo: nome, studenti e leader (uno solo, CR-01). */
public class ModificaGruppoFragment extends Fragment {

    private static final String ARG_GRUPPO = "gruppoId";

    private FragmentModificaGruppoBinding binding;
    private ModificaGruppoViewModel viewModel;
    private int escursioneId;
    /** 0 = gruppo nuovo */
    private int gruppoId;

    public static Bundle argomenti(int escursioneId, int gruppoId) {
        Bundle b = GestioneFragment.argomenti(escursioneId);
        b.putInt(ARG_GRUPPO, gruppoId);
        return b;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentModificaGruppoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(ModificaGruppoViewModel.class);
        escursioneId = requireArguments().getInt(GestioneFragment.ARG_ESCURSIONE);
        gruppoId = requireArguments().getInt(ARG_GRUPPO);
        NavController navigazione = NavHostFragment.findNavController(this);

        binding.barra.setTitle(gruppoId == 0 ? R.string.gruppo_nuovo : R.string.gruppo_modifica);
        binding.barra.setNavigationOnClickListener(v -> navigazione.navigateUp());
        binding.pulsanteStudenti.setOnClickListener(v -> scegliStudenti());
        binding.pulsanteElimina.setVisibility(gruppoId == 0 ? View.GONE : View.VISIBLE);
        binding.pulsanteElimina.setOnClickListener(v -> chiediEliminazione());
        binding.pulsanteSalva.setOnClickListener(v -> {
            leggiCampi();
            viewModel.salva(escursioneId, gruppoId);
        });

        viewModel.caricamento().observe(getViewLifecycleOwner(), c -> {
            binding.caricamento.setVisibility(c ? View.VISIBLE : View.GONE);
            binding.pulsanteSalva.setEnabled(!c);
            binding.pulsanteElimina.setEnabled(!c);
        });
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
        viewModel.dati().observe(getViewLifecycleOwner(), this::mostra);
        viewModel.chiudi().observe(getViewLifecycleOwner(), evento -> {
            if (evento.prendi() != null) navigazione.popBackStack();
        });
        viewModel.apri(escursioneId, gruppoId);
    }

    /** Riempie il modulo con i dati del ViewModel: ogni studente scelto è un pulsante per nominarlo leader. */
    private void mostra(Messaggi.DatiGruppo d) {
        binding.contenuto.setVisibility(View.VISIBLE);
        binding.pulsanteSalva.setVisibility(View.VISIBLE);
        binding.testoNome.setText(d.nome);
        binding.titoloStudenti.setText(getString(R.string.gruppo_studenti, d.studenti.size(),
                ModificaGruppoViewModel.MAX_STUDENTI));
        binding.testoLeader.setText(d.studenti.isEmpty() ? R.string.gruppo_vuoto : R.string.gruppo_scegli_leader);

        binding.elencoStudenti.removeAllViews();
        binding.elencoStudenti.clearCheck();
        for (Messaggi.Utente u : viewModel.disponibili()) {
            if (!d.studenti.contains(u.id)) continue;
            MaterialRadioButton scelta = new MaterialRadioButton(requireContext());
            scelta.setId(View.generateViewId()); // al RadioGroup serve un id per tenerne selezionato uno solo
            scelta.setText(u.nomeCompleto());
            scelta.setTag(u.id);
            scelta.setMinHeight(getResources().getDimensionPixelSize(R.dimen.tocco_minimo));
            binding.elencoStudenti.addView(scelta);
            if (u.id.equals(d.leader_id)) binding.elencoStudenti.check(scelta.getId());
        }
    }

    /** Il contrario di mostra(): riporta nel ViewModel il nome scritto e il leader scelto. */
    private void leggiCampi() {
        Messaggi.DatiGruppo d = viewModel.dati().getValue();
        if (d == null) return; // dati non ancora arrivati dal server
        d.nome = String.valueOf(binding.testoNome.getText());
        View leader = binding.elencoStudenti.findViewById(binding.elencoStudenti.getCheckedRadioButtonId());
        d.leader_id = leader != null ? (String) leader.getTag() : null;
    }

    /** Finestra con gli studenti senza gruppo e quelli già in questo gruppo; se ne spuntano al massimo 7. */
    private void scegliStudenti() {
        Messaggi.DatiGruppo d = viewModel.dati().getValue();
        if (d == null) return;
        List<Messaggi.Utente> elenco = viewModel.disponibili();
        if (elenco.isEmpty()) {
            Toast.makeText(requireContext(), R.string.gruppo_nessuno_libero, Toast.LENGTH_LONG).show();
            return;
        }
        String[] nomi = new String[elenco.size()];
        boolean[] spuntati = new boolean[elenco.size()];
        for (int i = 0; i < nomi.length; i++) {
            nomi[i] = elenco.get(i).nomeCompleto();
            spuntati[i] = d.studenti.contains(elenco.get(i).id);
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.gruppo_scegli_studenti)
                .setMultiChoiceItems(nomi, spuntati, (dialogo, i, spuntato) -> {
                    spuntati[i] = spuntato;
                    if (quanti(spuntati) > ModificaGruppoViewModel.MAX_STUDENTI) {
                        spuntati[i] = false;
                        ((AlertDialog) dialogo).getListView().setItemChecked(i, false);
                        Toast.makeText(requireContext(), getString(R.string.gruppo_pieno,
                                ModificaGruppoViewModel.MAX_STUDENTI), Toast.LENGTH_SHORT).show();
                    }
                })
                .setPositiveButton(R.string.gruppo_conferma, (dialogo, quale) -> {
                    List<String> scelti = new ArrayList<>();
                    for (int i = 0; i < spuntati.length; i++) {
                        if (spuntati[i]) scelti.add(elenco.get(i).id);
                    }
                    leggiCampi(); // il nome scritto finora e il leader non si perdono
                    viewModel.scegliStudenti(scelti);
                })
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    private static int quanti(boolean[] spuntati) {
        int n = 0;
        for (boolean spuntato : spuntati) {
            if (spuntato) n++;
        }
        return n;
    }

    private void chiediEliminazione() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.gruppo_elimina_titolo)
                .setMessage(R.string.gruppo_elimina_messaggio)
                .setPositiveButton(R.string.elimina, (d, i) -> viewModel.elimina(gruppoId))
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    @Override
    public void onPause() {
        leggiCampi(); // così ruotando lo schermo non si perde niente
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
