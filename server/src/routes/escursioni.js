// Rotte delle escursioni (D5, Tabella 6). L'accesso è già controllato in app.js.
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const escursioniController = require('../controllers/escursioniController');
const gestioneController = require('../controllers/gestioneController');

const router = express.Router();

router.get('/', escursioniController.elenco);
router.get('/:id/pacchetto', escursioniController.pacchetto);
router.get('/:id/avanzamento', richiediRuolo('docente'), escursioniController.avanzamento);

// gestione da parte del docente (RF03, RF04)
router.post('/', richiediRuolo('docente'), gestioneController.crea);
router.get('/:id', richiediRuolo('docente'), gestioneController.dettaglio);
router.put('/:id', richiediRuolo('docente'), gestioneController.modifica);
router.delete('/:id', richiediRuolo('docente'), gestioneController.elimina);
router.post('/:id/gruppi', richiediRuolo('docente'), gestioneController.creaGruppo);

module.exports = router;
