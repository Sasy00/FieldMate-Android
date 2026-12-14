package com.rnpz.fieldmate.ui.rubrica;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.ContattoEmergenzaEntity;
import com.rnpz.fieldmate.databinding.FragmentRubricaBinding;
import com.rnpz.fieldmate.databinding.ItemContattoBinding;

import java.util.List;

/**
 * Rubrica di emergenza (mockup h). Chiamate e SMS usano la rete telefonica, non internet.
 * Si apre il compositore (ACTION_DIAL) invece di chiamare direttamente: così non serve il permesso
 * CALL_PHONE e l'utente vede il numero prima di chiamare.
 */
public class RubricaFragment extends Fragment {

    private FragmentRubricaBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentRubricaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        RubricaViewModel viewModel = new ViewModelProvider(this).get(RubricaViewModel.class);
        viewModel.sottotitolo().observe(getViewLifecycleOwner(), binding.barra::setSubtitle);
        viewModel.escursione().observe(getViewLifecycleOwner(), e -> binding.testoRientro.setText(
                e != null && e.orario_rientro != null
                        ? getString(R.string.rubrica_rientro, e.orario_rientro)
                        : getString(R.string.rubrica_rientro_assente)));
        viewModel.contatti.observe(getViewLifecycleOwner(), this::mostraContatti);
    }

    private void mostraContatti(List<ContattoEmergenzaEntity> contatti) {
        binding.elencoContatti.removeAllViews();
        if (contatti == null) return;
        for (ContattoEmergenzaEntity c : contatti) {
            ItemContattoBinding riga = ItemContattoBinding.inflate(getLayoutInflater(), binding.elencoContatti, false);
            riga.testoNome.setText(c.nome);
            riga.testoDettaglio.setText(c.ruolo != null ? c.ruolo + " · " + c.telefono : c.telefono);
            riga.pulsanteChiama.setOnClickListener(v -> apri(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + numero(c.telefono)))));
            // al 112 non si scrivono SMS dall'app: si chiama
            boolean numeroEmergenza = "112".equals(numero(c.telefono));
            riga.pulsanteSms.setVisibility(numeroEmergenza ? View.GONE : View.VISIBLE);
            riga.pulsanteSms.setOnClickListener(v -> apri(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + numero(c.telefono)))));
            binding.elencoContatti.addView(riga.getRoot());
        }
    }

    /** Numero senza spazi né trattini. */
    private static String numero(String telefono) {
        return telefono == null ? "" : telefono.replaceAll("[^0-9+]", "");
    }

    private void apri(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.rubrica_non_supportato, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
