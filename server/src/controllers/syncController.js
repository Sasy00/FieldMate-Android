// Controller della sincronizzazione: POST /api/sync/push e GET /api/sync/pull.
const syncService = require('../services/syncService');
const { ErroreApi } = require('../errori');

const MASSIMO_ELEMENTI = 50; // il telefono invia la coda a blocchi di 50 (D5, Sezione 3.2)

// POST /api/sync/push  { elementi: [ { id_modifica, tipo, versione_base, rilevazione | evento_sos } ] }
// Risposta: { risultati: [ { id_modifica, esito: 'applicata' | 'rifiutata', versione, stato, motivo } ] }
async function push(req, res) {
  const elementi = (req.body || {}).elementi;
  if (!Array.isArray(elementi)) throw new ErroreApi(400, 'Serve un elenco di elementi');
  if (elementi.length > MASSIMO_ELEMENTI) throw new ErroreApi(400, `Al massimo ${MASSIMO_ELEMENTI} elementi per richiesta`);
  res.json({ risultati: await syncService.push(req.utente, elementi) });
}

// GET /api/sync/pull?escursione=1&dopo=0
// Risposta: { cursore, rilevazioni: [ ... ], rimosse: [ id ] }
async function pull(req, res) {
  const escursione = Number(req.query.escursione);
  const dopo = Number(req.query.dopo || 0);
  if (!Number.isInteger(escursione) || escursione <= 0) throw new ErroreApi(400, 'Parametro escursione mancante o non valido');
  if (!Number.isInteger(dopo) || dopo < 0) throw new ErroreApi(400, 'Parametro dopo non valido');
  res.json(await syncService.pull(req.utente, escursione, dopo));
}

module.exports = { push, pull };
