// Configurazione del server, letta dalle variabili d'ambiente (file .env in sviluppo).
require('dotenv').config({ quiet: true });
const path = require('path');

module.exports = {
  porta: Number(process.env.PORT || 3000),
  databaseUrl: process.env.DATABASE_URL || 'postgresql://fieldmate:fieldmate@localhost:5433/fieldmate',
  jwtSegreto: process.env.JWT_SECRET || 'cambia-questo-segreto',

  // D5, Tabella 2: token di accesso JWT di 1 ora e token di rinnovo valido al massimo 7 giorni
  durataTokenAccesso: '1h',
  durataTokenRinnovo: '7d',

  // RF01 e D5 Sezione 3.2: blocco dell'account per 15 minuti dopo 5 tentativi falliti
  maxTentativi: 5,
  minutiBlocco: 15,
  emailAteneo: /^[^@\s]+@(stud\.)?unive\.it$/i,

  // D5, Tabella 2: le foto stanno sul file system del server, il percorso nel database
  cartellaFoto: path.join(__dirname, '..', 'uploads', 'foto'),
};
