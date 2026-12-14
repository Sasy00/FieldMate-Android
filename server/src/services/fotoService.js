// Caricamento del file di una foto (D5: «prima i metadati con il push, poi i file compressi con PUT /api/foto/:id,
// uno per richiesta, così un'interruzione non obbliga a ricominciare»).
// Il file va sul disco del server, nel database resta solo il percorso (D5, Tabella 2).
const fs = require('fs');
const path = require('path');
const config = require('../config');
const { prisma } = require('../prisma');
const { ErroreApi } = require('../errori');

async function salvaFile(utente, fotoId, contenuto) {
  const foto = await prisma.foto.findUnique({ where: { id: fotoId }, include: { rilevazione: { include: { gruppo: true } } } });
  if (!foto) throw new ErroreApi(404, 'Foto sconosciuta: prima va inviata la rilevazione con i dati della foto');
  if (foto.rilevazione.gruppo.leader_id !== utente.id) throw new ErroreApi(403, 'Solo il leader del gruppo carica le foto');

  await fs.promises.mkdir(config.cartellaFoto, { recursive: true });
  await fs.promises.writeFile(path.join(config.cartellaFoto, `${fotoId}.jpg`), contenuto);
  // se lo stesso file arriva due volte viene semplicemente sovrascritto
  await prisma.foto.update({ where: { id: fotoId }, data: { percorso_file: `foto/${fotoId}.jpg` } });
}

module.exports = { salvaFile };
