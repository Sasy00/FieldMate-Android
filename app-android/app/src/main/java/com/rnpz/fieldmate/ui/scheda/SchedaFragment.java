package com.rnpz.fieldmate.ui.scheda;

import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.DigitsKeyListener;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.rnpz.fieldmate.BuildConfig;
import com.rnpz.fieldmate.FieldMateApp;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.FotoEntity;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SpecieEntity;
import com.rnpz.fieldmate.databinding.DialogoGiacituraBinding;
import com.rnpz.fieldmate.databinding.DialogoTestoBinding;
import com.rnpz.fieldmate.databinding.FragmentSchedaBinding;
import com.rnpz.fieldmate.databinding.ItemCampoSceltaBinding;
import com.rnpz.fieldmate.databinding.ItemCampoTestoBinding;
import com.rnpz.fieldmate.databinding.ItemElementoBinding;
import com.rnpz.fieldmate.databinding.ItemFotoBinding;
import com.rnpz.fieldmate.databinding.ItemParametroBinding;
import com.rnpz.fieldmate.dominio.CampiScheda;
import com.rnpz.fieldmate.dominio.Configurazione;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.servizi.Immagini;
import com.rnpz.fieldmate.ui.Colori;
import com.rnpz.fieldmate.ui.Formato;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scheda di una rilevazione (mockup d, e, f). I campi si creano dalla configurazione dell'attività
 * (il docente decide quali sono e quali sono obbligatori). Ogni campo si salva sul telefono appena
 * lo si lascia (o con «Fatto» sulla tastiera, o uscendo dalla schermata): non serve un pulsante «Salva».
 * Chi non è il leader vede tutto in sola lettura (CR-01).
 */
public class SchedaFragment extends Fragment {

    /** scala di Braun-Blanquet usata se la configurazione non ne indica una */
    private static final List<String> SCALA_PREDEFINITA = Arrays.asList("r", "+", "1", "2", "3", "4", "5");
    private static final String[] TIPI_GIACITURA = {"strato", "faglia", "frattura", "scistosità", "altro"};

    private FragmentSchedaBinding binding;
    private SchedaViewModel viewModel;
    private SchedaViewModel.Vista vista;

    /** righe dei campi creati dalla configurazione, per codice */
    private final Map<String, RigaCampo> righeCampi = new LinkedHashMap<>();
    private final Map<String, RigaParametro> righeParametri = new LinkedHashMap<>();
    /** attività per cui sono state create le righe (-1 = nessuna) */
    private int campiCreatiPer = -1;

    private final Map<Integer, String> nomiSpecie = new HashMap<>();
    private List<PuntoCampionamentoEntity> punti = new ArrayList<>();
    private final Map<String, Bitmap> miniature = new HashMap<>();

    /** Fotocamera di sistema: salva la foto nel file preparato dal ViewModel. */
    private final ActivityResultLauncher<Uri> fotocamera = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), this::fotoRicevuta);

    /** Argomenti di navigazione per aprire la scheda di una rilevazione. */
    public static Bundle argomenti(String rilevazioneId) {
        Bundle b = new Bundle();
        b.putString(SchedaViewModel.ARG_ID, rilevazioneId);
        return b;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentSchedaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(SchedaViewModel.class);
        campiCreatiPer = -1;

        binding.barra.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.pulsantePosizione.setOnClickListener(v -> viewModel.usaPosizioneAttuale());
        binding.pulsanteGiacitura.setOnClickListener(v -> apriDialogoGiacitura());
        binding.pulsanteFoto.setOnClickListener(v -> scattaFoto());
        binding.pulsanteConsegna.setOnClickListener(v -> chiediConsegna());
        binding.pulsanteRestituisci.setOnClickListener(v -> chiediRestituzione());
        binding.pulsantePubblica.setOnClickListener(v -> chiediPubblicazione());
        binding.testoPunto.setOnItemClickListener((padre, riga, posizione, id) -> {
            if (posizione < punti.size()) viewModel.impostaPuntoCampionamento(punti.get(posizione));
        });
        preparaRicercaSpecie();

        viewModel.vista.observe(getViewLifecycleOwner(), this::mostra);
        viewModel.puntiCampionamento.observe(getViewLifecycleOwner(), this::mostraPunti);
        viewModel.posizione.observe(getViewLifecycleOwner(), this::mostraGpsAttuale);
        viewModel.catalogo().observe(getViewLifecycleOwner(), this::mostraCatalogo);
        viewModel.messaggio().observe(getViewLifecycleOwner(), evento -> {
            String testo = evento.prendi();
            if (testo != null) Snackbar.make(binding.getRoot(), testo, Snackbar.LENGTH_LONG).show();
        });
        viewModel.chiudi().observe(getViewLifecycleOwner(), evento -> {
            if (evento.prendi() == null) return;
            Toast.makeText(requireContext(), R.string.scheda_non_disponibile, Toast.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).navigateUp();
        });
    }

    /** Uscendo dalla schermata si salva anche il campo che si stava scrivendo. */
    @Override
    public void onPause() {
        salvaTutto();
        super.onPause();
    }

    private void salvaTutto() {
        for (RigaCampo riga : righeCampi.values()) riga.salva();
        for (RigaParametro riga : righeParametri.values()) riga.salva();
    }

    // ---------------------------------------------------------------- disegno della scheda

    private void mostra(SchedaViewModel.Vista v) {
        vista = v;
        RilevazioneEntity r = v.completa.rilevazione;
        String disciplina = v.attivita.disciplina;
        boolean modificabile = v.solaLettura == null;

        binding.barra.setTitle(Formato.disciplina(disciplina) + (v.punto != null ? " · " + v.punto.codice : ""));
        binding.barra.setSubtitle(v.attivita.nome);
        binding.barraDisciplina.setBackgroundColor(ContextCompat.getColor(requireContext(), Colori.disciplina(disciplina)));

        // etichette in cima
        binding.etichettaGruppo.setText(r.gruppo_nome);
        binding.etichettaOra.setText(Formato.ora(r.creata_il));
        binding.etichettaGps.setText(etichettaPosizione(r));
        binding.etichettaStato.setText(Formato.stato(r.stato));
        Colori.etichettaStato(binding.etichettaStato, r.stato);

        // avvisi
        mostraTesto(binding.testoSolaLettura, v.solaLettura);
        mostraTesto(binding.testoCommento, Formato.vuoto(r.commento_docente) ? null
                : getString(R.string.scheda_commento_docente, r.commento_docente));
        mostraTesto(binding.testoMancanti, modificabile && !v.mancanti.isEmpty()
                ? getResources().getQuantityString(R.plurals.scheda_mancano, v.mancanti.size(), v.mancanti.size(),
                TextUtils.join(", ", v.mancanti))
                : null);

        // posizione e punto di campionamento
        binding.testoPosizione.setText(descriviPosizione(r));
        binding.pulsantePosizione.setVisibility(modificabile ? View.VISIBLE : View.GONE);
        boolean chimica = AttivitaEntity.CHIMICA.equals(disciplina);
        // un'escursione creata dal docente può non avere punti: in quel caso la configurazione non lo chiede
        boolean conPunto = chimica && (v.configurazione.punto_obbligatorio || v.punto != null);
        binding.campoPunto.setVisibility(conPunto ? View.VISIBLE : View.GONE);
        binding.campoPunto.setEnabled(modificabile);
        binding.testoPunto.setText(v.punto != null ? etichettaPunto(v.punto) : "", false);

        // campi della configurazione
        binding.titoloCampi.setText(chimica ? R.string.scheda_misure : R.string.scheda_campi);
        if (campiCreatiPer != v.attivita.id) creaCampi(v);
        for (RigaCampo riga : righeCampi.values()) {
            riga.aggiorna(CampiScheda.leggi(v.completa, riga.campo.codice), modificabile);
        }
        for (RigaParametro riga : righeParametri.values()) {
            riga.aggiorna(v.completa.misura(riga.parametro.codice), modificabile);
        }

        // elenchi
        binding.sezioneGiaciture.setVisibility(AttivitaEntity.GEOLOGIA.equals(disciplina) ? View.VISIBLE : View.GONE);
        binding.pulsanteGiacitura.setVisibility(modificabile ? View.VISIBLE : View.GONE);
        mostraGiaciture(v.completa.giaciture, modificabile);
        binding.sezioneSpecie.setVisibility(AttivitaEntity.BOTANICA.equals(disciplina) ? View.VISIBLE : View.GONE);
        binding.campoCercaSpecie.setVisibility(modificabile ? View.VISIBLE : View.GONE);
        mostraSpecie(v.completa.specie, modificabile);
        mostraFoto(v.completa.foto);
        binding.pulsanteFoto.setVisibility(modificabile ? View.VISIBLE : View.GONE);

        binding.testoSalvato.setText(getString(R.string.scheda_salvato, Formato.ora(r.modificata_il)));

        // azioni in fondo
        binding.pulsanteConsegna.setVisibility(!v.docente && modificabile ? View.VISIBLE : View.GONE);
        binding.pulsanteConsegna.setText(v.mancanti.isEmpty() ? getString(R.string.scheda_consegna)
                : getResources().getQuantityString(R.plurals.scheda_consegna_mancanti, v.mancanti.size(), v.mancanti.size()));
        boolean daRivedere = v.docente && RilevazioneEntity.CONSEGNATA.equals(r.stato);
        binding.sezioneDocente.setVisibility(daRivedere ? View.VISIBLE : View.GONE);
    }

    /** Mostra il riquadro con il testo, oppure lo nasconde se il testo è null. */
    private static void mostraTesto(TextView riquadro, String testo) {
        riquadro.setText(testo);
        riquadro.setVisibility(testo == null ? View.GONE : View.VISIBLE);
    }

    private String etichettaPosizione(RilevazioneEntity r) {
        if (r.lat == null) return getString(R.string.scheda_senza_posizione);
        if (Posizione.MANUALE.equals(r.fonte_posizione)) return getString(R.string.scheda_posizione_manuale);
        if (Posizione.NON_ATTENDIBILE.equals(r.fonte_posizione)) return getString(R.string.scheda_posizione_simulata);
        return "GPS " + Formato.accuratezza(r.accuratezza_m);
    }

    private String descriviPosizione(RilevazioneEntity r) {
        if (r.lat == null || r.lon == null) return getString(R.string.scheda_nessuna_posizione);
        StringBuilder testo = new StringBuilder(Formato.coordinate(r.lat, r.lon));
        if (r.quota != null) testo.append(" · ").append(Formato.quota(r.quota));
        testo.append('\n').append(etichettaPosizione(r));
        return testo.toString();
    }

    private void mostraGpsAttuale(Posizione p) {
        binding.pulsantePosizione.setText(p == null ? getString(R.string.scheda_usa_gps)
                : getString(R.string.scheda_usa_gps_accuratezza, Formato.accuratezza(p.accuratezza)));
    }

    // ---------------------------------------------------------------- punti di campionamento (chimica)

    private void mostraPunti(List<PuntoCampionamentoEntity> elenco) {
        punti = elenco != null ? elenco : new ArrayList<>();
        List<String> etichette = new ArrayList<>();
        for (PuntoCampionamentoEntity p : punti) etichette.add(etichettaPunto(p));
        binding.testoPunto.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, etichette));
    }

    private static String etichettaPunto(PuntoCampionamentoEntity p) {
        return p.descrizione != null ? p.codice + " · " + p.descrizione : p.codice;
    }

    // ---------------------------------------------------------------- campi creati dalla configurazione

    private void creaCampi(SchedaViewModel.Vista v) {
        campiCreatiPer = v.attivita.id;
        binding.contenitoreCampi.removeAllViews();
        righeCampi.clear();
        righeParametri.clear();
        LayoutInflater inflater = getLayoutInflater();
        if (AttivitaEntity.CHIMICA.equals(v.attivita.disciplina)) {
            for (Configurazione.Parametro p : v.configurazione.parametri) {
                ItemParametroBinding b = ItemParametroBinding.inflate(inflater, binding.contenitoreCampi, false);
                righeParametri.put(p.codice, new RigaParametro(p, b));
                binding.contenitoreCampi.addView(b.getRoot());
            }
            return;
        }
        for (Configurazione.Campo c : v.configurazione.campi) {
            RigaCampo riga;
            if (Configurazione.Campo.SCELTA.equals(c.tipo)) {
                ItemCampoSceltaBinding b = ItemCampoSceltaBinding.inflate(inflater, binding.contenitoreCampi, false);
                riga = new RigaCampo(c, b.campo, b.testo);
            } else {
                ItemCampoTestoBinding b = ItemCampoTestoBinding.inflate(inflater, binding.contenitoreCampi, false);
                riga = new RigaCampo(c, b.campo, b.testo);
            }
            righeCampi.put(c.codice, riga);
            binding.contenitoreCampi.addView(riga.contenitore);
        }
    }

    /** Etichetta del campo con l'asterisco se è obbligatorio. */
    private static String etichetta(String testo, boolean obbligatorio) {
        return obbligatorio ? testo + " *" : testo;
    }

    /** Un campo della scheda di geologia o botanica (testo, numero o scelta). */
    private class RigaCampo {
        final Configurazione.Campo campo;
        final TextInputLayout contenitore;
        final EditText testo;
        /** ultimo valore arrivato dal database: serve a non cancellare quello che l'utente sta scrivendo */
        private String ultimoDalDatabase;

        RigaCampo(Configurazione.Campo campo, TextInputLayout contenitore, EditText testo) {
            this.campo = campo;
            this.contenitore = contenitore;
            this.testo = testo;
            contenitore.setHint(etichetta(campo.etichetta, campo.obbligatorio));
            if (!Formato.vuoto(campo.unita)) contenitore.setSuffixText(campo.unita);

            if (testo instanceof AutoCompleteTextView) {
                // scelta: si salva appena si tocca un'opzione
                AutoCompleteTextView scelta = (AutoCompleteTextView) testo;
                scelta.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, campo.opzioni));
                scelta.setOnItemClickListener((padre, vista, posizione, id) -> salva());
                return;
            }
            if (Configurazione.Campo.NUMERO.equals(campo.tipo)) {
                // tastiera numerica che accetta anche la virgola
                testo.setKeyListener(DigitsKeyListener.getInstance("0123456789.,-"));
                testo.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
                if (campo.dominio != null && campo.dominio.size() == 2) {
                    contenitore.setHelperText(getString(R.string.scheda_intervallo,
                            Formato.numero(campo.dominio.get(0)), Formato.numero(campo.dominio.get(1))));
                }
            } else if (!"note".equals(campo.codice)) {
                testo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            }
            testo.setOnFocusChangeListener((v, conFocus) -> {
                if (!conFocus) salva();
            });
            testo.setOnEditorActionListener((v, azione, evento) -> {
                if (azione == EditorInfo.IME_ACTION_DONE) salva();
                return false; // la tastiera si chiude da sola
            });
        }

        void aggiorna(Object valore, boolean modificabile) {
            String t = Formato.testoCampo(valore);
            if (!t.equals(ultimoDalDatabase)) {
                ultimoDalDatabase = t;
                if (!testo.hasFocus()) {
                    if (testo instanceof AutoCompleteTextView) ((AutoCompleteTextView) testo).setText(t, false);
                    else testo.setText(t);
                    mostraErrore(contenitore, null);
                }
            }
            contenitore.setEnabled(modificabile);
        }

        void salva() {
            if (binding == null || !contenitore.isEnabled()) return;
            mostraErrore(contenitore, viewModel.salvaCampo(campo.codice, String.valueOf(testo.getText())));
        }
    }

    /** La misura di un parametro di chimica, con la nota se il valore è fuori dall'intervallo operativo. */
    private class RigaParametro {
        final Configurazione.Parametro parametro;
        final ItemParametroBinding b;
        private String ultimoValore;
        private String ultimaNota;

        RigaParametro(Configurazione.Parametro parametro, ItemParametroBinding b) {
            this.parametro = parametro;
            this.b = b;
            b.campoValore.setHint(etichetta(parametro.etichetta, parametro.obbligatorio));
            if (!Formato.vuoto(parametro.unita)) b.campoValore.setSuffixText(parametro.unita);
            b.testoValore.setOnFocusChangeListener((v, conFocus) -> {
                if (!conFocus) salva();
            });
            b.testoNota.setOnFocusChangeListener((v, conFocus) -> {
                if (!conFocus) salva();
            });
            b.testoValore.setOnEditorActionListener((v, azione, evento) -> {
                if (azione == EditorInfo.IME_ACTION_DONE) salva();
                return false;
            });
            b.testoNota.setOnEditorActionListener((v, azione, evento) -> {
                if (azione == EditorInfo.IME_ACTION_DONE) salva();
                return false;
            });
        }

        void aggiorna(MisuraChimicaEntity m, boolean modificabile) {
            String valore = m != null ? Formato.numero(m.valore) : "";
            String nota = m != null && m.nota != null ? m.nota : "";
            if (!valore.equals(ultimoValore)) {
                ultimoValore = valore;
                if (!b.testoValore.hasFocus()) {
                    b.testoValore.setText(valore);
                    mostraErrore(b.campoValore, null);
                }
            }
            if (!nota.equals(ultimaNota)) {
                ultimaNota = nota;
                if (!b.testoNota.hasFocus()) b.testoNota.setText(nota);
            }
            boolean fuori = m != null && MisuraChimicaEntity.FUORI_RANGE.equals(m.flag_qualita);
            b.campoValore.setHelperText(fuori ? getString(R.string.scheda_fuori_range_salvato) : null);
            if (fuori || !nota.isEmpty()) b.campoNota.setVisibility(View.VISIBLE);
            b.campoValore.setEnabled(modificabile);
            b.campoNota.setEnabled(modificabile);
        }

        void salva() {
            if (binding == null || !b.campoValore.isEnabled()) return;
            String nota = String.valueOf(b.testoNota.getText());
            SchedaViewModel.EsitoMisura esito = viewModel.salvaMisura(parametro.codice,
                    String.valueOf(b.testoValore.getText()), nota);
            mostraErrore(b.campoValore, esito.errore);
            boolean conNota = esito.serveNota || !nota.trim().isEmpty();
            b.campoNota.setVisibility(conNota ? View.VISIBLE : View.GONE);
        }
    }

    // ---------------------------------------------------------------- giaciture (geologia)

    private void mostraGiaciture(List<GiacituraEntity> giaciture, boolean modificabile) {
        binding.elencoGiaciture.removeAllViews();
        for (GiacituraEntity g : giaciture) {
            ItemElementoBinding riga = ItemElementoBinding.inflate(getLayoutInflater(), binding.elencoGiaciture, false);
            riga.testoTitolo.setText(getString(R.string.giacitura_valori, Formato.numero(g.direzione), Formato.numero(g.inclinazione)));
            String tipo = g.tipo != null ? Formato.maiuscola(g.tipo) : "";
            String convenzione = g.convenzione != null ? g.convenzione.replace('_', '/') : "";
            riga.testoDettaglio.setText(tipo.isEmpty() ? convenzione : tipo + " · " + convenzione);
            riga.pulsanteElimina.setVisibility(modificabile ? View.VISIBLE : View.GONE);
            riga.pulsanteElimina.setOnClickListener(v -> viewModel.eliminaGiacitura(g.id));
            binding.elencoGiaciture.addView(riga.getRoot());
        }
        if (giaciture.isEmpty()) aggiungiVuoto(binding.elencoGiaciture, R.string.scheda_nessuna_giacitura);
    }

    private void apriDialogoGiacitura() {
        DialogoGiacituraBinding d = DialogoGiacituraBinding.inflate(getLayoutInflater());
        d.testoTipo.setSimpleItems(TIPI_GIACITURA);
        d.testoTipo.setText(TIPI_GIACITURA[0], false);
        AlertDialog dialogo = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.scheda_aggiungi_giacitura)
                .setView(d.getRoot())
                .setPositiveButton(R.string.aggiungi, null) // il clic è gestito sotto: con errori la finestra resta aperta
                .setNegativeButton(R.string.annulla, null)
                .show();
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            SchedaViewModel.EsitoGiacitura esito = viewModel.aggiungiGiacitura(String.valueOf(d.testoTipo.getText()),
                    String.valueOf(d.testoDirezione.getText()), String.valueOf(d.testoInclinazione.getText()));
            mostraErrore(d.campoDirezione, esito.direzione);
            mostraErrore(d.campoInclinazione, esito.inclinazione);
            if (esito.valida()) dialogo.dismiss();
        });
    }

    // ---------------------------------------------------------------- specie (botanica)

    private void preparaRicercaSpecie() {
        binding.testoCercaSpecie.setOnItemClickListener((padre, riga, posizione, id) -> {
            SpecieEntity specie = (SpecieEntity) padre.getItemAtPosition(posizione);
            binding.testoCercaSpecie.setText("");
            scegliAbbondanza(specie);
        });
    }

    private void mostraCatalogo(List<SpecieEntity> catalogo) {
        nomiSpecie.clear();
        if (catalogo == null) return;
        for (SpecieEntity s : catalogo) nomiSpecie.put(s.id, s.nome_accettato);
        // ArrayAdapter filtra le specie che iniziano (o hanno una parola che inizia) con il testo scritto
        binding.testoCercaSpecie.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, catalogo));
        if (vista != null) mostraSpecie(vista.completa.specie, vista.solaLettura == null);
    }

    private void scegliAbbondanza(SpecieEntity specie) {
        List<String> scala = vista != null && !vista.configurazione.scala_abbondanza.isEmpty()
                ? vista.configurazione.scala_abbondanza : SCALA_PREDEFINITA;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.scheda_abbondanza_di, specie.nome_accettato))
                .setItems(scala.toArray(new String[0]), (d, scelta) -> viewModel.aggiungiSpecie(specie, scala.get(scelta)))
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    private void mostraSpecie(List<OsservazioneSpecieEntity> specie, boolean modificabile) {
        binding.elencoSpecie.removeAllViews();
        for (OsservazioneSpecieEntity o : specie) {
            ItemElementoBinding riga = ItemElementoBinding.inflate(getLayoutInflater(), binding.elencoSpecie, false);
            String nome = o.specie_id != null ? nomiSpecie.get(o.specie_id) : o.nome_provvisorio;
            riga.testoTitolo.setText(nome != null ? nome : getString(R.string.scheda_specie_sconosciuta));
            riga.testoDettaglio.setText(getString(R.string.scheda_abbondanza, o.abbondanza));
            riga.pulsanteElimina.setVisibility(modificabile ? View.VISIBLE : View.GONE);
            riga.pulsanteElimina.setOnClickListener(v -> viewModel.eliminaSpecie(o.id));
            binding.elencoSpecie.addView(riga.getRoot());
        }
        if (specie.isEmpty()) aggiungiVuoto(binding.elencoSpecie, R.string.scheda_nessuna_specie);
    }

    // ---------------------------------------------------------------- foto

    private void scattaFoto() {
        File file = viewModel.nuovoFileFoto();
        if (file == null) {
            Toast.makeText(requireContext(), R.string.foto_errore, Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = FileProvider.getUriForFile(requireContext(), BuildConfig.APPLICATION_ID + ".fileprovider", file);
        try {
            fotocamera.launch(uri);
        } catch (ActivityNotFoundException e) {
            viewModel.fotoScattata(false, null);
            Toast.makeText(requireContext(), R.string.foto_nessuna_fotocamera, Toast.LENGTH_LONG).show();
        }
    }

    /** Foto scattata: si chiede una nota (facoltativa), poi si salva. */
    private void fotoRicevuta(boolean riuscita) {
        if (!riuscita || !viewModel.fotoInAttesa()) {
            viewModel.fotoScattata(false, null);
            return;
        }
        DialogoTestoBinding d = DialogoTestoBinding.inflate(getLayoutInflater());
        d.campo.setHint(getString(R.string.foto_nota));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.foto_salva)
                .setView(d.getRoot())
                .setPositiveButton(R.string.salva, (dialogo, i) -> viewModel.fotoScattata(true, String.valueOf(d.testo.getText())))
                .setNegativeButton(R.string.foto_senza_nota, (dialogo, i) -> viewModel.fotoScattata(true, null))
                .setOnCancelListener(dialogo -> viewModel.fotoScattata(true, null))
                .show();
    }

    private void mostraFoto(List<FotoEntity> foto) {
        binding.elencoFoto.removeAllViews();
        for (FotoEntity f : foto) {
            ItemFotoBinding riga = ItemFotoBinding.inflate(getLayoutInflater(), binding.elencoFoto, false);
            riga.testoNota.setText(f.nota != null ? f.nota : "");
            riga.immagine.setImageResource(R.drawable.ic_foto); // segnaposto finché la miniatura non è pronta
            caricaMiniatura(f, riga);
            binding.elencoFoto.addView(riga.getRoot());
        }
        if (foto.isEmpty()) aggiungiVuoto(binding.elencoFoto, R.string.scheda_nessuna_foto);
    }

    /** Le miniature si preparano in background e restano in memoria finché la schermata è aperta. */
    private void caricaMiniatura(FotoEntity f, ItemFotoBinding riga) {
        Bitmap pronta = miniature.get(f.id);
        if (pronta != null) {
            riga.immagine.setImageBitmap(pronta);
            return;
        }
        if (Formato.vuoto(f.percorso_locale)) return; // foto di un altro telefono: è solo sul server
        File file = new File(f.percorso_locale);
        FieldMateApp app = FieldMateApp.da(requireContext());
        app.inRete(() -> { // esecutore in background (qui per leggere il file, non per la rete)
            Bitmap miniatura = Immagini.miniatura(file, 224);
            if (miniatura == null) return;
            app.sulPrincipale(() -> {
                miniature.put(f.id, miniatura);
                if (binding != null) riga.immagine.setImageBitmap(miniatura);
            });
        });
    }

    private void aggiungiVuoto(ViewGroup elenco, int testo) {
        TextView vuoto = new TextView(requireContext());
        vuoto.setText(testo);
        vuoto.setTextColor(ContextCompat.getColor(requireContext(), R.color.testo_secondario));
        vuoto.setPadding(0, 0, 0, 8);
        elenco.addView(vuoto);
    }

    // ---------------------------------------------------------------- consegna e revisione

    private void chiediConsegna() {
        salvaTutto(); // prima si salva il campo che si stava scrivendo
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.scheda_consegna_titolo)
                .setMessage(R.string.scheda_consegna_messaggio)
                .setPositiveButton(R.string.scheda_consegna, (d, i) -> viewModel.consegna())
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    private void chiediRestituzione() {
        DialogoTestoBinding d = DialogoTestoBinding.inflate(getLayoutInflater());
        d.campo.setHint(getString(R.string.docente_commento));
        AlertDialog dialogo = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.docente_restituisci)
                .setMessage(R.string.docente_restituisci_messaggio)
                .setView(d.getRoot())
                .setPositiveButton(R.string.docente_restituisci, null)
                .setNegativeButton(R.string.annulla, null)
                .show();
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String commento = String.valueOf(d.testo.getText()).trim();
            if (commento.isEmpty()) {
                d.campo.setError(getString(R.string.docente_commento_obbligatorio));
                return;
            }
            viewModel.restituisci(commento);
            dialogo.dismiss();
        });
    }

    private void chiediPubblicazione() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.docente_pubblica)
                .setMessage(R.string.docente_pubblica_messaggio)
                .setPositiveButton(R.string.docente_pubblica, (d, i) -> viewModel.pubblica())
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    /** Mostra l'errore sotto il campo; con null lo toglie senza lasciare lo spazio vuoto. */
    private static void mostraErrore(TextInputLayout campo, @Nullable String errore) {
        campo.setError(errore);
        campo.setErrorEnabled(errore != null);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        righeCampi.clear();
        righeParametri.clear();
        binding = null;
    }
}
