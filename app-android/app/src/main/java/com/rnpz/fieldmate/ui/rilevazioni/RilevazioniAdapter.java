package com.rnpz.fieldmate.ui.rilevazioni;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.rnpz.fieldmate.R;
import com.rnpz.fieldmate.dati.RilevazioneRiga;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.databinding.ItemRilevazioneBinding;
import com.rnpz.fieldmate.ui.Colori;
import com.rnpz.fieldmate.ui.Formato;

/** Elenco delle rilevazioni (RecyclerView). Lo usa anche l'area docente per le rilevazioni da rivedere. */
public class RilevazioniAdapter extends ListAdapter<RilevazioneRiga, RilevazioniAdapter.Riga> {

    public interface AlTocco {
        void apri(RilevazioneRiga riga);
    }

    private final AlTocco alTocco;
    /** id del gruppo dell'utente: le rilevazioni degli altri gruppi mostrano il nome del gruppo */
    private Integer mioGruppo;

    public RilevazioniAdapter(AlTocco alTocco) {
        super(CONFRONTO);
        this.alTocco = alTocco;
    }

    @SuppressLint("NotifyDataSetChanged") // cambiando gruppo cambia il testo di tutte le righe
    public void impostaGruppo(Integer gruppoId) {
        mioGruppo = gruppoId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Riga onCreateViewHolder(@NonNull ViewGroup parent, int tipo) {
        return new Riga(ItemRilevazioneBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Riga riga, int posizione) {
        RilevazioneRiga r = getItem(posizione);
        collega(riga.binding, r, mioGruppo);
        riga.binding.getRoot().setOnClickListener(v -> alTocco.apri(r));
    }

    /** Riempie la riga con i dati della rilevazione (usato anche fuori dalla RecyclerView). */
    public static void collega(ItemRilevazioneBinding b, RilevazioneRiga riga, Integer mioGruppo) {
        Context c = b.getRoot().getContext();
        RilevazioneEntity r = riga.rilevazione;
        boolean propria = mioGruppo != null && r.gruppo_id == mioGruppo;

        Colori.colora(b.barraDisciplina, Colori.disciplina(riga.disciplina));
        String titolo = Formato.disciplina(riga.disciplina);
        if (riga.punto_codice != null) titolo += " · " + riga.punto_codice;
        if (!propria) titolo += " · " + r.gruppo_nome;
        b.testoTitolo.setText(titolo);

        String dettaglio = Formato.ora(r.creata_il);
        if (r.solo_posizione == 1) dettaglio += " · solo posizione";
        else dettaglio += " · " + Formato.elementi(riga.disciplina, riga.elementi);
        if (RilevazioneEntity.RESTITUITA.equals(r.stato)) dettaglio += " · restituita dal docente";
        b.testoDettaglio.setText(dettaglio);

        b.testoStato.setText(Formato.stato(r.stato));
        Colori.etichettaStato(b.testoStato, r.stato);

        // stato dell'invio al server (solo per le rilevazioni del proprio gruppo)
        if (riga.in_coda) {
            b.testoInvio.setText(R.string.invio_in_coda);
            b.testoInvio.setTextColor(ContextCompat.getColor(c, R.color.avviso_scuro));
        } else if (propria && r.versione == 0) {
            b.testoInvio.setText(R.string.invio_non_accettata);
            b.testoInvio.setTextColor(ContextCompat.getColor(c, R.color.sos));
        } else {
            b.testoInvio.setText(R.string.invio_inviata);
            b.testoInvio.setTextColor(ContextCompat.getColor(c, R.color.verde));
        }
        b.testoInvio.setVisibility(propria || riga.in_coda ? View.VISIBLE : View.GONE);
    }

    static class Riga extends RecyclerView.ViewHolder {
        final ItemRilevazioneBinding binding;

        Riga(ItemRilevazioneBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    /** Quando due righe sono «la stessa» e quando sono cambiate (aggiornamenti animati della lista). */
    private static final DiffUtil.ItemCallback<RilevazioneRiga> CONFRONTO = new DiffUtil.ItemCallback<RilevazioneRiga>() {
        @Override
        public boolean areItemsTheSame(@NonNull RilevazioneRiga a, @NonNull RilevazioneRiga b) {
            return a.rilevazione.id.equals(b.rilevazione.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull RilevazioneRiga a, @NonNull RilevazioneRiga b) {
            return a.rilevazione.versione == b.rilevazione.versione
                    && a.rilevazione.stato.equals(b.rilevazione.stato)
                    && a.rilevazione.modificata_il == b.rilevazione.modificata_il
                    && a.rilevazione.solo_posizione == b.rilevazione.solo_posizione
                    && a.in_coda == b.in_coda
                    && a.elementi == b.elementi;
        }
    };
}
