// Rotte della sincronizzazione (D5, Tabella 6). Il controllo del leader è nel servizio, elemento per elemento.
const express = require('express');
const syncController = require('../controllers/syncController');

const router = express.Router();

router.post('/push', syncController.push);
router.get('/pull', syncController.pull);

module.exports = router;
