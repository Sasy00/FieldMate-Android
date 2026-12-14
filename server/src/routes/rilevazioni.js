// Rotte della revisione (D5, Tabella 6): restituzione e pubblicazione, solo per i docenti.
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const revisioneController = require('../controllers/revisioneController');

const router = express.Router();

router.post('/:id/restituisci', richiediRuolo('docente'), revisioneController.restituisci);
router.post('/:id/pubblica', richiediRuolo('docente'), revisioneController.pubblica);

module.exports = router;
