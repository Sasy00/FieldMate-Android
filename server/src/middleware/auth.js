// Middleware di autenticazione (JWT) e di controllo del ruolo (RF01, RF02).
// Ogni richiesta alle API passa da qui prima di arrivare ai controller (D5, Sezione 2.3).
const jwt = require('jsonwebtoken');
const config = require('../config');

// Controlla l'intestazione «Authorization: Bearer <token>» e mette i dati dell'utente in req.utente.
function richiediAccesso(req, res, next) {
  const intestazione = req.get('Authorization') || '';
  const token = intestazione.startsWith('Bearer ') ? intestazione.slice(7) : null;
  if (!token) return res.status(401).json({ errore: 'Accesso richiesto' });
  try {
    const dati = jwt.verify(token, config.jwtSegreto);
    // il token di rinnovo serve solo per /api/auth/refresh, non per chiamare le altre API
    if (dati.tipo !== 'accesso') return res.status(401).json({ errore: 'Token non valido' });
    req.utente = { id: dati.id, email: dati.email, ruolo: dati.ruolo };
    return next();
  } catch {
    return res.status(401).json({ errore: 'Token non valido o scaduto' });
  }
}

// Lascia passare solo gli utenti con uno dei ruoli indicati, per esempio richiediRuolo('docente').
function richiediRuolo(...ruoli) {
  return (req, res, next) => {
    if (ruoli.includes(req.utente.ruolo)) return next();
    return res.status(403).json({ errore: 'Operazione non consentita per il tuo ruolo' });
  };
}

module.exports = { richiediAccesso, richiediRuolo };
