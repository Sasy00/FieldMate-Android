// Autenticazione (RF01, D5 Tabella 5 «Autenticazione»): password con bcrypt, token JWT di accesso e di rinnovo,
// blocco dell'account dopo 5 tentativi falliti. Il registro degli accessi traccia accessi riusciti e falliti.
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const config = require('../config');
const { prisma } = require('../prisma');
const { ErroreApi } = require('../errori');

const registra = (utenteId, email, evento) =>
  prisma.registro_accessi.create({ data: { utente_id: utenteId, email, evento, risorsa: 'POST /api/auth/login' } });

// Token di accesso (1 ora): accompagna ogni chiamata alle API.
function creaTokenAccesso(u) {
  return jwt.sign({ id: u.id, email: u.email, ruolo: u.ruolo, tipo: 'accesso' }, config.jwtSegreto, { expiresIn: config.durataTokenAccesso });
}

// Token di rinnovo (7 giorni): il telefono lo salva cifrato e lo usa per ottenere nuovi token di accesso,
// così la sessione resta valida per tutta l'escursione anche senza rete (RF01).
function creaTokenRinnovo(u) {
  return jwt.sign({ id: u.id, tipo: 'rinnovo' }, config.jwtSegreto, { expiresIn: config.durataTokenRinnovo });
}

async function login(email, password) {
  if (!config.emailAteneo.test(email)) throw new ErroreApi(400, "Usa l'email di ateneo");

  const u = await prisma.utente.findFirst({ where: { email: { equals: email, mode: 'insensitive' } } });
  if (!u || !u.attivo) {
    await registra(null, email, 'accesso_fallito');
    throw new ErroreApi(401, 'Credenziali non valide'); // messaggio generico: non dice quale dato è sbagliato
  }
  if (u.bloccato_fino && u.bloccato_fino > new Date()) {
    await registra(u.id, email, 'accesso_fallito');
    throw new ErroreApi(423, 'Account bloccato per troppi tentativi: riprova tra qualche minuto');
  }
  if (!(await bcrypt.compare(password, u.password_hash))) {
    const tentativi = u.tentativi_falliti + 1;
    if (tentativi >= config.maxTentativi) {
      // quinto tentativo sbagliato: blocco per 15 minuti e contatore azzerato
      const bloccatoFino = new Date(Date.now() + config.minutiBlocco * 60 * 1000);
      await prisma.utente.update({ where: { id: u.id }, data: { tentativi_falliti: 0, bloccato_fino: bloccatoFino } });
      await registra(u.id, email, 'blocco');
      throw new ErroreApi(423, 'Account bloccato per troppi tentativi: riprova tra qualche minuto');
    }
    await prisma.utente.update({ where: { id: u.id }, data: { tentativi_falliti: tentativi } });
    await registra(u.id, email, 'accesso_fallito');
    throw new ErroreApi(401, 'Credenziali non valide');
  }

  await prisma.utente.update({ where: { id: u.id }, data: { tentativi_falliti: 0, bloccato_fino: null } });
  await registra(u.id, email, 'accesso');
  const rinnovo = creaTokenRinnovo(u);
  return {
    token: creaTokenAccesso(u),
    token_rinnovo: rinnovo,
    rinnovo_scade_il: jwt.decode(rinnovo).exp * 1000, // in millisecondi, come tutte le date verso il telefono
    utente: { id: u.id, email: u.email, nome: u.nome, cognome: u.cognome, ruolo: u.ruolo },
  };
}

// Nuovo token di accesso a partire dal token di rinnovo.
async function rinnova(tokenRinnovo) {
  let dati;
  try {
    dati = jwt.verify(tokenRinnovo, config.jwtSegreto);
  } catch {
    throw new ErroreApi(401, 'Sessione scaduta: accedi di nuovo');
  }
  if (dati.tipo !== 'rinnovo') throw new ErroreApi(401, 'Token non valido');
  const u = await prisma.utente.findUnique({ where: { id: dati.id } });
  if (!u || !u.attivo) throw new ErroreApi(401, 'Utente non attivo');
  return { token: creaTokenAccesso(u) };
}

module.exports = { login, rinnova };
