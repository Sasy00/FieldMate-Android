// Ricrea il database da zero e carica i dati di prova: npm run db:reset   (ATTENZIONE: cancella tutti i dati)
// 1. «prisma migrate reset» cancella le tabelle e riapplica le migrazioni (prisma/migrations)
// 2. seed.js carica i dati di prova
const { execSync } = require('child_process');
const path = require('path');

async function reset() {
  try {
    execSync('npx prisma migrate reset --force', {
      cwd: path.join(__dirname, '..'),
      stdio: 'pipe',
      env: process.env, // DATABASE_URL arriva da .env oppure, nei test, da test/env.js
    });
  } catch (e) {
    throw new Error(`prisma migrate reset non riuscito:\n${e.stdout}\n${e.stderr}`);
  }
  const seed = require('../prisma/seed');
  const { prisma } = require('../src/prisma');
  await seed(prisma);
}

module.exports = reset;

if (require.main === module) {
  const { prisma } = require('../src/prisma');
  reset()
    .then(() => console.log('Database ricreato con i dati di prova'))
    .catch((e) => { console.error(e.message); process.exitCode = 1; })
    .finally(() => prisma.$disconnect());
}
