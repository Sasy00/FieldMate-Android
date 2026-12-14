package com.rnpz.fieldmate.ui.login;

import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.rnpz.fieldmate.databinding.FragmentLoginBinding;

/** Schermata di accesso (mockup a). */
public class LoginFragment extends Fragment {

    /**
     * Da Android 17 (API 37) un'app può parlare con un indirizzo della rete locale (il PC con il server
     * durante lo sviluppo, 10.0.2.2 dall'emulatore) solo con questo permesso. Lo si chiede al momento
     * dell'accesso; se l'utente rifiuta si prova comunque (un server pubblico non ne ha bisogno).
     */
    private static final String PERMESSO_RETE_LOCALE = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final int ANDROID_17 = 37;

    private FragmentLoginBinding binding;
    private LoginViewModel viewModel;

    private final ActivityResultLauncher<String> richiestaReteLocale =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concesso -> eseguiAccesso());

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        binding.pulsanteAccedi.setOnClickListener(v -> accedi());
        binding.testoPassword.setOnEditorActionListener((v, azione, evento) -> {
            if (azione == EditorInfo.IME_ACTION_DONE) {
                accedi();
                return true;
            }
            return false;
        });

        viewModel.inCorso().observe(getViewLifecycleOwner(), inCorso -> {
            binding.pulsanteAccedi.setEnabled(!inCorso);
            binding.caricamento.setVisibility(inCorso ? View.VISIBLE : View.GONE);
        });
        viewModel.errore().observe(getViewLifecycleOwner(), errore -> {
            binding.testoErrore.setText(errore);
            binding.testoErrore.setVisibility(errore == null ? View.GONE : View.VISIBLE);
        });
    }

    private void accedi() {
        boolean serveIlPermesso = Build.VERSION.SDK_INT >= ANDROID_17
                && ContextCompat.checkSelfPermission(requireContext(), PERMESSO_RETE_LOCALE)
                != PackageManager.PERMISSION_GRANTED;
        if (serveIlPermesso) richiestaReteLocale.launch(PERMESSO_RETE_LOCALE); // poi eseguiAccesso()
        else eseguiAccesso();
    }

    private void eseguiAccesso() {
        if (binding == null) return;
        String email = String.valueOf(binding.testoEmail.getText());
        String password = String.valueOf(binding.testoPassword.getText());
        viewModel.accedi(email, password);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
