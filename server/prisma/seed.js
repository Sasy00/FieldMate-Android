// Dati di prova di FieldMate (npm run db:seed, oppure npm run db:reset per ripartire da zero).
// Escursione fittizia «Passo Rolle – prova» con 3 gruppi e 20 studenti, come nei mockup del D5.
// Tutti gli account hanno la password Prova2026!   Numeri di telefono e indirizzi sono inventati.
//
//   Studenti: s.prova01 … s.prova20@stud.unive.it   G1 = 01–06 (leader 01), G2 = 07–13 (leader 07), G3 = 14–20 (leader 14)
//   Docenti:  docente.geologia@unive.it, docente.botanica@unive.it, docente.chimica@unive.it
const bcrypt = require('bcryptjs');

const PASSWORD = 'Prova2026!';

// ---------------------------------------------------------------- configurazioni delle attività (RF04)
// Formato letto da server (src/services/validazione.js) e app (domain/Configurazione.java).
const CONFIG_GEOLOGIA = {
  convenzione: 'immersione_inclinazione',
  posizione_obbligatoria: true,
  giaciture_minime: 1,
  campi: [
    { codice: 'litologia', etichetta: 'Litologia', tipo: 'testo', obbligatorio: true },
    { codice: 'strutture', etichetta: 'Strutture deformative', tipo: 'testo', obbligatorio: false },
    { codice: 'note', etichetta: 'Note', tipo: 'testo', obbligatorio: false },
  ],
};

const CONFIG_BOTANICA = {
  posizione_obbligatoria: true,
  specie_minime: 1,
  scala_abbondanza: ['r', '+', '1', '2', '3', '4', '5'], // Braun-Blanquet
  campi: [
    { codice: 'localita', etichetta: 'Località', tipo: 'testo', obbligatorio: true },
    { codice: 'tipo_fisionomico', etichetta: 'Tipo fisionomico', tipo: 'testo', obbligatorio: false },
    { codice: 'substrato', etichetta: 'Substrato', tipo: 'testo', obbligatorio: true },
    { codice: 'esposizione', etichetta: 'Esposizione', tipo: 'scelta', obbligatorio: true, opzioni: ['N', 'NE', 'E', 'SE', 'S', 'SO', 'O', 'NO', 'pianeggiante'] },
    { codice: 'inclinazione_gradi', etichetta: 'Inclinazione', tipo: 'numero', unita: '°', obbligatorio: true, dominio: [0, 90] },
    { codice: 'copertura_totale', etichetta: 'Copertura totale', tipo: 'numero', unita: '%', obbligatorio: true, dominio: [0, 100], intero: true },
    { codice: 'altezza_media_cm', etichetta: 'Altezza media', tipo: 'numero', unita: 'cm', obbligatorio: true, dominio: [0, 3000] },
    { codice: 'note', etichetta: 'Note', tipo: 'testo', obbligatorio: false },
  ],
};

const CONFIG_CHIMICA = {
  punto_obbligatorio: true,
  // dominio: valori possibili (fuori → rifiutato); operativo: valori attesi (fuori → nota obbligatoria)
  parametri: [
    { codice: 'temperatura', etichetta: "Temperatura dell'acqua", unita: '°C', obbligatorio: true, dominio: [-5, 40], operativo: [0, 25] },
    { codice: 'ph', etichetta: 'pH', unita: '', obbligatorio: true, dominio: [0, 14], operativo: [4, 10] },
    { codice: 'conducibilita', etichetta: 'Conducibilità', unita: 'µS/cm', obbligatorio: true, dominio: [0, 5000], operativo: [10, 2000] },
    { codice: 'ossigeno', etichetta: 'Ossigeno disciolto', unita: 'mg/L', obbligatorio: true, dominio: [0, 20], operativo: [2, 15] },
    { codice: 'torbidita', etichetta: 'Torbidità', unita: 'NTU', obbligatorio: false, dominio: [0, 1000], operativo: [0, 100] },
  ],
};

// Regole di visibilità dei dati degli altri gruppi (D5, Tabella 7)
const VISIBILITA = {
  geologia: { dati_altri_gruppi: 'nessuno' },
  botanica: { dati_altri_gruppi: 'solo_posizione' },
  chimica: { dati_altri_gruppi: 'tutti' },
};

const SPECIE = [
  ['Rhododendron ferrugineum', 'Ericaceae'], ['Vaccinium myrtillus', 'Ericaceae'], ['Vaccinium vitis-idaea', 'Ericaceae'],
  ['Calluna vulgaris', 'Ericaceae'], ['Larix decidua', 'Pinaceae'], ['Pinus cembra', 'Pinaceae'], ['Picea abies', 'Pinaceae'],
  ['Juniperus communis', 'Cupressaceae'], ['Nardus stricta', 'Poaceae'], ['Deschampsia flexuosa', 'Poaceae'],
  ['Arnica montana', 'Asteraceae'], ['Homogyne alpina', 'Asteraceae'], ['Gentiana acaulis', 'Gentianaceae'],
];

async function seed(prisma) {
  const hash = await bcrypt.hash(PASSWORD, 10); // stessa password per tutti: basta calcolare l'hash una volta

  // ---------------------------------------------------------------- utenti
  const docenti = [];
  for (const [i, materia] of ['Geologia', 'Botanica', 'Chimica'].entries()) {
    docenti.push(await prisma.utente.create({
      data: {
        email: `docente.${materia.toLowerCase()}@unive.it`, nome: 'Docente', cognome: materia, ruolo: 'docente',
        password_hash: hash, telefono: `+39 000 000 000${i + 1}`,
      },
    }));
  }
  const studenti = [];
  for (let n = 1; n <= 20; n++) {
    const nn = String(n).padStart(2, '0');
    studenti.push(await prisma.utente.create({
      data: { email: `s.prova${nn}@stud.unive.it`, nome: 'Studente', cognome: `Prova ${nn}`, ruolo: 'studente', password_hash: hash },
    }));
  }

  // ---------------------------------------------------------------- escursione, docenti e gruppi
  const anno = await prisma.anno_accademico.create({ data: { etichetta: '2026/27' } });
  const escursione = await prisma.escursione.create({
    data: {
      anno_id: anno.id, nome: 'Passo Rolle – prova', tipo: 'giornata_intera',
      data: new Date('2027-06-15'), orario_rientro: new Date('1970-01-01T17:30:00Z'),
      area_mappa: { nord: 46.33, sud: 46.27, est: 11.82, ovest: 11.70 },
    },
  });
  for (const d of docenti) await prisma.escursione_docente.create({ data: { escursione_id: escursione.id, docente_id: d.id } });

  // G1: studenti 1–6, G2: 7–13, G3: 14–20; il leader è il primo studente di ogni gruppo (CR-01)
  const composizione = [['G1', 0, 6], ['G2', 6, 13], ['G3', 13, 20]];
  const gruppi = {};
  for (const [nome, da, a] of composizione) {
    const membri = studenti.slice(da, a);
    const gruppo = await prisma.gruppo.create({ data: { escursione_id: escursione.id, nome, leader_id: membri[0].id } });
    for (const s of membri) {
      await prisma.appartenenza.create({ data: { utente_id: s.id, gruppo_id: gruppo.id, escursione_id: escursione.id } });
    }
    gruppi[nome] = gruppo;
  }

  // ---------------------------------------------------------------- attività e configurazioni
  const attivita = {};
  const definizioni = [
    ['geologia', 'Rilevamento geologico al Passo Rolle', CONFIG_GEOLOGIA],
    ['botanica', 'Rilievo della vegetazione', CONFIG_BOTANICA],
    ['chimica', 'Chimica del Rio Vallazza e del Travignolo', CONFIG_CHIMICA],
  ];
  for (const [disciplina, nome, campi] of definizioni) {
    attivita[disciplina] = await prisma.attivita.create({ data: { escursione_id: escursione.id, disciplina, nome } });
    await prisma.configurazione.create({
      data: { attivita_id: attivita[disciplina].id, versione: 1, campi, regole_visibilita: VISIBILITA[disciplina] },
    });
  }

  // ---------------------------------------------------------------- punti (coordinate indicative) e rubrica
  const punti = {};
  const definizioniPunti = [
    ['RV1', 'Rio Vallazza, a monte', 46.3125, 11.7480, false],
    ['RV2', 'Rio Vallazza, a valle', 46.3060, 11.7400, false],
    ['TR1', 'Torrente Travignolo, a monte', 46.3010, 11.7550, false],
    ['TR2', 'Torrente Travignolo, a valle', 46.2950, 11.7300, false],
    ['ST1', 'Stop di geologia 1 (riservato ai docenti)', 46.2980, 11.7870, true],
  ];
  for (const [codice, descrizione, lat, lon, riservato] of definizioniPunti) {
    punti[codice] = await prisma.punto_campionamento.create({
      data: { escursione_id: escursione.id, codice, descrizione, lat, lon, riservato },
    });
  }
  await prisma.contatto_emergenza.createMany({
    data: [
      { escursione_id: escursione.id, nome: 'Numero unico di emergenza', ruolo: 'Emergenze', telefono: '112' },
      ...docenti.map((d) => ({ escursione_id: escursione.id, nome: `${d.nome} ${d.cognome}`, ruolo: 'Docente', telefono: d.telefono })),
    ],
  });

  // ---------------------------------------------------------------- catalogo delle specie (versione 1)
  await prisma.specie.createMany({ data: SPECIE.map(([nome, famiglia]) => ({ nome_accettato: nome, famiglia, versione_catalogo: 1 })) });

  // ---------------------------------------------------------------- alcune rilevazioni di esempio
  const ora = (hhmm) => new Date(`2027-06-15T${hhmm}:00+02:00`);
  const misura = (id, parametro, valore, unita, hhmm) => ({
    id, parametro, valore, unita, strumento: 'Sonda multiparametrica', flag_qualita: 'ok', misurata_il: ora(hhmm),
  });

  // G1: chimica a RV1, consegnata (il docente la può pubblicare o restituire)
  await prisma.rilevazione.create({
    data: {
      id: '11111111-0000-4000-8000-000000000001', attivita_id: attivita.chimica.id, gruppo_id: gruppi.G1.id,
      autore_id: studenti[0].id, punto_id: punti.RV1.id, lat: 46.3126, lon: 11.7481, quota: 1890, accuratezza_m: 6,
      fonte_posizione: 'gps', stato: 'consegnata', versione_config: 1,
      creata_il: ora('10:05'), modificata_il: ora('10:20'), consegnata_il: ora('10:21'),
      misure: {
        create: [
          misura('11111111-0000-4000-8000-0000000000a1', 'temperatura', 8.4, '°C', '10:08'),
          misura('11111111-0000-4000-8000-0000000000a2', 'ph', 7.6, '', '10:10'),
          misura('11111111-0000-4000-8000-0000000000a3', 'conducibilita', 145, 'µS/cm', '10:12'),
          misura('11111111-0000-4000-8000-0000000000a4', 'ossigeno', 10.9, 'mg/L', '10:15'),
        ],
      },
    },
  });

  // G2: chimica a RV1, consegnata (gli altri gruppi ne vedono le misure: regola «tutti»)
  await prisma.rilevazione.create({
    data: {
      id: '22222222-0000-4000-8000-000000000001', attivita_id: attivita.chimica.id, gruppo_id: gruppi.G2.id,
      autore_id: studenti[6].id, punto_id: punti.RV1.id, lat: 46.3124, lon: 11.7479, quota: 1889, accuratezza_m: 9,
      fonte_posizione: 'gps', stato: 'consegnata', versione_config: 1,
      creata_il: ora('10:40'), modificata_il: ora('10:48'), consegnata_il: ora('10:50'),
      misure: {
        create: [
          misura('22222222-0000-4000-8000-0000000000a1', 'temperatura', 8.9, '°C', '10:41'),
          misura('22222222-0000-4000-8000-0000000000a2', 'ph', 7.4, '', '10:43'),
          misura('22222222-0000-4000-8000-0000000000a3', 'conducibilita', 151, 'µS/cm', '10:45'),
          misura('22222222-0000-4000-8000-0000000000a4', 'ossigeno', 10.2, 'mg/L', '10:47'),
        ],
      },
    },
  });

  // G3: botanica, ancora in bozza (la vede solo il gruppo G3)
  await prisma.rilevazione.create({
    data: {
      id: '33333333-0000-4000-8000-000000000001', attivita_id: attivita.botanica.id, gruppo_id: gruppi.G3.id,
      autore_id: studenti[13].id, lat: 46.2993, lon: 11.7802, quota: 1985, accuratezza_m: 5, fonte_posizione: 'gps',
      stato: 'bozza', versione_config: 1, creata_il: ora('11:10'), modificata_il: ora('11:35'),
      scheda_botanica: {
        create: {
          localita: 'Passo Rolle, versante est', substrato: 'silicatico', esposizione: 'E', inclinazione_gradi: 20,
          copertura_totale: 90,
        },
      },
    },
  });
  const rododendro = await prisma.specie.findFirst({ where: { nome_accettato: 'Rhododendron ferrugineum' } });
  await prisma.osservazione_specie.create({
    data: { id: '33333333-0000-4000-8000-0000000000b1', rilevazione_id: '33333333-0000-4000-8000-000000000001', specie_id: rododendro.id, abbondanza: '3' },
  });
}

module.exports = seed;

// Eseguito da riga di comando: node prisma/seed.js
if (require.main === module) {
  const { prisma } = require('../src/prisma');
  seed(prisma)
    .then(() => console.log('Dati di prova caricati'))
    .catch((e) => { console.error(e.message); process.exitCode = 1; })
    .finally(() => prisma.$disconnect());
}
