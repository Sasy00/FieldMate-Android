// Revisione del docente (RF28, SD4): restituzione al gruppo con un commento oppure pubblicazione.
// Ogni azione aumenta la versione, assegna un nuovo seq (così i telefoni la ricevono con il pull)
// e resta nel registro delle modifiche con autore e ora.
const { prisma } = require('../prisma');
const { ErroreApi } = require('../errori');
const { nuovoSeq } = require('./rilevazioni');

async function cambiaStato(utente, rilevazioneId, azione, commento) {
  return prisma.$transaction(async (tx) => {
    const r = await tx.rilevazione.findUnique({ where: { id: rilevazioneId }, include: { attivita: true } });
    if (!r) throw new ErroreApi(404, 'Rilevazione inesistente');
    const assegnato = await tx.escursione_docente.findUnique({
      where: { escursione_id_docente_id: { escursione_id: r.attivita.escursione_id, docente_id: utente.id } },
    });
    if (!assegnato) throw new ErroreApi(403, 'Non sei docente di questa escursione');
    if (r.stato !== 'consegnata') throw new ErroreApi(409, 'Si possono restituire o pubblicare solo le rilevazioni consegnate');

    const nuovoStato = azione === 'restituzione'
      ? { stato: 'restituita', commento_docente: commento }   // il leader la ritrova modificabile con il commento
      : { stato: 'pubblicata', pubblicata_il: new Date() };   // entra nel dataset dell'escursione
    const aggiornata = await tx.rilevazione.update({
      where: { id: r.id },
      data: { ...nuovoStato, versione: { increment: 1 } },
    });
    await nuovoSeq(tx, r.id);
    await tx.registro_modifiche.create({ data: { rilevazione_id: r.id, autore_id: utente.id, azione, commento } });
    return { stato: aggiornata.stato, versione: aggiornata.versione };
  });
}

const restituisci = (utente, id, commento) => cambiaStato(utente, id, 'restituzione', commento);
const pubblica = (utente, id) => cambiaStato(utente, id, 'pubblicazione', null);

module.exports = { restituisci, pubblica };
