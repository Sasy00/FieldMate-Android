// Rotta per il caricamento dei file delle foto (D5, Tabella 6: PUT /api/foto/:id, solo leader).
const express = require('express');
const { richiediRuolo } = require('../middleware/auth');
const fotoController = require('../controllers/fotoController');

const router = express.Router();

// express.raw legge il corpo della richiesta così com'è (il file JPEG), fino a 10 MB
router.put('/:id', richiediRuolo('studente'), express.raw({ type: 'image/*', limit: '10mb' }), fotoController.carica);

module.exports = router;
