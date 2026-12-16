package com.rnpz.fieldmate.ui.docente;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.databinding.FragmentModificaEscursioneBinding;
import com.rnpz.fieldmate.rete.Messaggi;
import com.rnpz.fieldmate.ui.Formato;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Modulo per creare o modificare un'escursione: nome, tipo, data, rientro, discipline e altri docenti. */
public class ModificaEscursioneFragment extends Fragment {

    private FragmentModificaEscursioneBinding binding;
    private ModificaEscursioneViewModel viewModel;
    /** 0 = escursione nuova */
    private int escursioneId;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentModificaEscursioneBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(ModificaEscursioneViewModel.class);
        escursioneId = requireArguments().getInt(GestioneFragment.ARG_ESCURSIONE);

        binding.barra.setTitle(escursioneId == 0 ? R.string.escursione_nuova : R.string.escursione_modifica);
        binding.barra.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.testoData.setOnClickListener(v -> scegliData());
        binding.testoRientro.setOnClickListener(v -> scegliRientro());
        binding.pulsanteSalva.setOnClickListener(v -> {
            leggiCampi();
            viewModel.salva(escursioneId);
        });

        viewModel.caricamento().observe(getViewLifecycleOwner(), c -> {
            binding.caricamento.setVisibility(c ? View.VISIBLE : View.GONE);
            binding.pulsanteSalva.setEnabled(!c);
        });
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
        viewModel.dati().observe(getViewLifecycleOwner(), this::mostra);
        viewModel.salvata().observe(getViewLifecycleOwner(), evento -> {
            Integer id = evento.prendi();
            if (id != null) chiudi(id);
        });
        viewModel.apri(escursioneId);
    }

    /** Riempie il modulo con i dati del ViewModel. */
    private void mostra(Messaggi.DatiEscursione d) {
        binding.contenuto.setVisibility(View.VISIBLE);
        binding.pulsanteSalva.setVisibility(View.VISIBLE);
        binding.testoNome.setText(d.nome);
        binding.gruppoTipo.check(Messaggi.DatiEscursione.MEZZA_GIORNATA.equals(d.tipo)
                ? R.id.sceltaMezza : R.id.sceltaIntera);
        mostraDataERientro(d);
        binding.sceltaGeologia.setChecked(d.discipline.contains(AttivitaEntity.GEOLOGIA));
        binding.sceltaBotanica.setChecked(d.discipline.contains(AttivitaEntity.BOTANICA));
        binding.sceltaChimica.setChecked(d.discipline.contains(AttivitaEntity.CHIMICA));

        binding.elencoDocenti.removeAllViews();
        for (Messaggi.Utente u : viewModel.colleghi()) {
            MaterialCheckBox scelta = new MaterialCheckBox(requireContext());
            scelta.setText(u.nomeCompleto());
            scelta.setTag(u.id);
            scelta.setMinHeight(getResources().getDimensionPixelSize(R.dimen.tocco_minimo));
            scelta.setChecked(d.docenti.contains(u.id));
            binding.elencoDocenti.addView(scelta);
        }
    }

    private void mostraDataERientro(Messaggi.DatiEscursione d) {
        if (binding == null) return;
        binding.testoData.setText(d.data != null ? Formato.dataEscursione(d.data) : "");
        binding.testoRientro.setText(d.orario_rientro);
    }

    /** Il contrario di mostra(): riporta nel ViewModel ciò che il docente ha scritto e spuntato. */
    private void leggiCampi() {
        Messaggi.DatiEscursione d = viewModel.dati().getValue();
        if (d == null) return; // dati non ancora arrivati dal server
        d.nome = String.valueOf(binding.testoNome.getText());
        d.tipo = binding.sceltaMezza.isChecked()
                ? Messaggi.DatiEscursione.MEZZA_GIORNATA : Messaggi.DatiEscursione.GIORNATA_INTERA;
        d.discipline.clear();
        if (binding.sceltaGeologia.isChecked()) d.discipline.add(AttivitaEntity.GEOLOGIA);
        if (binding.sceltaBotanica.isChecked()) d.discipline.add(AttivitaEntity.BOTANICA);
        if (binding.sceltaChimica.isChecked()) d.discipline.add(AttivitaEntity.CHIMICA);
        d.docenti.clear();
        for (int i = 0; i < binding.elencoDocenti.getChildCount(); i++) {
            CheckBox scelta = (CheckBox) binding.elencoDocenti.getChildAt(i);
            if (scelta.isChecked()) d.docenti.add((String) scelta.getTag());
        }
    }

    private void scegliData() {
        Messaggi.DatiEscursione d = viewModel.dati().getValue();
        if (d == null) return;
        Calendar c = Calendar.getInstance(); // oggi
        if (d.data != null) {
            c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            c.setTimeInMillis(d.data);
        }
        new DatePickerDialog(requireContext(), (v, anno, mese, giorno) -> {
            d.data = Formato.giorno(anno, mese, giorno);
            mostraDataERientro(d);
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void scegliRientro() {
        Messaggi.DatiEscursione d = viewModel.dati().getValue();
        if (d == null) return;
        String[] attuale = (d.orario_rientro != null ? d.orario_rientro : "17:00").split(":");
        new TimePickerDialog(requireContext(), (v, ora, minuto) -> {
            d.orario_rientro = String.format(Locale.ROOT, "%02d:%02d", ora, minuto);
            mostraDataERientro(d);
        }, Integer.parseInt(attuale[0]), Integer.parseInt(attuale[1]), true).show();
    }

    /** Dopo la creazione si passa alla gestione, per comporre subito i gruppi; dopo una modifica si torna indietro. */
    private void chiudi(int id) {
        NavController navigazione = NavHostFragment.findNavController(this);
        if (escursioneId != 0) {
            navigazione.popBackStack();
            return;
        }
        NavOptions senzaModulo = new NavOptions.Builder().setPopUpTo(R.id.modificaEscursioneFragment, true).build();
        navigazione.navigate(R.id.gestioneFragment, GestioneFragment.argomenti(id), senzaModulo);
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
