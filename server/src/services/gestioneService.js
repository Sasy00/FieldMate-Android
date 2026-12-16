// Gestione dell'escursione da parte del docente (RF03, RF04; UC02, UC03 del D3): creare, modificare ed eliminare
// un'escursione, comporre i gruppi e scegliere il leader.
//
// Regole:
//   - gestisce un'escursione solo un docente assegnato; chi la crea è assegnato in automatico;
//   - un gruppo ha da 1 a 7 studenti e un leader che ne fa parte (D5, Figura 8);
//   - uno studente sta in un solo gruppo per escursione;
//   - non si elimina ciò che contiene già dei dati raccolti sul campo (risposta 409).
const { prisma, Prisma } = require('../prisma');
const { ErroreApi } = require('../errori');
const { ATTIVITA_STANDARD, VISIBILITA } = require('../configurazioni');
const { verificaPartecipazione } = require('./permessi');
const { nuovoSeq } = require('./rilevazioni');

const MAX_STUDENTI = 7;

// Esegue le scritture in una transazione: o riescono tutte o nessuna.
// I vincoli del database sono l'ultima difesa quando due docenti salvano nello stesso momento.
async function scrivi(operazione) {
  try {
    return await prisma.$transaction(operazione);
  } catch (e) {
    // P2002: valore doppio; P2003: riga ancora usata da un'altra tabella; P2025: riga non più esistente;
    // P2034: due transazioni in conflitto
    if (e instanceof Prisma.PrismaClientKnownRequestError && ['P2002', 'P2003', 'P2025', 'P2034'].includes(e.code)) {
      throw new ErroreApi(409, 'I dati sono cambiati nel frattempo: ricarica e riprova');
    }
    throw e;
  }
}

// ---------------------------------------------------------------- letture

// Utenti attivi con un ruolo, per scegliere i docenti dell'escursione o gli studenti dei gruppi.
async function utenti(ruolo) {
  return prisma.utente.findMany({
    where: { ruolo, attivo: true },
    select: { id: true, nome: true, cognome: true, email: true },
    orderBy: [{ cognome: 'asc' }, { nome: 'asc' }, { email: 'asc' }],
  });
}

// Tutto ciò che il docente può modificare: dati dell'escursione, discipline, docenti e gruppi con gli studenti.
async function dettaglio(utente, escursioneId) {
  await verificaPartecipazione(utente, escursioneId);
  const e = await prisma.escursione.findUnique({
    where: { id: escursioneId },
    include: {
      anno: true,
      attivita: { orderBy: { id: 'asc' } },
      docenti: true,
      gruppi: {
        orderBy: { nome: 'asc' },
        include: { membri: { include: { utente: { select: { id: true, nome: true, cognome: true, email: true } } } } },
      },
    },
  });
  if (!e) throw new ErroreApi(404, 'Escursione inesistente');
  return {
    id: e.id,
    nome: e.nome,
    tipo: e.tipo,
    data: e.data.getTime(),
    orario_rientro: e.orario_rientro ? e.orario_rientro.toISOString().slice(11, 16) : null,
    anno: e.anno.etichetta,
    discipline: [...new Set(e.attivita.map((a) => a.disciplina))],
    docenti: e.docenti.map((d) => d.docente_id),
    gruppi: e.gruppi.map((g) => ({
      id: g.id,
      nome: g.nome,
      leader_id: g.leader_id,
      studenti: g.membri.map((m) => m.utente)
        .sort((a, b) => a.cognome.localeCompare(b.cognome, 'it') || a.nome.localeCompare(b.nome, 'it')),
    })),
  };
}

// ---------------------------------------------------------------- escursione

// Anno accademico della data: comincia a ottobre (15 giugno 2027 → «2026/27»).
function annoAccademico(data) {
  const inizio = data.getUTCMonth() >= 9 ? data.getUTCFullYear() : data.getUTCFullYear() - 1;
  return `${inizio}/${String((inizio + 1) % 100).padStart(2, '0')}`;
}

// Docenti da assegnare: quelli scelti più chi sta salvando, che non può togliersi da solo.
async function docentiScelti(tx, utente, ids) {
  const unici = [...new Set([utente.id, ...ids])];
  const docenti = await tx.utente.findMany({ where: { id: { in: unici }, ruolo: 'docente', attivo: true } });
  if (docenti.length !== unici.length) throw new ErroreApi(422, 'Uno dei docenti scelti non esiste');
  return docenti;
}

// La rubrica segue i docenti assegnati: l'SOS manda gli SMS ai contatti con ruolo «Docente» (RF31, RF32).
async function aggiornaRubrica(tx, escursioneId, docenti) {
  await tx.contatto_emergenza.deleteMany({ where: { escursione_id: escursioneId, ruolo: 'Docente' } });
  await tx.contatto_emergenza.createMany({
    data: docenti.filter((d) => d.telefono).map((d) => ({
      escursione_id: escursioneId, nome: `${d.nome} ${d.cognome}`, ruolo: 'Docente', telefono: d.telefono,
    })),
  });
}

// Crea l'attività di una disciplina con la sua scheda standard.
async function aggiungiDisciplina(tx, escursioneId, disciplina) {
  const standard = ATTIVITA_STANDARD[disciplina];
  let { campi } = standard;
  if (disciplina === 'chimica') {
    // il punto di campionamento si può chiedere solo se l'escursione ne ha; altrimenti basta la posizione
    const punti = await tx.punto_campionamento.count({ where: { escursione_id: escursioneId, riservato: false } });
    if (punti === 0) campi = { ...campi, punto_obbligatorio: false, posizione_obbligatoria: true };
  }
  await tx.attivita.create({
    data: {
      escursione_id: escursioneId,
      disciplina,
      nome: standard.nome,
      configurazioni: { create: { versione: 1, campi, regole_visibilita: VISIBILITA[disciplina] } },
    },
  });
}

// Colonne dell'escursione a partire dai dati già controllati dal controller.
async function colonne(tx, dati) {
  const etichetta = annoAccademico(dati.data);
  const anno = await tx.anno_accademico.upsert({ where: { etichetta }, create: { etichetta }, update: {} });
  return {
    anno_id: anno.id,
    nome: dati.nome,
    tipo: dati.tipo,
    data: dati.data,
    orario_rientro: new Date(`1970-01-01T${dati.orario_rientro}:00Z`),
  };
}

async function crea(utente, dati) {
  const id = await scrivi(async (tx) => {
    const docenti = await docentiScelti(tx, utente, dati.docenti);
    const escursione = await tx.escursione.create({
      data: { ...(await colonne(tx, dati)), docenti: { create: docenti.map((d) => ({ docente_id: d.id })) } },
    });
    await tx.contatto_emergenza.create({
      data: { escursione_id: escursione.id, nome: 'Numero unico di emergenza', ruolo: 'Emergenze', telefono: '112' },
    });
    await aggiornaRubrica(tx, escursione.id, docenti);
    for (const disciplina of dati.discipline) await aggiungiDisciplina(tx, escursione.id, disciplina);
    return escursione.id;
  });
  return dettaglio(utente, id);
}

async function modifica(utente, escursioneId, dati) {
  await verificaPartecipazione(utente, escursioneId);
  await scrivi(async (tx) => {
    const docenti = await docentiScelti(tx, utente, dati.docenti);
    // per primo l'aggiornamento della riga: la blocca, così due salvataggi contemporanei vanno in fila
    await tx.escursione.update({ where: { id: escursioneId }, data: await colonne(tx, dati) });

    await tx.escursione_docente.deleteMany({ where: { escursione_id: escursioneId } });
    await tx.escursione_docente.createMany({ data: docenti.map((d) => ({ escursione_id: escursioneId, docente_id: d.id })) });
    await aggiornaRubrica(tx, escursioneId, docenti);

    // discipline: si tolgono solo quelle senza rilevazioni, si aggiungono quelle nuove
    const attuali = await tx.attivita.findMany({
      where: { escursione_id: escursioneId }, include: { _count: { select: { rilevazioni: true } } },
    });
    for (const a of attuali.filter((x) => !dati.discipline.includes(x.disciplina))) {
      if (a._count.rilevazioni > 0) throw new ErroreApi(409, `Non si può togliere ${a.disciplina}: ci sono già delle rilevazioni`);
      await tx.attivita.delete({ where: { id: a.id } });
    }
    for (const disciplina of dati.discipline) {
      if (!attuali.some((a) => a.disciplina === disciplina)) await aggiungiDisciplina(tx, escursioneId, disciplina);
    }
  });
  return dettaglio(utente, escursioneId);
}

// Elimina l'escursione con gruppi, attività, punti e rubrica (il database li cancella a cascata).
async function elimina(utente, escursioneId) {
  await verificaPartecipazione(utente, escursioneId);
  await scrivi(async (tx) => {
    const gruppi = await tx.gruppo.findMany({ where: { escursione_id: escursioneId }, select: { id: true } });
    if (await haDatiDalCampo(tx, gruppi.map((g) => g.id))) {
      throw new ErroreApi(409, 'Non si può eliminare: i gruppi hanno già registrato dei dati');
    }
    await tx.escursione.delete({ where: { id: escursioneId } });
  });
}

// ---------------------------------------------------------------- gruppi

// true se i gruppi hanno già rilevazioni, SOS o check-in: in quel caso non si eliminano.
async function haDatiDalCampo(tx, gruppiId) {
  const where = { gruppo_id: { in: gruppiId } };
  return (await tx.rilevazione.count({ where })) > 0
    || (await tx.evento_sos.count({ where })) > 0
    || (await tx.check_in.count({ where })) > 0;
}

// Controlla nome, studenti e leader; gruppoId è null per un gruppo nuovo.
async function controllaGruppo(tx, escursioneId, gruppoId, dati) {
  if (dati.studenti.length > MAX_STUDENTI) throw new ErroreApi(422, `Un gruppo può avere al massimo ${MAX_STUDENTI} studenti`);
  if (!dati.studenti.includes(dati.leader_id)) throw new ErroreApi(422, 'Il leader deve essere uno studente del gruppo');

  const altri = { escursione_id: escursioneId, ...(gruppoId ? { id: { not: gruppoId } } : {}) };
  const omonimo = await tx.gruppo.findFirst({ where: { ...altri, nome: { equals: dati.nome, mode: 'insensitive' } } });
  if (omonimo) throw new ErroreApi(409, `Esiste già un gruppo «${omonimo.nome}»`);

  const studenti = await tx.utente.count({ where: { id: { in: dati.studenti }, ruolo: 'studente', attivo: true } });
  if (studenti !== dati.studenti.length) throw new ErroreApi(422, 'Uno degli studenti scelti non esiste');
  const occupato = await tx.appartenenza.findFirst({
    where: { utente_id: { in: dati.studenti }, gruppo: altri }, include: { utente: true, gruppo: true },
  });
  if (occupato) {
    throw new ErroreApi(409, `${occupato.utente.nome} ${occupato.utente.cognome} è già nel gruppo ${occupato.gruppo.nome}`);
  }
}

const righeMembri = (escursioneId, gruppoId, studenti) =>
  studenti.map((id) => ({ utente_id: id, gruppo_id: gruppoId, escursione_id: escursioneId }));

async function creaGruppo(utente, escursioneId, dati) {
  await verificaPartecipazione(utente, escursioneId);
  return scrivi(async (tx) => {
    await controllaGruppo(tx, escursioneId, null, dati);
    const gruppo = await tx.gruppo.create({ data: { escursione_id: escursioneId, nome: dati.nome, leader_id: dati.leader_id } });
    await tx.appartenenza.createMany({ data: righeMembri(escursioneId, gruppo.id, dati.studenti) });
    return { id: gruppo.id };
  });
}

// Gruppo esistente, dopo aver controllato che il docente gestisca la sua escursione.
async function gruppoDelDocente(utente, gruppoId) {
  const gruppo = await prisma.gruppo.findUnique({ where: { id: gruppoId } });
  if (!gruppo) throw new ErroreApi(404, 'Gruppo inesistente');
  await verificaPartecipazione(utente, gruppo.escursione_id);
  return gruppo;
}

async function modificaGruppo(utente, gruppoId, dati) {
  const { escursione_id: escursioneId, nome: nomePrima } = await gruppoDelDocente(utente, gruppoId);
  return scrivi(async (tx) => {
    await controllaGruppo(tx, escursioneId, gruppoId, dati);
    // per primo l'aggiornamento della riga: la blocca, così due salvataggi contemporanei vanno in fila
    await tx.gruppo.update({ where: { id: gruppoId }, data: { nome: dati.nome, leader_id: dati.leader_id } });
    await tx.appartenenza.deleteMany({ where: { gruppo_id: gruppoId } });
    await tx.appartenenza.createMany({ data: righeMembri(escursioneId, gruppoId, dati.studenti) });
    if (dati.nome !== nomePrima) {
      // i telefoni salvano il nome del gruppo in ogni rilevazione: con un nuovo seq le ricevono di nuovo
      const rilevazioni = await tx.rilevazione.findMany({ where: { gruppo_id: gruppoId }, select: { id: true } });
      for (const r of rilevazioni) await nuovoSeq(tx, r.id);
    }
    return { id: gruppoId };
  });
}

async function eliminaGruppo(utente, gruppoId) {
  await gruppoDelDocente(utente, gruppoId);
  await scrivi(async (tx) => {
    if (await haDatiDalCampo(tx, [gruppoId])) {
      throw new ErroreApi(409, 'Non si può eliminare: il gruppo ha già registrato dei dati');
    }
    await tx.gruppo.delete({ where: { id: gruppoId } });
  });
}

module.exports = { utenti, dettaglio, crea, modifica, elimina, creaGruppo, modificaGruppo, eliminaGruppo };
