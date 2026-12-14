// Controller delle foto: PUT /api/foto/:id con il file JPEG nel corpo della richiesta.
const fotoService = require('../services/fotoService');
const { ErroreApi } = require('../errori');
const { uuidDa } = require('./uuid');

async function carica(req, res) {
  const id = uuidDa(req);
  // express.raw (in routes/foto.js) mette il file in req.body come Buffer
  if (!Buffer.isBuffer(req.body) || req.body.length === 0) throw new ErroreApi(400, 'Manca il file della foto (image/jpeg)');
  await fotoService.salvaFile(req.utente, id, req.body);
  res.json({ caricata: true });
}

module.exports = { carica };
