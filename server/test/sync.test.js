// Test del server sulla sincronizzazione (D4: TC_25 consegna a scheda completa, TC_26 sincronizzazione con
// invii interrotti e ripetuti, TC_27 modifica superata e permessi del leader, TC_28 restituzione e pubblicazione).
// Servono PostgreSQL avviato (docker compose up -d) e il database fieldmate_test: npm test
const crypto = require('crypto');
const request = require('supertest');
const app = require('../src/app');
const { prisma } = require('../src/prisma');
const reset = require('../scripts/reset-db');

const uuid = () => crypto.randomUUID();
const ESCURSIONE = 1;

// token degli utenti di prova
let leaderG1;
let membroG1;
let leaderG2;
let docente;
// identificativi presi dal pacchetto dell'escursione
let attivitaChimica;
let gruppoG1;
let puntoRV1;

async function accedi(email) {
  const r = await request(app).post('/api/auth/login').send({ email, password: 'Prova2026!' });
  expect(r.status).toBe(200);
  return r.body.token;
}

const push = (token, elementi) => request(app).post('/api/sync/push').set('Authorization', `Bearer ${token}`).send({ elementi });
const pull = (token, dopo) => request(app).get(`/api/sync/pull?escursione=${ESCURSIONE}&dopo=${dopo}`).set('Authorization', `Bearer ${token}`);

// Rilevazione di chimica del gruppo G1 nella forma inviata dal telefono (RilevazioneCompleta)
function chimica(id, misure = [], stato = 'bozza') {
  return {
    rilevazione: {
      id, attivita_id: attivitaChimica, gruppo_id: gruppoG1, punto_id: puntoRV1, lat: 46.3126, lon: 11.7481,
      accuratezza_m: 7, fonte_posizione: 'gps', stato, versione_config: 1, creata_il: Date.now(), modificata_il: Date.now(),
    },
    misure,
  };
}
const misura = (parametro, valore, nota) => ({ id: uuid(), parametro, valore, nota, misurata_il: Date.now() });
const misureComplete = () => [misura('temperatura', 8.5), misura('ph', 7.2), misura('conducibilita', 150), misura('ossigeno', 10.5)];
const elemento = (dati, versioneBase = 0) => ({ id_modifica: uuid(), tipo: 'rilevazione', versione_base: versioneBase, rilevazione: dati });

beforeAll(async () => {
  await reset();
  leaderG1 = await accedi('s.prova01@stud.unive.it');
  membroG1 = await accedi('s.prova02@stud.unive.it');
  leaderG2 = await accedi('s.prova07@stud.unive.it');
  docente = await accedi('docente.chimica@unive.it');
  const pacchetto = await request(app).get(`/api/escursioni/${ESCURSIONE}/pacchetto`).set('Authorization', `Bearer ${leaderG1}`);
  expect(pacchetto.status).toBe(200);
  attivitaChimica = pacchetto.body.attivita.find((a) => a.disciplina === 'chimica').id;
  gruppoG1 = pacchetto.body.gruppo.id;
  puntoRV1 = pacchetto.body.punti.find((p) => p.codice === 'RV1').id;
}, 60000);

afterAll(() => prisma.$disconnect());

test('una modifica inviata due volte viene applicata una volta sola', async () => {
  const el = elemento(chimica(uuid()));
  const primo = await push(leaderG1, [el]);
  expect(primo.body.risultati[0]).toMatchObject({ esito: 'applicata', versione: 1 });
  // la risposta si è persa e il telefono invia di nuovo lo stesso elemento
  const secondo = await push(leaderG1, [el]);
  expect(secondo.body.risultati[0]).toMatchObject({ esito: 'applicata', versione: 1 });
  expect(await prisma.rilevazione.count({ where: { id: el.rilevazione.rilevazione.id } })).toBe(1);
});

test('100 rilevazioni inviate a blocchi interrotti e ripetuti: nessun doppione e nessuna perdita', async () => {
  const elementi = Array.from({ length: 100 }, () => elemento(chimica(uuid())));
  const blocchi = [elementi.slice(0, 30), elementi.slice(20, 50), elementi.slice(50, 100), elementi.slice(70, 100)];
  for (const blocco of blocchi) {
    const r = await push(leaderG1, blocco);
    expect(r.status).toBe(200);
    expect(r.body.risultati.every((x) => x.esito === 'applicata')).toBe(true);
  }
  const ids = elementi.map((e) => e.rilevazione.rilevazione.id);
  expect(await prisma.rilevazione.count({ where: { id: { in: ids } } })).toBe(100);
});

test('una modifica basata su una versione superata viene rifiutata', async () => {
  const id = uuid();
  await push(leaderG1, [elemento(chimica(id))]); // versione 1
  const a = await push(leaderG1, [elemento(chimica(id, [misura('ph', 7.0)]), 1)]);
  expect(a.body.risultati[0]).toMatchObject({ esito: 'applicata', versione: 2 });
  // un secondo telefono del leader parte ancora dalla versione 1
  const b = await push(leaderG1, [elemento(chimica(id, [misura('ph', 9.0)]), 1)]);
  expect(b.body.risultati[0]).toMatchObject({ esito: 'rifiutata' });
  expect(b.body.risultati[0].motivo).toMatch(/superata/);
  const misure = await prisma.misura_chimica.findMany({ where: { rilevazione_id: id } });
  expect(Number(misure[0].valore)).toBe(7.0); // il server tiene la versione corrente, nessuna unione
});

test('solo il leader del gruppo può scrivere le rilevazioni (CR-01)', async () => {
  const r = await push(membroG1, [elemento(chimica(uuid()))]);
  expect(r.body.risultati[0]).toMatchObject({ esito: 'rifiutata' });
  expect(r.body.risultati[0].motivo).toMatch(/leader/);
  // e nemmeno il leader di un altro gruppo
  const altro = await push(leaderG2, [elemento(chimica(uuid()))]);
  expect(altro.body.risultati[0]).toMatchObject({ esito: 'rifiutata' });
});

test('consegna accettata solo con la scheda completa, poi la rilevazione è in sola lettura', async () => {
  const id = uuid();
  const incompleta = await push(leaderG1, [elemento(chimica(id, misureComplete().slice(0, 2), 'consegnata'))]);
  expect(incompleta.body.risultati[0]).toMatchObject({ esito: 'rifiutata' });
  expect(incompleta.body.risultati[0].motivo).toMatch(/Conducibilità/);
  const completa = await push(leaderG1, [elemento(chimica(id, misureComplete(), 'consegnata'))]);
  expect(completa.body.risultati[0]).toMatchObject({ esito: 'applicata', stato: 'consegnata' });
  const dopo = await push(leaderG1, [elemento(chimica(id, misureComplete()), 1)]);
  expect(dopo.body.risultati[0].motivo).toMatch(/sola lettura/);
});

test('valori: fuori dominio rifiutati, fuori intervallo operativo accettati solo con la nota', async () => {
  const prova = async (valore, nota) => (await push(leaderG1, [elemento(chimica(uuid(), [misura('ph', valore, nota)]))])).body.risultati[0].esito;
  expect(await prova(14.01)).toBe('rifiutata');          // fuori dal dominio 0–14
  expect(await prova(3.99)).toBe('rifiutata');           // fuori dall'intervallo operativo 4–10, senza nota
  expect(await prova(3.99, 'cartina poco affidabile')).toBe('applicata');
  expect(await prova(4.0)).toBe('applicata');            // limite dell'intervallo operativo
  const m = await prisma.misura_chimica.findFirst({ where: { nota: 'cartina poco affidabile' } });
  expect(m.flag_qualita).toBe('fuori_range');
});

test('pull con cursore: degli altri gruppi arrivano solo i dati consegnati', async () => {
  const primo = await pull(leaderG2, 0);
  expect(primo.status).toBe(200);
  const diG1 = primo.body.rilevazioni.filter((r) => r.rilevazione.gruppo_nome === 'G1');
  expect(diG1.length).toBeGreaterThan(0); // la chimica consegnata di G1 (regola «tutti»)
  expect(diG1.every((r) => ['consegnata', 'pubblicata'].includes(r.rilevazione.stato))).toBe(true);
  expect(primo.body.rilevazioni.some((r) => r.rilevazione.gruppo_nome === 'G3')).toBe(false); // bozza di G3
  // con il nuovo cursore non arriva più niente
  const secondo = await pull(leaderG2, primo.body.cursore);
  expect(secondo.body.rilevazioni).toHaveLength(0);
});

test('restituzione del docente: il leader la ritrova modificabile e la consegna di nuovo', async () => {
  const id = '11111111-0000-4000-8000-000000000001'; // chimica di G1 consegnata (dati di prova)
  const r = await request(app).post(`/api/rilevazioni/${id}/restituisci`).set('Authorization', `Bearer ${docente}`)
    .send({ commento: 'Ricontrolla il pH' });
  expect(r.body).toMatchObject({ stato: 'restituita' });

  const ricevute = (await pull(leaderG1, 0)).body.rilevazioni;
  const copia = ricevute.find((x) => x.rilevazione.id === id);
  expect(copia.rilevazione).toMatchObject({ stato: 'restituita', commento_docente: 'Ricontrolla il pH' });

  copia.rilevazione.stato = 'consegnata';
  copia.misure.find((m) => m.parametro === 'ph').valore = 7.5;
  const nuova = await push(leaderG1, [elemento(copia, copia.rilevazione.versione)]);
  expect(nuova.body.risultati[0]).toMatchObject({ esito: 'applicata', stato: 'consegnata' });

  const p = await request(app).post(`/api/rilevazioni/${id}/pubblica`).set('Authorization', `Bearer ${docente}`);
  expect(p.body).toMatchObject({ stato: 'pubblicata' });
  // uno studente non può pubblicare
  const s = await request(app).post(`/api/rilevazioni/${id}/pubblica`).set('Authorization', `Bearer ${leaderG1}`);
  expect(s.status).toBe(403);
});

test('evento SOS: lo invia qualunque membro e un secondo invio non crea doppioni', async () => {
  const sos = {
    id_modifica: uuid(), tipo: 'evento_sos',
    evento_sos: { id: uuid(), gruppo_id: gruppoG1, lat: 46.3, lon: 11.78, accuratezza_m: 8, avvenuto_il: Date.now(), sms_inviato: 1 },
  };
  const r = await push(membroG1, [sos, sos]);
  expect(r.body.risultati.map((x) => x.esito)).toEqual(['applicata', 'applicata']);
  expect(await prisma.evento_sos.count({ where: { id: sos.evento_sos.id } })).toBe(1);
});
