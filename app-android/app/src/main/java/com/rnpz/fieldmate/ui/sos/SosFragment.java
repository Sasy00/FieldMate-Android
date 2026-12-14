package com.rnpz.fieldmate.ui.sos;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.databinding.FragmentSosBinding;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.servizi.SosManager;
import com.rnpz.fieldmate.ui.Formato;

/** Schermata rossa dell'SOS (mockup i). */
public class SosFragment extends Fragment {

    private FragmentSosBinding binding;
    private SosViewModel viewModel;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentSosBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(SosViewModel.class);

        binding.pulsanteAnnulla.setOnClickListener(v -> viewModel.annulla());
        binding.pulsanteChiama.setOnClickListener(v -> chiama112());
        binding.pulsanteSms.setOnClickListener(v -> apriMessaggi());
        binding.pulsanteChiudi.setOnClickListener(v -> chiudi());
        // il tasto «indietro» durante il conto alla rovescia vale come «Annulla»
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (viewModel.fase().getValue() == SosViewModel.Fase.CONTO_ALLA_ROVESCIA) viewModel.annulla();
                else chiudi();
            }
        });

        viewModel.secondi().observe(getViewLifecycleOwner(), s -> binding.testoSecondi.setText(String.valueOf(s)));
        viewModel.fase().observe(getViewLifecycleOwner(), this::mostraFase);
        viewModel.esito().observe(getViewLifecycleOwner(), e -> mostraFase(viewModel.fase().getValue()));
        viewModel.posizione.observe(getViewLifecycleOwner(), p -> mostraCosaInviamo());
        viewModel.docenti.observe(getViewLifecycleOwner(), n -> mostraCosaInviamo());
        viewModel.sessione.observe(getViewLifecycleOwner(), s -> mostraCosaInviamo());
        viewModel.chiama112().observe(getViewLifecycleOwner(), evento -> {
            if (evento.prendi() != null) chiama112();
        });
    }

    private void mostraFase(SosViewModel.Fase fase) {
        if (fase == null) return;
        boolean conto = fase == SosViewModel.Fase.CONTO_ALLA_ROVESCIA || fase == SosViewModel.Fase.PREPARAZIONE;
        binding.testoSecondi.setVisibility(conto ? View.VISIBLE : View.GONE);
        binding.pulsanteAnnulla.setVisibility(conto ? View.VISIBLE : View.GONE);
        binding.caricamento.setVisibility(fase == SosViewModel.Fase.INVIO ? View.VISIBLE : View.GONE);
        boolean finito = fase == SosViewModel.Fase.INVIATO || fase == SosViewModel.Fase.GIA_INVIATO;
        binding.pulsanteChiama.setVisibility(finito ? View.VISIBLE : View.GONE);
        binding.pulsanteChiudi.setVisibility(finito ? View.VISIBLE : View.GONE);
        binding.pulsanteSms.setVisibility(View.GONE);

        switch (fase) {
            case PREPARAZIONE:
            case CONTO_ALLA_ROVESCIA:
                binding.testoMessaggio.setText(getString(R.string.sos_conto, SosViewModel.SECONDI));
                break;
            case INVIO:
                binding.testoMessaggio.setText(R.string.sos_invio);
                break;
            case GIA_INVIATO:
                binding.testoMessaggio.setText(R.string.sos_gia_inviato);
                break;
            case ANNULLATO:
                Toast.makeText(requireContext(), R.string.sos_annullato, Toast.LENGTH_SHORT).show();
                chiudi();
                break;
            case INVIATO:
                mostraEsito(viewModel.esito().getValue());
                break;
        }
    }

    private void mostraEsito(SosManager.Esito esito) {
        if (esito == null) return;
        String testo;
        if (esito.docenti == 0) {
            testo = getString(R.string.sos_nessun_docente);
        } else if (esito.smsInviati == esito.docenti) {
            testo = getResources().getQuantityString(R.plurals.sos_sms_inviati, esito.smsInviati, esito.smsInviati);
        } else {
            // senza permesso o senza SIM: si apre l'app dei messaggi con il testo già scritto
            testo = getString(esito.permessoSms ? R.string.sos_sms_non_riusciti : R.string.sos_sms_senza_permesso);
            binding.pulsanteSms.setVisibility(View.VISIBLE);
        }
        binding.testoMessaggio.setText(testo);
    }

    private void mostraCosaInviamo() {
        Posizione p = viewModel.posizione.getValue();
        SessioneEntity s = viewModel.sessione.getValue();
        Integer docenti = viewModel.docenti.getValue();
        StringBuilder testo = new StringBuilder();
        testo.append(p != null
                ? getString(R.string.sos_posizione, Formato.coordinate(p.lat, p.lon), Formato.accuratezza(p.accuratezza))
                : getString(R.string.sos_posizione_assente));
        if (s != null) {
            testo.append('\n').append(s.nomeCompleto());
            if (s.gruppo_nome != null) testo.append(" · ").append(getString(R.string.sos_gruppo, s.gruppo_nome));
        }
        int n = docenti != null ? docenti : 0;
        testo.append('\n').append(getResources().getQuantityString(R.plurals.sos_docenti, n, n));
        binding.testoCosaInviamo.setText(testo);
    }

    /** Apre il telefono con il 112 già composto (basta premere il tasto verde). */
    private void chiama112() {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.rubrica_non_supportato, Toast.LENGTH_LONG).show();
        }
    }

    /** Apre l'app dei messaggi con i numeri dei docenti e il testo dell'SOS. */
    private void apriMessaggi() {
        SosManager.Esito esito = viewModel.esito().getValue();
        if (esito == null || esito.numeriDocenti.isEmpty()) return;
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + TextUtils.join(";", esito.numeriDocenti)));
        intent.putExtra("sms_body", esito.testoSms);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.rubrica_non_supportato, Toast.LENGTH_LONG).show();
        }
    }

    /** Torna alla schermata precedente (una sola volta, anche se chiamato due volte). */
    private void chiudi() {
        NavDestination corrente = NavHostFragment.findNavController(this).getCurrentDestination();
        if (corrente != null && corrente.getId() == R.id.sosFragment) NavHostFragment.findNavController(this).navigateUp();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
