// Rotta per l'elenco degli utenti: serve ai docenti per scegliere studenti e colleghi.
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const gestioneController = require('../controllers/gestioneController');

const router = express.Router();

router.get('/', richiediRuolo('docente'), gestioneController.utenti);

module.exports = router;
