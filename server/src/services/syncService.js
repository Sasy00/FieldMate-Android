// Sincronizzazione differita (RF27; D5 Sezione 3.2, SD3 e Figura 7).
//
// PUSH: il telefono invia a blocchi gli elementi della sua coda di invio. Ogni elemento ha un id_modifica (UUID):
//   - se id_modifica è già in modifica_ricevuta, il server risponde con l'esito di allora (idempotenza, RNF14);
//   - se l'utente non è il leader del gruppo, la modifica è rifiutata (CR-01);
//   - se versione_base è diversa dalla versione attuale, la modifica è superata e viene rifiutata
//     (niente unione dei dati: il telefono riceverà la versione corrente con il pull);
//   - altrimenti la modifica è applicata in una transazione: versione + 1 e nuovo seq.
// PULL: restituisce le rilevazioni con seq maggiore del cursore del telefono, filtrate per ruolo e gruppo.
const { prisma, Prisma } = require('../prisma');
const { ErroreApi } = require('../errori');
const { gruppoDelloStudente, verificaPartecipazione, configurazioneAttuale } = require('./permessi');
const validazione = require('./validazione');
const { INCLUDI_PARTI, formaRilevazione, formaSoloPosizione, nuovoSeq, scriviParti, data } = require('./rilevazioni');

// Elabora gli elementi uno alla volta, ognuno nella sua transazione: un elemento rifiutato non blocca gli altri.
async function push(utente, elementi) {
  const risultati = [];
  for (const el of elementi) {
    try {
      if (el.tipo === 'rilevazione') risultati.push(await applicaRilevazione(utente, el));
      else if (el.tipo === 'evento_sos') risultati.push(await applicaEventoSos(utente, el));
      else throw new ErroreApi(422, `Tipo sconosciuto: ${el.tipo}`);
    } catch (e) {
      // errori «previsti» (permessi, dati non validi, vincoli del database): l'elemento è rifiutato.
      // Gli altri (per esempio database irraggiungibile) diventano un errore 500 e il telefono riproverà.
      const previsto = e instanceof ErroreApi || e instanceof Prisma.PrismaClientKnownRequestError
        || e instanceof Prisma.PrismaClientValidationError;
      if (!previsto) throw e;
      risultati.push({ id_modifica: el.id_modifica, esito: 'rifiutata', motivo: e instanceof ErroreApi ? e.message : 'Dati non validi' });
    }
  }
  return risultati;
}

async function applicaRilevazione(utente, el) {
  const dati = el.rilevazione;
  const r = dati && dati.rilevazione;
  if (!el.id_modifica || !r || !r.id) throw new ErroreApi(422, 'Elemento incompleto');

  return prisma.$transaction(async (tx) => {
    // 1. modifica già ricevuta? Si risponde con lo stesso esito, senza applicarla di nuovo
    const gia = await tx.modifica_ricevuta.findUnique({ where: { id_modifica: el.id_modifica } });
    if (gia) {
      const attuale = await tx.rilevazione.findUnique({ where: { id: gia.rilevazione_id }, select: { versione: true, stato: true } });
      return { id_modifica: el.id_modifica, esito: gia.esito, versione: attuale.versione, stato: attuale.stato };
    }

    // 2. permessi: solo il leader del gruppo scrive le rilevazioni del gruppo (CR-01)
    const attivita = await tx.attivita.findUnique({ where: { id: r.attivita_id ?? -1 } });
    if (!attivita) throw new ErroreApi(422, 'Attività inesistente');
    const gruppo = await gruppoDelloStudente(utente.id, attivita.escursione_id, tx);
    if (!gruppo || gruppo.id !== r.gruppo_id) throw new ErroreApi(403, 'Puoi scrivere solo le rilevazioni del tuo gruppo');
    if (gruppo.leader_id !== utente.id) throw new ErroreApi(403, 'Solo il leader del gruppo può modificare le rilevazioni');

    // 3. versione: la riga è bloccata (FOR UPDATE) fino alla fine della transazione
    const [attuale] = await tx.$queryRaw`SELECT gruppo_id, stato, versione FROM rilevazione WHERE id = ${r.id}::uuid FOR UPDATE`;
    // una modifica rifiutata su una rilevazione esistente si registra, così un secondo invio riceve lo stesso esito
    const rifiuta = async (motivo) => {
      if (attuale) await tx.modifica_ricevuta.create({ data: { id_modifica: el.id_modifica, rilevazione_id: r.id, esito: 'rifiutata' } });
      return { id_modifica: el.id_modifica, esito: 'rifiutata', motivo };
    };
    if (attuale) {
      if (attuale.gruppo_id !== r.gruppo_id) throw new ErroreApi(403, 'La rilevazione appartiene a un altro gruppo');
      if (el.versione_base !== attuale.versione) return rifiuta('Modifica superata: sul server c\'è una versione più recente');
      if (attuale.stato === 'consegnata' || attuale.stato === 'pubblicata') return rifiuta('Rilevazione già consegnata: è in sola lettura');
    }

    // 4. validazione con le regole della configurazione (le stesse dell'app)
    const config = await configurazioneAttuale(attivita.id, tx);
    const errori = validazione.controlla(attivita.disciplina, config.campi, dati);
    if (errori.length) return rifiuta(`Valori non validi: ${errori.join('; ')}`);

    // 5. consegna solo se la scheda è completa (RF26)
    const consegna = r.stato === 'consegnata';
    if (consegna) {
      const mancanti = validazione.campiMancanti(attivita.disciplina, config.campi, dati);
      if (mancanti.length) return rifiuta(`Mancano dei campi obbligatori: ${mancanti.join(', ')}`);
    }
    // lo stato lo decide il server: consegnata se richiesto, altrimenti resta quello attuale (bozza o restituita)
    const stato = consegna ? 'consegnata' : (attuale ? attuale.stato : 'bozza');

    // 6. scrittura della rilevazione e delle sue parti
    const colonne = {
      punto_id: r.punto_id ?? null,
      lat: r.lat ?? null,
      lon: r.lon ?? null,
      quota: r.quota ?? null,
      accuratezza_m: r.accuratezza_m ?? null,
      fonte_posizione: r.fonte_posizione ?? null,
      stato,
      versione_config: r.versione_config ?? config.versione,
      modificata_il: data(r.modificata_il) ?? new Date(),
      ricevuta_il: new Date(),
      ...(consegna ? { consegnata_il: new Date() } : {}),
    };
    let versione;
    if (!attuale) {
      await tx.rilevazione.create({
        data: {
          id: r.id, attivita_id: attivita.id, gruppo_id: gruppo.id, autore_id: utente.id,
          creata_il: data(r.creata_il) ?? new Date(), ...colonne,
        },
      });
      versione = 1;
    } else {
      const aggiornata = await tx.rilevazione.update({
        where: { id: r.id }, data: { ...colonne, versione: { increment: 1 } }, select: { versione: true },
      });
      versione = aggiornata.versione;
      await nuovoSeq(tx, r.id);
    }
    await scriviParti(tx, attivita.disciplina, r.id, dati);
    await tx.modifica_ricevuta.create({ data: { id_modifica: el.id_modifica, rilevazione_id: r.id, esito: 'applicata' } });
    return { id_modifica: el.id_modifica, esito: 'applicata', versione, stato };
  });
}

// Evento SOS: lo invia qualunque membro del gruppo. L'id è un UUID del telefono, quindi un secondo invio non crea doppioni.
// Vale il gruppo attuale dello studente: se il docente lo ha spostato dopo il download, l'SOS non va perso.
async function applicaEventoSos(utente, el) {
  const e = el.evento_sos;
  if (!e || !e.id) throw new ErroreApi(422, 'Elemento incompleto');
  const gruppo = await prisma.gruppo.findUnique({ where: { id: e.gruppo_id ?? -1 } });
  if (!gruppo) throw new ErroreApi(422, 'Gruppo inesistente');
  const proprio = await gruppoDelloStudente(utente.id, gruppo.escursione_id);
  if (!proprio) throw new ErroreApi(403, 'Non partecipi a questa escursione');
  await prisma.evento_sos.createMany({
    data: [{
      id: e.id, utente_id: utente.id, gruppo_id: proprio.id, lat: e.lat ?? null, lon: e.lon ?? null,
      accuratezza_m: e.accuratezza_m ?? null, avvenuto_il: data(e.avvenuto_il) ?? new Date(), sms_inviato: e.sms_inviato === 1,
    }],
    skipDuplicates: true,
  });
  return { id_modifica: el.id_modifica, esito: 'applicata' };
}

// Modifiche successive al cursore. Lo studente riceve tutte le rilevazioni del suo gruppo; di quelle degli altri
// gruppi solo le consegnate o pubblicate, secondo la regola dell'attività (RF23, D5 Tabella 7):
//   «tutti» = dati completi (chimica), «solo_posizione» = solo il punto (botanica), «nessuno» = niente (geologia).
// Il docente riceve tutte le rilevazioni dell'escursione.
async function pull(utente, escursioneId, dopo) {
  const { gruppo } = await verificaPartecipazione(utente, escursioneId);
  const righe = await prisma.rilevazione.findMany({
    where: { attivita: { escursione_id: escursioneId }, seq: { gt: BigInt(dopo) } },
    include: { ...INCLUDI_PARTI, attivita: { include: { configurazioni: { orderBy: { versione: 'desc' }, take: 1 } } } },
    orderBy: { seq: 'asc' },
  });

  let cursore = dopo;
  const rilevazioni = [];
  const rimosse = []; // rilevazioni che il telefono non deve (più) mostrare, per esempio una consegna restituita
  for (const r of righe) {
    cursore = Math.max(cursore, Number(r.seq));
    if (utente.ruolo !== 'studente' || r.gruppo_id === gruppo.id) {
      rilevazioni.push(formaRilevazione(r));
      continue;
    }
    const regole = r.attivita.configurazioni.length ? r.attivita.configurazioni[0].regole_visibilita : {};
    const consegnata = r.stato === 'consegnata' || r.stato === 'pubblicata';
    if (consegnata && regole.dati_altri_gruppi === 'tutti') rilevazioni.push(formaRilevazione(r));
    else if (consegnata && regole.dati_altri_gruppi === 'solo_posizione') rilevazioni.push(formaSoloPosizione(r));
    else rimosse.push(r.id);
  }
  return { cursore, rilevazioni, rimosse };
}

module.exports = { push, pull };
