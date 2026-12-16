// Escursioni assegnate, pacchetto offline e avanzamento dei gruppi (RF03, RF04, RF05, RF28).
const { prisma } = require('../prisma');
const { ErroreApi } = require('../errori');
const { verificaPartecipazione } = require('./permessi');

// orario_rientro è una colonna «time»: Prisma la restituisce come data del 1970, a noi serve «17:30»
const ora = (t) => (t ? t.toISOString().slice(11, 16) : null);

function formaEscursione(e) {
  return { id: e.id, nome: e.nome, tipo: e.tipo, data: e.data.getTime(), orario_rientro: ora(e.orario_rientro) };
}

// la più recente per prima
const perData = (a, b) => b.data - a.data || b.id - a.id;

// Escursioni dell'utente: per lo studente anche il suo gruppo e il leader.
async function elenco(utente) {
  if (utente.ruolo === 'studente') {
    const righe = await prisma.appartenenza.findMany({
      where: { utente_id: utente.id },
      include: { gruppo: { include: { escursione: true } } },
    });
    return righe.map((a) => ({
      ...formaEscursione(a.gruppo.escursione),
      gruppo_id: a.gruppo.id,
      gruppo_nome: a.gruppo.nome,
      leader_id: a.gruppo.leader_id,
    })).sort(perData);
  }
  const righe = await prisma.escursione_docente.findMany({ where: { docente_id: utente.id }, include: { escursione: true } });
  return righe.map((d) => formaEscursione(d.escursione)).sort(perData);
}

// Pacchetto offline: tutto ciò che serve sul campo senza rete (RF05): configurazione, punti, specie, contatti.
async function pacchetto(utente, escursioneId) {
  const { gruppo } = await verificaPartecipazione(utente, escursioneId);
  const studente = utente.ruolo === 'studente';

  const escursione = await prisma.escursione.findUnique({ where: { id: escursioneId } });
  if (!escursione) throw new ErroreApi(404, 'Escursione inesistente');
  const attivita = await prisma.attivita.findMany({
    where: { escursione_id: escursioneId },
    orderBy: { id: 'asc' },
    include: { configurazioni: { orderBy: { versione: 'desc' }, take: 1 } }, // solo la configurazione più recente
  });
  // i punti riservati non partono mai verso i telefoni degli studenti (D5, Sezione 3.2)
  const punti = await prisma.punto_campionamento.findMany({
    where: { escursione_id: escursioneId, ...(studente ? { riservato: false } : {}) },
    orderBy: { codice: 'asc' },
  });
  const contatti = await prisma.contatto_emergenza.findMany({ where: { escursione_id: escursioneId }, orderBy: { id: 'asc' } });
  // catalogo delle specie: solo la versione più recente
  const ultima = await prisma.specie.aggregate({ _max: { versione_catalogo: true } });
  const specie = await prisma.specie.findMany({
    where: { versione_catalogo: ultima._max.versione_catalogo ?? -1 },
    orderBy: { nome_accettato: 'asc' },
  });
  const membri = gruppo ? await prisma.appartenenza.count({ where: { gruppo_id: gruppo.id } }) : 0;

  const attivitaConConfig = attivita.filter((a) => a.configurazioni.length > 0);
  // la versione del pacchetto cresce quando il docente pubblica una nuova configurazione
  const versionePacchetto = Math.max(0, ...attivitaConConfig.map((a) => a.configurazioni[0].versione));

  return {
    escursione: { ...formaEscursione(escursione), versione_pacchetto: versionePacchetto },
    gruppo: gruppo ? { id: gruppo.id, nome: gruppo.nome, leader_id: gruppo.leader_id, membri } : null,
    // campi e regole sono JSON: sul telefono si salvano come testo (colonne TEXT di Room)
    attivita: attivitaConConfig.map((a) => ({
      id: a.id,
      escursione_id: a.escursione_id,
      disciplina: a.disciplina,
      nome: a.nome,
      versione_config: a.configurazioni[0].versione,
      campi: JSON.stringify(a.configurazioni[0].campi),
      regole_visibilita: JSON.stringify(a.configurazioni[0].regole_visibilita),
    })),
    punti: punti.map((p) => ({ id: p.id, escursione_id: p.escursione_id, codice: p.codice, descrizione: p.descrizione, lat: p.lat, lon: p.lon })),
    contatti: contatti.map((c) => ({ id: c.id, escursione_id: c.escursione_id, nome: c.nome, ruolo: c.ruolo, telefono: c.telefono })),
    specie: specie.map((s) => ({ id: s.id, nome_accettato: s.nome_accettato, famiglia: s.famiglia, versione_catalogo: s.versione_catalogo })),
  };
}

// Avanzamento dei gruppi per l'area docente: quante bozze, consegnate e pubblicate (mockup j del D5).
async function avanzamento(utente, escursioneId) {
  await verificaPartecipazione(utente, escursioneId);
  const gruppi = await prisma.gruppo.findMany({
    where: { escursione_id: escursioneId },
    orderBy: { nome: 'asc' },
    include: { rilevazioni: { select: { stato: true, ricevuta_il: true } } },
  });
  return gruppi.map((g) => {
    const conta = (stato) => g.rilevazioni.filter((r) => r.stato === stato).length;
    const ricezioni = g.rilevazioni.map((r) => r.ricevuta_il.getTime());
    return {
      gruppo_id: g.id,
      gruppo: g.nome,
      bozze: conta('bozza'),
      consegnate: conta('consegnata'),
      restituite: conta('restituita'),
      pubblicate: conta('pubblicata'),
      ultima_sync: ricezioni.length ? Math.max(...ricezioni) : null,
    };
  });
}

module.exports = { elenco, pacchetto, avanzamento };
