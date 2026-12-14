// Controller dell'accesso: controlla la richiesta, chiama il servizio e prepara la risposta JSON.
const authService = require('../services/authService');
const { ErroreApi } = require('../errori');

// POST /api/auth/login  { email, password }
async function login(req, res) {
  const { email, password } = req.body || {};
  if (typeof email !== 'string' || typeof password !== 'string' || !email || !password) {
    throw new ErroreApi(400, 'Inserisci email e password');
  }
  res.json(await authService.login(email.trim(), password));
}

// POST /api/auth/refresh  { token_rinnovo }
async function refresh(req, res) {
  const { token_rinnovo: tokenRinnovo } = req.body || {};
  if (typeof tokenRinnovo !== 'string' || !tokenRinnovo) throw new ErroreApi(400, 'Token di rinnovo mancante');
  res.json(await authService.rinnova(tokenRinnovo));
}

module.exports = { login, refresh };
