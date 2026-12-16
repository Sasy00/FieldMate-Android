// Test del server sulla gestione del docente (D4: TC_03 permessi per ruolo, TC_04 escursioni e gruppi).
// Servono PostgreSQL avviato (docker compose up -d) e il database fieldmate_test: npm test
const crypto = require('crypto');
const request = require('supertest');
const app = require('../src/app');
const { prisma } = require('../src/prisma');
const reset = require('../scripts/reset-db');

const ESCURSIONE_DI_PROVA = 1;

let geologia; // token dei docenti
let botanica;
let s1; // token degli studenti
let s2;
let studenti; // elenco ricevuto dal server, in ordine: studenti[0] è s.prova01
let docenti;

async function accedi(email) {
  const r = await request(app).post('/api/auth/login').send({ email, password: 'Prova2026!' });
  expect(r.status).toBe(200);
  return r.body.token;
}

// chiama('post', '/api/escursioni', token, corpo)
const chiama = (metodo, indirizzo, token, corpo) =>
  request(app)[metodo](indirizzo).set('Authorization', `Bearer ${token}`).send(corpo);

const escursione = (altro = {}) => ({
  nome: 'Val Venegia', tipo: 'mezza_giornata', data: Date.UTC(2027, 4, 20), orario_rientro: '13:30',
  discipline: ['geologia', 'chimica'], docenti: [], ...altro,
});
async function nuovaEscursione(altro) {
  const r = await chiama('post', '/api/escursioni', geologia, escursione(altro));
  expect(r.status).toBe(201);
  return r.body;
}
// gruppo con gli studenti indicati per posizione nell'elenco; il leader è il primo
const gruppo = (nome, ...quali) => ({ nome, studenti: quali.map((i) => studenti[i].id), leader_id: studenti[quali[0]].id });
async function nuovoGruppo(escursioneId, dati) {
  const r = await chiama('post', `/api/escursioni/${escursioneId}/gruppi`, geologia, dati);
  expect(r.status).toBe(201);
  return r.body.id;
}

beforeAll(async () => {
  await reset();
  geologia = await accedi('docente.geologia@unive.it');
  botanica = await accedi('docente.botanica@unive.it');
  s1 = await accedi('s.prova01@stud.unive.it');
  s2 = await accedi('s.prova02@stud.unive.it');
  studenti = (await chiama('get', '/api/utenti?ruolo=studente', geologia)).body;
  docenti = (await chiama('get', '/api/utenti?ruolo=docente', geologia)).body;
}, 60000);

afterAll(() => prisma.$disconnect());

test('gli elenchi degli utenti non contengono la password e sono solo per i docenti', async () => {
  expect(studenti).toHaveLength(20);
  expect(docenti).toHaveLength(3);
  expect(Object.keys(studenti[0]).sort()).toEqual(['cognome', 'email', 'id', 'nome']);
  expect((await chiama('get', '/api/utenti?ruolo=studente', s1)).status).toBe(403);
  expect((await chiama('get', '/api/utenti?ruolo=amministratore', geologia)).status).toBe(400);
});

test('il docente crea un\'escursione: è assegnato in automatico e la rubrica è pronta per l\'SOS', async () => {
  const e = await nuovaEscursione();
  expect(e).toMatchObject({ nome: 'Val Venegia', tipo: 'mezza_giornata', orario_rientro: '13:30', anno: '2026/27', gruppi: [] });
  expect(e.discipline).toEqual(['geologia', 'chimica']);
  expect(e.docenti).toEqual([docenti.find((d) => d.cognome === 'Geologia').id]);

  const elenco = (await chiama('get', '/api/escursioni', geologia)).body;
  expect(elenco.map((x) => x.id)).toContain(e.id);
  const pacchetto = (await chiama('get', `/api/escursioni/${e.id}/pacchetto`, geologia)).body;
  expect(pacchetto.contatti.map((c) => c.ruolo)).toEqual(['Emergenze', 'Docente']);
  expect(pacchetto.attivita).toHaveLength(2);
  expect(pacchetto.specie.length).toBeGreaterThan(0);
  // un docente non assegnato non la vede
  expect((await chiama('get', `/api/escursioni/${e.id}`, botanica)).status).toBe(403);
  expect((await chiama('put', `/api/escursioni/${e.id}`, botanica, escursione())).status).toBe(403);
  expect((await chiama('delete', `/api/escursioni/${e.id}`, botanica)).status).toBe(403);
});

test('l\'anno accademico cambia a ottobre', async () => {
  expect((await nuovaEscursione({ data: Date.UTC(2026, 8, 30) })).anno).toBe('2025/26');
  expect((await nuovaEscursione({ data: Date.UTC(2026, 9, 1) })).anno).toBe('2026/27');
});

test('i dati non validi dell\'escursione sono rifiutati', async () => {
  const sbagliati = [
    { nome: '   ' }, { nome: 'x'.repeat(81) }, { tipo: 'settimana' }, { data: 'domani' }, { data: null }, { data: Date.UTC(1999, 0, 1) },
    { orario_rientro: '25:00' }, { orario_rientro: null }, { discipline: [] }, { discipline: ['fisica'] }, { docenti: ['abc'] },
    { docenti: [studenti[0].id] }, // uno studente non può fare il docente
  ];
  const prima = await prisma.escursione.count();
  for (const s of sbagliati) {
    const r = await chiama('post', '/api/escursioni', geologia, escursione(s));
    expect([s, r.status]).toEqual([s, 422]);
    expect(r.body.errore).toBeTruthy();
  }
  expect(await prisma.escursione.count()).toBe(prima);
});

test('uno studente non può creare, modificare o eliminare niente', async () => {
  const id = ESCURSIONE_DI_PROVA;
  const g = gruppo('Abusivo', 0);
  const risposte = [
    await chiama('post', '/api/escursioni', s1, escursione()),
    await chiama('get', `/api/escursioni/${id}`, s1),
    await chiama('put', `/api/escursioni/${id}`, s1, escursione()),
    await chiama('delete', `/api/escursioni/${id}`, s1),
    await chiama('post', `/api/escursioni/${id}/gruppi`, s1, g),
    await chiama('put', '/api/gruppi/1', s1, g),
    await chiama('delete', '/api/gruppi/1', s1),
  ];
  expect(risposte.map((r) => r.status)).toEqual(Array(7).fill(403));
});

test('modifica: cambiano dati, docenti, rubrica e discipline', async () => {
  const e = await nuovaEscursione();
  const b = docenti.find((d) => d.cognome === 'Botanica').id;
  const r = await chiama('put', `/api/escursioni/${e.id}`, geologia,
    escursione({ nome: 'Val Venegia 2', tipo: 'giornata_intera', orario_rientro: '17:00', discipline: ['botanica', 'chimica'], docenti: [b] }));
  expect(r.status).toBe(200);
  expect(r.body).toMatchObject({ nome: 'Val Venegia 2', tipo: 'giornata_intera', orario_rientro: '17:00' });
  expect([...r.body.discipline].sort()).toEqual(['botanica', 'chimica']);
  expect(r.body.docenti).toHaveLength(2); // chi modifica resta assegnato
  // ora anche il docente di botanica la gestisce ed è in rubrica
  const pacchetto = await chiama('get', `/api/escursioni/${e.id}/pacchetto`, botanica);
  expect(pacchetto.status).toBe(200);
  expect(pacchetto.body.contatti.filter((c) => c.ruolo === 'Docente')).toHaveLength(2);
  expect(pacchetto.body.contatti.filter((c) => c.telefono === '112')).toHaveLength(1);
});

test('gruppi: creazione, modifica, cambio del leader ed eliminazione', async () => {
  const e = await nuovaEscursione();
  const id = await nuovoGruppo(e.id, gruppo('G1', 0, 1, 2));
  // lo studente vede l'escursione con il suo gruppo
  const diS1 = (await chiama('get', '/api/escursioni', s1)).body.find((x) => x.id === e.id);
  expect(diS1).toMatchObject({ gruppo_id: id, gruppo_nome: 'G1', leader_id: studenti[0].id });

  const r = await chiama('put', `/api/gruppi/${id}`, geologia, gruppo('Marmotte', 1, 3));
  expect(r.status).toBe(200);
  const [g] = (await chiama('get', `/api/escursioni/${e.id}`, geologia)).body.gruppi;
  expect(g).toMatchObject({ id, nome: 'Marmotte', leader_id: studenti[1].id });
  expect(g.studenti.map((s) => s.id)).toEqual([studenti[1].id, studenti[3].id]);
  expect((await chiama('get', `/api/escursioni/${e.id}/pacchetto`, s1)).status).toBe(403); // non è più nel gruppo

  expect((await chiama('delete', `/api/gruppi/${id}`, botanica)).status).toBe(403);
  expect((await chiama('delete', `/api/gruppi/${id}`, geologia)).status).toBe(204);
  expect((await chiama('delete', `/api/gruppi/${id}`, geologia)).status).toBe(404);
  expect(await prisma.appartenenza.count({ where: { escursione_id: e.id } })).toBe(0);
});

test('gruppi: da 1 a 7 studenti, leader interno, niente doppioni', async () => {
  const e = await nuovaEscursione();
  const id = await nuovoGruppo(e.id, gruppo('G1', 0, 1, 2, 3, 4, 5, 6)); // 7 studenti: il massimo
  const crea = async (dati) => (await chiama('post', `/api/escursioni/${e.id}/gruppi`, geologia, dati));

  expect((await crea(gruppo('G2', 7, 8, 9, 10, 11, 12, 13, 14))).status).toBe(422);          // 8 studenti
  expect((await crea({ nome: 'G2', studenti: [], leader_id: studenti[7].id })).status).toBe(422);
  expect((await crea({ ...gruppo('G2', 7, 8), leader_id: studenti[9].id })).status).toBe(422); // leader esterno
  expect((await crea({ ...gruppo('G2', 7, 8), leader_id: null })).status).toBe(422);
  expect((await crea(gruppo('', 7))).status).toBe(422);
  const doppioNome = await crea(gruppo(' g1 ', 7));
  expect([doppioNome.status, doppioNome.body.errore]).toEqual([409, 'Esiste già un gruppo «G1»']);
  const occupato = await crea(gruppo('G2', 7, 0));
  expect([occupato.status, occupato.body.errore]).toEqual([409, 'Studente Prova 01 è già nel gruppo G1']);
  const docente = { nome: 'G2', studenti: [docenti[0].id], leader_id: docenti[0].id };
  expect((await crea(docente)).status).toBe(422); // un docente non è uno studente

  // lo stesso studente può stare in un gruppo di un'altra escursione, e G1 si salva senza cambiare nome
  expect((await chiama('put', `/api/gruppi/${id}`, geologia, gruppo('G1', 0, 1))).status).toBe(200);
  expect((await crea(gruppo('G2', 7))).status).toBe(201);
  expect(await prisma.gruppo.count({ where: { escursione_id: e.id } })).toBe(2);
});

test('due docenti che assegnano lo stesso studente nello stesso momento: ne riesce uno solo', async () => {
  const e = await nuovaEscursione();
  const r = await Promise.all(['A', 'B', 'C'].map((n) => chiama('post', `/api/escursioni/${e.id}/gruppi`, geologia, gruppo(n, 0))));
  expect(r.map((x) => x.status).sort()).toEqual([201, 409, 409]);
});

test('non si elimina ciò che contiene già delle rilevazioni', async () => {
  const id = ESCURSIONE_DI_PROVA;
  const prima = await prisma.rilevazione.count();
  expect(prima).toBeGreaterThan(0);
  expect((await chiama('delete', `/api/escursioni/${id}`, geologia)).status).toBe(409);
  const d = (await chiama('get', `/api/escursioni/${id}`, geologia)).body;
  const g1 = d.gruppi.find((g) => g.nome === 'G1');
  expect((await chiama('delete', `/api/gruppi/${g1.id}`, geologia)).status).toBe(409);
  const senzaChimica = await chiama('put', `/api/escursioni/${id}`, geologia, { ...d, discipline: ['geologia', 'botanica'] });
  expect([senzaChimica.status, senzaChimica.body.errore]).toEqual([409, 'Non si può togliere chimica: ci sono già delle rilevazioni']);
  // la modifica rifiutata non ha cambiato niente, nemmeno i docenti
  expect((await chiama('get', `/api/escursioni/${id}`, geologia)).body).toEqual(d);
  expect(await prisma.rilevazione.count()).toBe(prima);

  const vuota = await nuovaEscursione();
  await nuovoGruppo(vuota.id, gruppo('G1', 0));
  expect((await chiama('delete', `/api/escursioni/${vuota.id}`, geologia)).status).toBe(204);
  expect((await chiama('get', `/api/escursioni/${vuota.id}`, geologia)).status).toBe(403);
});

// Rilevazione di chimica completa, senza punto di campionamento
function chimica(id, attivitaId, gruppoId) {
  const misura = (parametro, valore) => ({ id: crypto.randomUUID(), parametro, valore, misurata_il: Date.now() });
  return {
    id_modifica: crypto.randomUUID(), tipo: 'rilevazione', versione_base: 0,
    rilevazione: {
      rilevazione: {
        id, attivita_id: attivitaId, gruppo_id: gruppoId, punto_id: null, lat: 46.31, lon: 11.74, accuratezza_m: 7,
        fonte_posizione: 'gps', stato: 'consegnata', versione_config: 1, creata_il: Date.now(), modificata_il: Date.now(),
      },
      misure: [misura('temperatura', 8.5), misura('ph', 7.2), misura('conducibilita', 150), misura('ossigeno', 10.5)],
    },
  };
}
const push = (token, el) => chiama('post', '/api/sync/push', token, { elementi: [el] });

test('in un\'escursione nuova il gruppo lavora subito: chimica senza punti e cambio del leader', async () => {
  const e = await nuovaEscursione();
  const id = await nuovoGruppo(e.id, gruppo('G1', 0, 1));
  const pacchetto = (await chiama('get', `/api/escursioni/${e.id}/pacchetto`, s1)).body;
  const attivita = pacchetto.attivita.find((a) => a.disciplina === 'chimica').id;

  // senza punti di campionamento basta la posizione GPS
  expect((await push(s1, chimica(crypto.randomUUID(), attivita, id))).body.risultati[0]).toMatchObject({ esito: 'applicata', stato: 'consegnata' });
  expect((await push(s2, chimica(crypto.randomUUID(), attivita, id))).body.risultati[0].motivo).toMatch(/leader/);
  // il docente nomina leader il secondo studente: i permessi si scambiano subito
  await chiama('put', `/api/gruppi/${id}`, geologia, gruppo('G1', 1, 0));
  expect((await push(s2, chimica(crypto.randomUUID(), attivita, id))).body.risultati[0].esito).toBe('applicata');
  expect((await push(s1, chimica(crypto.randomUUID(), attivita, id))).body.risultati[0].motivo).toMatch(/leader/);
  // se il gruppo cambia nome i telefoni ricevono di nuovo le rilevazioni, con il nome nuovo
  const pull = async (dopo) => (await chiama('get', `/api/sync/pull?escursione=${e.id}&dopo=${dopo}`, s1)).body;
  const { cursore } = await pull(0);
  expect((await pull(cursore)).rilevazioni).toHaveLength(0);
  await chiama('put', `/api/gruppi/${id}`, geologia, gruppo('Aquile', 1, 0));
  expect((await pull(cursore)).rilevazioni.map((x) => x.rilevazione.gruppo_nome)).toEqual(['Aquile', 'Aquile']);
  // adesso il gruppo e l'escursione non si possono più eliminare
  expect((await chiama('delete', `/api/gruppi/${id}`, geologia)).status).toBe(409);
  expect((await chiama('delete', `/api/escursioni/${e.id}`, geologia)).status).toBe(409);
});

test('la disciplina chimica chiede il punto solo se l\'escursione ha dei punti', async () => {
  const campi = async (id) => {
    const p = (await chiama('get', `/api/escursioni/${id}/pacchetto`, geologia)).body;
    return JSON.parse(p.attivita.find((a) => a.disciplina === 'chimica').campi);
  };
  expect((await campi((await nuovaEscursione()).id)).punto_obbligatorio).toBe(false);
  expect((await campi(ESCURSIONE_DI_PROVA)).punto_obbligatorio).toBe(true);
  const e = await nuovaEscursione({ discipline: ['geologia'] });
  await prisma.punto_campionamento.create({ data: { escursione_id: e.id, codice: 'P1', lat: 46.3, lon: 11.7 } });
  await chiama('put', `/api/escursioni/${e.id}`, geologia, escursione());
  expect((await campi(e.id)).punto_obbligatorio).toBe(true);
});

test('un SOS inviato dopo il cambio di gruppo non va perso', async () => {
  const e = await nuovaEscursione();
  const vecchio = await nuovoGruppo(e.id, gruppo('G1', 0, 1));
  await chiama('put', `/api/gruppi/${vecchio}`, geologia, gruppo('G1', 0));
  const nuovo = await nuovoGruppo(e.id, gruppo('G2', 1));
  const id = crypto.randomUUID();
  // il telefono di s2 non ha ancora aggiornato il pacchetto: manda il gruppo vecchio
  const r = await push(s2, { id_modifica: crypto.randomUUID(), tipo: 'evento_sos', evento_sos: { id, gruppo_id: vecchio, avvenuto_il: Date.now(), sms_inviato: 1 } });
  expect(r.body.risultati[0].esito).toBe('applicata');
  expect((await prisma.evento_sos.findUnique({ where: { id } })).gruppo_id).toBe(nuovo);
  expect((await chiama('delete', `/api/gruppi/${nuovo}`, geologia)).status).toBe(409); // c'è un SOS registrato
});
