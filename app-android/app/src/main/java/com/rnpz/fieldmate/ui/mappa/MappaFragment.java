package com.rnpz.fieldmate.ui.mappa;

import android.Manifest;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.rnpz.fieldmate.FieldMateApp;
import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.entita.AttivitaEntity;
import com.rnpz.fieldmate.dati.entita.PuntoCampionamentoEntity;
import com.rnpz.fieldmate.dati.entita.SessioneEntity;
import com.rnpz.fieldmate.databinding.FragmentMappaBinding;
import com.rnpz.fieldmate.dominio.Posizione;
import com.rnpz.fieldmate.ui.Colori;
import com.rnpz.fieldmate.ui.Formato;
import com.rnpz.fieldmate.ui.scheda.SchedaFragment;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.widget.ArrayAdapter;
/**
 * Mappa (mockup c, RF06–RF08). Mostra la posizione GPS, i punti di campionamento e le rilevazioni.
 * Il leader registra un nuovo punto con «Nuova rilevazione» (posizione GPS) oppure tenendo premuto
 * sulla mappa (posizione indicata a mano). Toccando un punto di campionamento si vedono le sue misure.
 * Le tessere di OpenStreetMap già viste restano nella cache e si vedono anche senza rete.
 */
public class MappaFragment extends Fragment {

    /** centro iniziale se non ci sono ancora né GPS né punti (Passo Rolle) */
    private static final GeoPoint CENTRO_PREDEFINITO = new GeoPoint(46.30, 11.77);
    private static final double ZOOM_INIZIALE = 15.0;

    private FragmentMappaBinding binding;
    private MappaViewModel viewModel;
    private final List<Marker> segnaposto = new ArrayList<>();
    private Marker marcatorePosizione;
    private boolean centrata;
    private boolean permessoChiesto;
    private SessioneEntity sessione;
    private List<AttivitaEntity> attivita = Collections.emptyList();
    private List<PuntoCampionamentoEntity> puntiCampionamento = Collections.emptyList();

    private final ActivityResultLauncher<String[]> richiestaPosizione = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), risultato -> {
                if (Boolean.TRUE.equals(risultato.get(Manifest.permission.ACCESS_FINE_LOCATION))) {
                    viewModel.permessoPosizioneConcesso();
                } else {
                    binding.testoGps.setText(R.string.mappa_permesso_negato);
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle stato) {
        binding = FragmentMappaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle stato) {
        viewModel = new ViewModelProvider(this).get(MappaViewModel.class);
        preparaMappa();

        binding.pulsanteNuova.setOnClickListener(v -> scegliAttivita(viewModel.posizione.getValue()));
        binding.pulsanteCentra.setOnClickListener(v -> centraSullaPosizione());

        viewModel.sessione.observe(getViewLifecycleOwner(), s -> {
            sessione = s;
            boolean leader = s != null && s.isLeader();
            boolean studente = s != null && !s.isDocente();
            binding.pulsanteNuova.setVisibility(leader ? View.VISIBLE : View.GONE);
            binding.testoSolaLettura.setVisibility(studente && !leader ? View.VISIBLE : View.GONE);
            if (s != null && s.escursione_id != null) chiediPermessoPosizione();
        });
        viewModel.sottotitolo().observe(getViewLifecycleOwner(), binding.barra::setSubtitle);
        viewModel.attivita.observe(getViewLifecycleOwner(), a -> attivita = a != null ? a : Collections.emptyList());
        viewModel.puntiCampionamento.observe(getViewLifecycleOwner(),
                p -> puntiCampionamento = p != null ? p : Collections.emptyList());
        viewModel.punti.observe(getViewLifecycleOwner(), this::disegnaSegnaposto);
        viewModel.posizione.observe(getViewLifecycleOwner(), this::mostraPosizione);
        viewModel.daInviare.observe(getViewLifecycleOwner(), n -> {
            int quante = n != null ? n : 0;
            binding.testoCoda.setText(quante > 0 ? getString(R.string.mappa_da_inviare, quante) : getString(R.string.mappa_tutto_inviato));
            binding.testoCoda.setTextColor(ContextCompat.getColor(requireContext(), quante > 0 ? R.color.avviso_scuro : R.color.verde_scuro));
        });
        viewModel.apri().observe(getViewLifecycleOwner(), evento -> {
            String id = evento.prendi();
            if (id != null) NavHostFragment.findNavController(this).navigate(R.id.schedaFragment, SchedaFragment.argomenti(id));
        });
        viewModel.misureDelPunto().observe(getViewLifecycleOwner(), evento -> {
            String[] titoloETesto = evento.prendi();
            if (titoloETesto == null) return;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(titoloETesto[0])
                    .setMessage(titoloETesto[1])
                    .setPositiveButton(R.string.chiudi, null)
                    .show();
        });
        viewModel.messaggio().observe(getViewLifecycleOwner(), evento -> {
            String testo = evento.prendi();
            if (testo != null) Snackbar.make(binding.getRoot(), testo, Snackbar.LENGTH_LONG).show();
        });
    }

    // ---------------------------------------------------------------- mappa

    private void preparaMappa() {
        binding.mappa.setTileSource(TileSourceFactory.MAPNIK);
        binding.mappa.setMultiTouchControls(true);
        binding.mappa.getController().setZoom(ZOOM_INIZIALE);
        binding.mappa.getController().setCenter(CENTRO_PREDEFINITO);
        // pressione lunga: il leader registra un punto nella posizione indicata a mano
        binding.mappa.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                if (sessione == null || !sessione.isLeader()) return false;
                scegliAttivita(Posizione.manuale(p.getLatitude(), p.getLongitude()));
                return true;
            }
        }));
    }

    private void disegnaSegnaposto(List<PuntoMappa> punti) {
        binding.mappa.getOverlays().removeAll(segnaposto);
        segnaposto.clear();
        if (punti == null) return;
        for (PuntoMappa p : punti) {
            Marker m = new Marker(binding.mappa);
            m.setPosition(new GeoPoint(p.lat, p.lon));
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            m.setTitle(p.etichetta);
            m.setIcon(iconaSegnaposto(p));
            m.setOnMarkerClickListener((marker, mappa) -> {
                toccato(p);
                return true;
            });
            segnaposto.add(m);
        }
        binding.mappa.getOverlays().addAll(segnaposto);
        if (!centrata && !punti.isEmpty() && viewModel.posizione.getValue() == null) {
            binding.mappa.getController().setCenter(new GeoPoint(punti.get(0).lat, punti.get(0).lon));
        }
        binding.mappa.invalidate();
    }

    /** Segnaposto colorato: verde acqua per i punti del docente, colore della disciplina per le rilevazioni. */
    private Drawable iconaSegnaposto(PuntoMappa p) {
        Drawable icona = ContextCompat.getDrawable(requireContext(), R.drawable.ic_segnaposto);
        if (icona == null) return null;
        icona = icona.mutate();
        int colore;
        if (p.tipo == PuntoMappa.Tipo.PUNTO_CAMPIONAMENTO) colore = R.color.chimica;
        else if (p.altroGruppo) colore = R.color.altro_gruppo;
        else colore = Colori.disciplina(p.disciplina);
        icona.setTint(ContextCompat.getColor(requireContext(), colore));
        return icona;
    }

    private void toccato(PuntoMappa p) {
        if (p.tipo == PuntoMappa.Tipo.PUNTO_CAMPIONAMENTO) {
            viewModel.chiediMisureDelPunto(p);
        } else if (p.soloPosizione) {
            Toast.makeText(requireContext(), p.etichetta + " · " + p.descrizione, Toast.LENGTH_SHORT).show();
        } else {
            NavHostFragment.findNavController(this).navigate(R.id.schedaFragment, SchedaFragment.argomenti(p.rilevazioneId));
        }
    }

    private void mostraPosizione(Posizione p) {
        if (p == null) return;
        GeoPoint punto = new GeoPoint(p.lat, p.lon);
        if (marcatorePosizione == null) {
            marcatorePosizione = new Marker(binding.mappa);
            marcatorePosizione.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.punto_posizione));
            marcatorePosizione.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            marcatorePosizione.setTitle(getString(R.string.mappa_tu_sei_qui));
            marcatorePosizione.setOnMarkerClickListener((marker, mappa) -> true);
            binding.mappa.getOverlays().add(marcatorePosizione);
        }
        marcatorePosizione.setPosition(punto);
        if (!centrata) {
            centrata = true;
            binding.mappa.getController().animateTo(punto);
        }

        StringBuilder testo = new StringBuilder(getString(R.string.mappa_accuratezza));
        testo.append(' ').append(Formato.accuratezza(p.accuratezza));
        if (p.quota != null) testo.append(" · quota ").append(Formato.quota(p.quota));
        if (Posizione.NON_ATTENDIBILE.equals(p.fonte)) testo.append('\n').append(getString(R.string.mappa_simulata));
        else if (p.imprecisa()) testo.append('\n').append(getString(R.string.mappa_imprecisa));
        binding.testoGps.setText(testo);
        boolean avviso = p.imprecisa() || Posizione.NON_ATTENDIBILE.equals(p.fonte);
        binding.testoGps.setTextColor(ContextCompat.getColor(requireContext(), avviso ? R.color.avviso_scuro : R.color.testo));
        binding.mappa.invalidate();
    }

    private void centraSullaPosizione() {
        Posizione p = viewModel.posizione.getValue();
        if (p == null) {
            Toast.makeText(requireContext(), R.string.mappa_attesa_gps, Toast.LENGTH_SHORT).show();
            return;
        }
        binding.mappa.getController().animateTo(new GeoPoint(p.lat, p.lon));
    }

    private void chiediPermessoPosizione() {
        if (permessoChiesto || FieldMateApp.da(requireContext()).posizioneProvider().permessoConcesso()) return;
        permessoChiesto = true;
        richiestaPosizione.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    // ---------------------------------------------------------------- registrazione di un nuovo punto (leader)

    /** Primo passo: quale attività? */
    private void scegliAttivita(@Nullable Posizione posizione) {
        if (attivita.isEmpty()) {
            Toast.makeText(requireContext(), R.string.mappa_nessuna_attivita, Toast.LENGTH_SHORT).show();
            return;
        }
        String[] nomi = new String[attivita.size()];
        for (int i = 0; i < nomi.length; i++) {
            AttivitaEntity a = attivita.get(i);
            nomi[i] = Formato.disciplina(a.disciplina) + " · " + a.nome;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.mappa_scegli_attivita)
                //.setItems(nomi, (dialogo, scelta) -> attivitaScelta(attivita.get(scelta), posizione))
                .setAdapter(new ArrayAdapter<>(requireContext(), R.layout.item_scelta, R.id.testoScelta, nomi), (dialogo, scelta) -> attivitaScelta(attivita.get(scelta), posizione))
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    /** Secondo passo: per la chimica serve il punto di campionamento; per le altre basta la posizione. */
    private void attivitaScelta(AttivitaEntity a, @Nullable Posizione posizione) {
        if (AttivitaEntity.CHIMICA.equals(a.disciplina) && !puntiCampionamento.isEmpty()) {
            scegliPunto(a, posizione);
            return;
        }
        if (posizione == null) {
            Toast.makeText(requireContext(), R.string.mappa_serve_posizione, Toast.LENGTH_LONG).show();
            return;
        }
        registra(a, posizione, null);
    }

    /** Punti di campionamento, dal più vicino. */
    private void scegliPunto(AttivitaEntity a, @Nullable Posizione posizione) {
        List<PuntoCampionamentoEntity> ordinati = new ArrayList<>(puntiCampionamento);
        if (posizione != null) {
            Collections.sort(ordinati, (p1, p2) -> Float.compare(distanza(posizione, p1), distanza(posizione, p2)));
        }
        String[] nomi = new String[ordinati.size()];
        for (int i = 0; i < nomi.length; i++) {
            PuntoCampionamentoEntity p = ordinati.get(i);
            nomi[i] = p.codice + (p.descrizione != null ? " · " + p.descrizione : "")
                    + (posizione != null ? " (" + Math.round(distanza(posizione, p)) + " m)" : "");
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.mappa_scegli_punto)
                //.setItems(nomi, (dialogo, scelta) -> {
                .setAdapter(new ArrayAdapter<>(requireContext(), R.layout.item_scelta, R.id.testoScelta, nomi), (dialogo, scelta) -> {
                    PuntoCampionamentoEntity p = ordinati.get(scelta);
                    // senza GPS si usa la posizione nota del punto, segnata come manuale
                    registra(a, posizione != null ? posizione : Posizione.manuale(p.lat, p.lon), p.id);
                })
                .setNegativeButton(R.string.annulla, null)
                .show();
    }

    private void registra(AttivitaEntity a, Posizione posizione, Integer puntoId) {
        if (posizione.imprecisa()) {
            Toast.makeText(requireContext(), getString(R.string.mappa_registrata_imprecisa,
                    Formato.accuratezza(posizione.accuratezza)), Toast.LENGTH_LONG).show();
        }
        viewModel.registraPunto(a, posizione, puntoId);
    }

    private static float distanza(Posizione da, PuntoCampionamentoEntity a) {
        float[] risultato = new float[1];
        Location.distanceBetween(da.lat, da.lon, a.lat, a.lon, risultato);
        return risultato[0];
    }

    // ---------------------------------------------------------------- ciclo di vita della mappa (osmdroid)

    @Override
    public void onResume() {
        super.onResume();
        binding.mappa.onResume();
    }

    @Override
    public void onPause() {
        binding.mappa.onPause();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        binding.mappa.onDetach();
        super.onDestroyView();
        binding = null;
        segnaposto.clear();
        marcatorePosizione = null;
        centrata = false;
    }
}
