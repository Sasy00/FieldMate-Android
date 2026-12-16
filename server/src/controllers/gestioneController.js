// Controller della gestione del docente: controlla il formato dei dati ricevuti, chiama il servizio e risponde.
const gestioneService = require('../services/gestioneService');
const { ErroreApi } = require('../errori');
const { ATTIVITA_STANDARD } = require('../configurazioni');
const { FORMATO_UUID } = require('./uuid');

const TIPI = ['mezza_giornata', 'giornata_intera'];
const RUOLI = ['studente', 'docente'];
const FORMATO_ORA = /^([01]\d|2[0-3]):[0-5]\d$/;

// Legge :id dall'indirizzo e controlla che sia un numero intero valido per il database.
function idDa(req) {
  const id = Number(req.params.id);
  if (!Number.isInteger(id) || id <= 0 || id > 2147483647) throw new ErroreApi(400, 'Identificativo non valido');
  return id;
}

function testo(valore, nomeCampo, massimo) {
  const pulito = typeof valore === 'string' ? valore.trim() : '';
  if (!pulito) throw new ErroreApi(422, `${nomeCampo}: campo obbligatorio`);
  if (pulito.length > massimo) throw new ErroreApi(422, `${nomeCampo}: al massimo ${massimo} caratteri`);
  return pulito;
}

// Elenco di identificativi di utenti, senza doppioni.
function elencoUuid(valore, nomeCampo) {
  if (!Array.isArray(valore) || !valore.every((x) => typeof x === 'string' && FORMATO_UUID.test(x))) {
    throw new ErroreApi(422, `${nomeCampo}: elenco non valido`);
  }
  return [...new Set(valore.map((x) => x.toLowerCase()))];
}

// { nome, tipo, data (millisecondi), orario_rientro («17:30»), discipline: [], docenti: [] }
function datiEscursione(req) {
  const c = req.body || {};
  const nome = testo(c.nome, 'Nome', 80);
  if (!TIPI.includes(c.tipo)) throw new ErroreApi(422, 'Scegli mezza giornata o giornata intera');
  const data = new Date(Number.isInteger(c.data) ? c.data : NaN);
  if (Number.isNaN(data.getTime()) || data.getUTCFullYear() < 2000 || data.getUTCFullYear() > 2100) {
    throw new ErroreApi(422, 'Scegli la data dell\'escursione');
  }
  data.setUTCHours(0, 0, 0, 0); // conta solo il giorno
  if (typeof c.orario_rientro !== 'string' || !FORMATO_ORA.test(c.orario_rientro)) {
    throw new ErroreApi(422, 'Scegli l\'orario di rientro');
  }
  if (!Array.isArray(c.discipline) || !c.discipline.length || !c.discipline.every((d) => Object.keys(ATTIVITA_STANDARD).includes(d))) {
    throw new ErroreApi(422, 'Scegli almeno una disciplina');
  }
  return {
    nome, tipo: c.tipo, data, orario_rientro: c.orario_rientro,
    discipline: [...new Set(c.discipline)], docenti: elencoUuid(c.docenti ?? [], 'Docenti'),
  };
}

// { nome, leader_id, studenti: [] }
function datiGruppo(req) {
  const c = req.body || {};
  const nome = testo(c.nome, 'Nome del gruppo', 30);
  const studenti = elencoUuid(c.studenti, 'Studenti');
  if (!studenti.length) throw new ErroreApi(422, 'Scegli almeno uno studente');
  if (typeof c.leader_id !== 'string') throw new ErroreApi(422, 'Scegli il leader del gruppo');
  return { nome, studenti, leader_id: c.leader_id.toLowerCase() };
}

// GET /api/utenti?ruolo=studente|docente
async function utenti(req, res) {
  if (!RUOLI.includes(req.query.ruolo)) throw new ErroreApi(400, 'Ruolo non valido');
  res.json(await gestioneService.utenti(req.query.ruolo));
}

// GET /api/escursioni/:id
async function dettaglio(req, res) {
  res.json(await gestioneService.dettaglio(req.utente, idDa(req)));
}

// POST /api/escursioni
async function crea(req, res) {
  res.status(201).json(await gestioneService.crea(req.utente, datiEscursione(req)));
}

// PUT /api/escursioni/:id
async function modifica(req, res) {
  res.json(await gestioneService.modifica(req.utente, idDa(req), datiEscursione(req)));
}

// DELETE /api/escursioni/:id
async function elimina(req, res) {
  await gestioneService.elimina(req.utente, idDa(req));
  res.status(204).end();
}

// POST /api/escursioni/:id/gruppi
async function creaGruppo(req, res) {
  res.status(201).json(await gestioneService.creaGruppo(req.utente, idDa(req), datiGruppo(req)));
}

// PUT /api/gruppi/:id
async function modificaGruppo(req, res) {
  res.json(await gestioneService.modificaGruppo(req.utente, idDa(req), datiGruppo(req)));
}

// DELETE /api/gruppi/:id
async function eliminaGruppo(req, res) {
  await gestioneService.eliminaGruppo(req.utente, idDa(req));
  res.status(204).end();
}

module.exports = { utenti, dettaglio, crea, modifica, elimina, creaGruppo, modificaGruppo, eliminaGruppo };
