// Lettura e scrittura di una rilevazione completa (rilevazione + scheda + elenchi), usate da sincronizzazione e revisione.
//
// Il JSON scambiato con il telefono ha la stessa forma della classe RilevazioneCompleta dell'app (D5, Figura 10):
//   { rilevazione, schedaGeologia, giaciture, schedaBotanica, specie, misure, foto }
// dentro ogni oggetto i nomi sono quelli delle colonne del database; le date viaggiano in millisecondi.

// Parti da caricare insieme alla rilevazione
const INCLUDI_PARTI = {
  gruppo: { select: { nome: true } },
  scheda_geologia: { include: { giaciture: true } },
  scheda_botanica: { include: { osservazioni: true } },
  misure: { orderBy: { misurata_il: 'asc' } },
  foto: { orderBy: { scattata_il: 'asc' } },
};

// Conversioni: date in millisecondi, Decimal di Prisma in numeri JavaScript
const ms = (d) => (d ? d.getTime() : null);
const numero = (v) => (v === null || v === undefined ? null : Number(v));
const data = (v) => (v === null || v === undefined ? null : new Date(v));

// Rilevazione completa nella forma attesa dall'app.
function formaRilevazione(r) {
  const geo = r.scheda_geologia;
  const bot = r.scheda_botanica;
  return {
    rilevazione: {
      id: r.id,
      attivita_id: r.attivita_id,
      gruppo_id: r.gruppo_id,
      gruppo_nome: r.gruppo.nome,
      autore_id: r.autore_id,
      punto_id: r.punto_id,
      lat: r.lat,
      lon: r.lon,
      quota: r.quota,
      accuratezza_m: r.accuratezza_m,
      fonte_posizione: r.fonte_posizione,
      stato: r.stato,
      versione: r.versione,
      versione_config: r.versione_config,
      commento_docente: r.commento_docente,
      solo_posizione: 0,
      creata_il: ms(r.creata_il),
      modificata_il: ms(r.modificata_il),
    },
    schedaGeologia: geo ? { rilevazione_id: r.id, litologia: geo.litologia, strutture: geo.strutture, note: geo.note } : null,
    giaciture: geo ? geo.giaciture.map((g) => ({
      id: g.id, rilevazione_id: r.id, tipo: g.tipo, direzione: numero(g.direzione), inclinazione: numero(g.inclinazione),
      convenzione: g.convenzione, fonte: g.fonte,
    })) : [],
    schedaBotanica: bot ? {
      rilevazione_id: r.id, localita: bot.localita, tipo_fisionomico: bot.tipo_fisionomico, substrato: bot.substrato,
      superficie_mq: bot.superficie_mq, esposizione: bot.esposizione, inclinazione_gradi: bot.inclinazione_gradi,
      copertura_totale: bot.copertura_totale, altezza_media_cm: bot.altezza_media_cm, note: bot.note,
    } : null,
    specie: bot ? bot.osservazioni.map((o) => ({
      id: o.id, rilevazione_id: r.id, specie_id: o.specie_id, nome_provvisorio: o.nome_provvisorio, abbondanza: o.abbondanza,
    })) : [],
    misure: r.misure.map((m) => ({
      id: m.id, rilevazione_id: r.id, parametro: m.parametro, valore: numero(m.valore), unita: m.unita, strumento: m.strumento,
      flag_qualita: m.flag_qualita, nota: m.nota, misurata_il: ms(m.misurata_il),
    })),
    // sul telefono «caricata = 1» indica che il file è già sul server
    foto: r.foto.map((f) => ({
      id: f.id, rilevazione_id: r.id, nota: f.nota, lat: f.lat, lon: f.lon, scattata_il: ms(f.scattata_il),
      caricata: f.percorso_file ? 1 : 0,
    })),
  };
}

// Rilevazione di un altro gruppo di cui lo studente può vedere solo la posizione (D5, Tabella 7: solo_posizione = 1).
function formaSoloPosizione(r) {
  const completa = formaRilevazione(r);
  const base = completa.rilevazione;
  return {
    rilevazione: {
      id: base.id, attivita_id: base.attivita_id, gruppo_id: base.gruppo_id, gruppo_nome: base.gruppo_nome,
      autore_id: base.autore_id, punto_id: base.punto_id, lat: base.lat, lon: base.lon, stato: base.stato,
      versione: base.versione, versione_config: base.versione_config, solo_posizione: 1,
      creata_il: base.creata_il, modificata_il: base.modificata_il,
    },
    schedaGeologia: null, giaciture: [], schedaBotanica: null, specie: [], misure: [], foto: [],
  };
}

// Assegna alla rilevazione un nuovo numero seq: il telefono lo usa come cursore per ricevere solo le novità.
// (All'inserimento seq prende già il valore successivo grazie al default nextval('modifica_seq').)
async function nuovoSeq(tx, rilevazioneId) {
  await tx.$executeRaw`UPDATE rilevazione SET seq = nextval('modifica_seq') WHERE id = ${rilevazioneId}::uuid`;
}

// Scrive scheda ed elenchi della disciplina. Il telefono invia sempre lo stato completo: gli elenchi
// (giaciture, specie, misure) si sostituiscono interamente, le foto si aggiungono o si aggiornano.
async function scriviParti(tx, disciplina, id, dati) {
  if (disciplina === 'geologia') {
    const s = dati.schedaGeologia || {};
    const campi = { litologia: s.litologia ?? null, strutture: s.strutture ?? null, note: s.note ?? null };
    // la scheda serve sempre: le giaciture fanno riferimento a lei
    await tx.scheda_geologia.upsert({ where: { rilevazione_id: id }, create: { rilevazione_id: id, ...campi }, update: campi });
    await tx.giacitura.deleteMany({ where: { rilevazione_id: id } });
    await tx.giacitura.createMany({
      data: (dati.giaciture || []).map((g) => ({
        id: g.id, rilevazione_id: id, tipo: g.tipo ?? null, direzione: g.direzione, inclinazione: g.inclinazione,
        convenzione: g.convenzione, fonte: g.fonte || 'manuale',
      })),
    });
  }
  if (disciplina === 'botanica') {
    const s = dati.schedaBotanica || {};
    const campi = {
      localita: s.localita ?? null, tipo_fisionomico: s.tipo_fisionomico ?? null, substrato: s.substrato ?? null,
      superficie_mq: s.superficie_mq ?? 16, esposizione: s.esposizione ?? null, inclinazione_gradi: s.inclinazione_gradi ?? null,
      copertura_totale: s.copertura_totale ?? null, altezza_media_cm: s.altezza_media_cm ?? null, note: s.note ?? null,
    };
    await tx.scheda_botanica.upsert({ where: { rilevazione_id: id }, create: { rilevazione_id: id, ...campi }, update: campi });
    await tx.osservazione_specie.deleteMany({ where: { rilevazione_id: id } });
    await tx.osservazione_specie.createMany({
      data: (dati.specie || []).map((o) => ({
        id: o.id, rilevazione_id: id, specie_id: o.specie_id ?? null, nome_provvisorio: o.nome_provvisorio ?? null,
        abbondanza: String(o.abbondanza),
      })),
    });
  }
  if (disciplina === 'chimica') {
    await tx.misura_chimica.deleteMany({ where: { rilevazione_id: id } });
    await tx.misura_chimica.createMany({
      data: (dati.misure || []).map((m) => ({
        id: m.id, rilevazione_id: id, parametro: m.parametro, valore: m.valore, unita: m.unita ?? '',
        strumento: m.strumento ?? null, flag_qualita: m.flag_qualita || 'ok', nota: m.nota ?? null,
        misurata_il: data(m.misurata_il) ?? new Date(),
      })),
    });
  }
  // foto: qui arrivano solo i metadati, il file arriva dopo con PUT /api/foto/:id
  for (const f of dati.foto || []) {
    const campi = { nota: f.nota ?? null, lat: f.lat ?? null, lon: f.lon ?? null };
    await tx.foto.upsert({
      where: { id: f.id },
      create: { id: f.id, rilevazione_id: id, scattata_il: data(f.scattata_il) ?? new Date(), ...campi },
      update: campi,
    });
  }
}

module.exports = { INCLUDI_PARTI, formaRilevazione, formaSoloPosizione, nuovoSeq, scriviParti, data };
