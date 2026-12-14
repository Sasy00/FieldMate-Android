// Client Prisma condiviso da tutti i servizi (D5: «accesso ai dati: Prisma Client, generato da schema.prisma»).
// Prisma 7 si collega a PostgreSQL tramite l'adattatore «pg».
const { PrismaClient, Prisma } = require('@prisma/client');
const { PrismaPg } = require('@prisma/adapter-pg');
const config = require('./config');

const prisma = new PrismaClient({ adapter: new PrismaPg({ connectionString: config.databaseUrl }) });

module.exports = { prisma, Prisma };
