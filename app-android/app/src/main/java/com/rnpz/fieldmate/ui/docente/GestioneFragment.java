package com.rnpz.fieldmate.ui.docente;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.rnpz.fieldmate.MainActivity;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.databinding.FragmentGestioneBinding;
import com.rnpz.fieldmate.databinding.ItemElementoBinding;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Formato;

/**
 * «Gestisci escursione» (solo docenti): riepilogo dei dati, elenco dei gruppi ed eliminazione.
 * Da qui si aprono ModificaEscursioneFragment e ModificaGruppoFragment.
 */
public class GestioneFragment extends Fragment {

    static final String ARG_ESCURSIONE = "escursioneId";

    private FragmentGestioneBinding binding;
    private GestioneViewModel viewModel;
    private int escursioneId;

    public static Bundle argomenti(int escursioneId) {
        Bundle b = new Bundle();
        b.putInt(ARG_ESCURSIONE, escursioneId);
        return b;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentGestioneBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(GestioneViewModel.class);
        escursioneId = requireArguments().getInt(ARG_ESCURSIONE);
        NavController navigazione = NavHostFragment.findNavController(this);

        binding.barra.setNavigationOnClickListener(v -> navigazione.navigateUp());
        binding.pulsanteModifica.setOnClickListener(v ->
                navigazione.navigate(R.id.modificaEscursioneFragment, argomenti(escursioneId)));
        binding.pulsanteNuovoGruppo.setOnClickListener(v -> apriGruppo(0));
        binding.pulsanteElimina.setOnClickListener(v -> chiediEliminazione());

        viewModel.caricamento().observe(getViewLifecycleOwner(), c -> {
            binding.caricamento.setVisibility(c ? View.VISIBLE : View.GONE);
            binding.pulsanteElimina.setEnabled(!c);
        });
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
        viewModel.dettaglio().observe(getViewLifecycleOwner(), this::mostra);
        viewModel.eliminata().observe(getViewLifecycleOwner(), evento -> {
            Boolean restaUnaScaricata = evento.prendi();
            if (restaUnaScaricata == null) return;
            // senza un'escursione sul telefono le altre schermate sarebbero vuote: si va a sceglierne una
            if (restaUnaScaricata) navigazione.popBackStack();
            else ((MainActivity) requireActivity()).vaiAlleEscursioni();
        });
        viewModel.carica(escursioneId);
    }

    private void mostra(Messaggi.DettaglioEscursione e) {
        binding.contenuto.setVisibility(View.VISIBLE);
        binding.testoNome.setText(e.nome);
        binding.testoData.setText(getString(R.string.gestione_data, Formato.tipoEscursione(e.tipo),
                Formato.dataEscursione(e.data), e.anno));
        binding.testoRientro.setText(e.orario_rientro != null
                ? getString(R.string.rubrica_rientro, e.orario_rientro) : getString(R.string.rubrica_rientro_assente));
        StringBuilder discipline = new StringBuilder();
        for (String d : e.discipline) {
            if (discipline.length() > 0) discipline.append(" · ");
            discipline.append(Formato.disciplina(d));
        }
        binding.testoDiscipline.setText(discipline);
        binding.testoDocenti.setText(getResources().getQuantityString(R.plurals.gestione_docenti,
                e.docenti.size(), e.docenti.size()));

        binding.elencoGruppi.removeAllViews();
        binding.testoNessunGruppo.setVisibility(e.gruppi.isEmpty() ? View.VISIBLE : View.GONE);
        for (Messaggi.GruppoConStudenti g : e.gruppi) {
            ItemElementoBinding riga = ItemElementoBinding.inflate(getLayoutInflater(), binding.elencoGruppi, false);
            riga.pulsanteElimina.setVisibility(View.GONE); // il gruppo si elimina dalla sua schermata
            riga.testoTitolo.setText(g.nome);
            riga.testoDettaglio.setText(getResources().getQuantityString(R.plurals.gestione_gruppo,
                    g.studenti.size(), g.studenti.size(), nomeLeader(g)));
            riga.getRoot().setOnClickListener(v -> apriGruppo(g.id));
            binding.elencoGruppi.addView(riga.getRoot());
        }
    }

    private static String nomeLeader(Messaggi.GruppoConStudenti g) {
        for (Messaggi.Utente u : g.studenti) {
            if (u.id.equals(g.leader_id)) return u.nomeCompleto();
        }
        return "—";
    }

    private void apriGruppo(int gruppoId) {
        NavHostFragment.findNavController(this).navigate(R.id.modificaGruppoFragment,
                ModificaGruppoFragment.argomenti(escursioneId, gruppoId));
    }

    private void chiediEliminazione() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.gestione_elimina_titolo)
                .setMessage(R.string.gestione_elimina_messaggio)
                .setPositiveButton(R.string.elimina, (d, i) -> viewModel.elimina(escursioneId))
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
