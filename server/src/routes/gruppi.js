// Rotte dei gruppi: composizione e scelta del leader (RF03), solo per i docenti.
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const gestioneController = require('../controllers/gestioneController');

const router = express.Router();

router.put('/:id', richiediRuolo('docente'), gestioneController.modificaGruppo);
router.delete('/:id', richiediRuolo('docente'), gestioneController.eliminaGruppo);

module.exports = router;
