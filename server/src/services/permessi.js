// Regole su chi partecipa a un'escursione e con quale gruppo (RF02, RF03).
const { prisma } = require('../prisma');
const { ErroreApi } = require('../errori');

// Gruppo dello studente nell'escursione, con il suo leader_id (null se non partecipa).
// db può essere il client Prisma oppure una transazione.
async function gruppoDelloStudente(utenteId, escursioneId, db = prisma) {
  const appartenenza = await db.appartenenza.findUnique({
    where: { utente_id_escursione_id: { utente_id: utenteId, escursione_id: escursioneId } },
    include: { gruppo: true },
  });
  return appartenenza ? appartenenza.gruppo : null;
}

// Verifica che l'utente partecipi all'escursione: il docente se è assegnato, lo studente se è in un gruppo.
// Restituisce il gruppo dello studente (null per i docenti).
async function verificaPartecipazione(utente, escursioneId) {
  if (utente.ruolo === 'docente') {
    const assegnato = await prisma.escursione_docente.findUnique({
      where: { escursione_id_docente_id: { escursione_id: escursioneId, docente_id: utente.id } },
    });
    if (!assegnato) throw new ErroreApi(403, 'Non partecipi a questa escursione');
    return { gruppo: null };
  }
  const gruppo = await gruppoDelloStudente(utente.id, escursioneId);
  if (!gruppo) throw new ErroreApi(403, 'Non partecipi a questa escursione');
  return { gruppo };
}

// Configurazione più recente di un'attività (le configurazioni sono versionate, RF04).
async function configurazioneAttuale(attivitaId, db = prisma) {
  return db.configurazione.findFirst({ where: { attivita_id: attivitaId }, orderBy: { versione: 'desc' } });
}

module.exports = { gruppoDelloStudente, verificaPartecipazione, configurazioneAttuale };
