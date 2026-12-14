// Controller delle escursioni: elenco, pacchetto offline e avanzamento dei gruppi.
const escursioniService = require('../services/escursioniService');
const { ErroreApi } = require('../errori');

// Legge :id dall'indirizzo e controlla che sia un numero intero positivo.
function idEscursione(req) {
  const id = Number(req.params.id);
  if (!Number.isInteger(id) || id <= 0) throw new ErroreApi(400, 'Identificativo di escursione non valido');
  return id;
}

// GET /api/escursioni
async function elenco(req, res) {
  res.json(await escursioniService.elenco(req.utente));
}

// GET /api/escursioni/:id/pacchetto
async function pacchetto(req, res) {
  res.json(await escursioniService.pacchetto(req.utente, idEscursione(req)));
}

// GET /api/escursioni/:id/avanzamento  (solo docenti)
async function avanzamento(req, res) {
  res.json(await escursioniService.avanzamento(req.utente, idEscursione(req)));
}

module.exports = { elenco, pacchetto, avanzamento };
