// Applicazione Express: collega le rotte, il controllo dell'accesso e la gestione degli errori.
// Livelli del server (D5, Sezione 2.1): route → controller → servizi → Prisma Client.
const express = require('express');
const { ErroreApi } = require('./errori');
const { richiediAccesso } = require('./middleware/auth');

const app = express();
app.use(express.json({ limit: '5mb' }));

// Prova veloce che il server sia acceso
app.get('/api/salute', (req, res) => res.json({ stato: 'ok' }));

app.use('/api/auth', require('./routes/auth'));
// tutte le altre rotte richiedono il token di accesso
app.use('/api/escursioni', richiediAccesso, require('./routes/escursioni'));
app.use('/api/gruppi', richiediAccesso, require('./routes/gruppi'));
app.use('/api/utenti', richiediAccesso, require('./routes/utenti'));
app.use('/api/sync', richiediAccesso, require('./routes/sync'));
app.use('/api/foto', richiediAccesso, require('./routes/foto'));
app.use('/api/rilevazioni', richiediAccesso, require('./routes/rilevazioni'));

app.use((req, res) => res.status(404).json({ errore: 'Risorsa inesistente' }));

// Gestore degli errori: Express 5 inoltra qui anche gli errori delle funzioni async.
// eslint-disable-next-line no-unused-vars
app.use((err, req, res, next) => {
  if (err instanceof ErroreApi) return res.status(err.stato).json({ errore: err.message });
  if (err.type === 'entity.parse.failed') return res.status(400).json({ errore: 'JSON non valido' });
  if (err.type === 'entity.too.large') return res.status(413).json({ errore: 'Richiesta troppo grande' });
  console.error(err);
  return res.status(500).json({ errore: 'Errore interno del server' });
});

module.exports = app;
