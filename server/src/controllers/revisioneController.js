// Controller della revisione del docente: restituzione e pubblicazione di una rilevazione consegnata.
const revisioneService = require('../services/revisioneService');
const { uuidDa } = require('./uuid');

// POST /api/rilevazioni/:id/restituisci  { commento }
async function restituisci(req, res) {
  const commento = (req.body || {}).commento;
  const testo = typeof commento === 'string' && commento.trim() ? commento.trim() : null;
  res.json(await revisioneService.restituisci(req.utente, uuidDa(req), testo));
}

// POST /api/rilevazioni/:id/pubblica
async function pubblica(req, res) {
  res.json(await revisioneService.pubblica(req.utente, uuidDa(req)));
}

module.exports = { restituisci, pubblica };
