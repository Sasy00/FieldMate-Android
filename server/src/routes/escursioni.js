// Rotte delle escursioni (D5, Tabella 6). L'accesso è già controllato in app.js.
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const escursioniController = require('../controllers/escursioniController');

const router = express.Router();

router.get('/', escursioniController.elenco);
router.get('/:id/pacchetto', escursioniController.pacchetto);
router.get('/:id/avanzamento', richiediRuolo('docente'), escursioniController.avanzamento);

module.exports = router;
