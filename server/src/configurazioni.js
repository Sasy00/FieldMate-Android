// Schede standard delle tre discipline (RF04): campi, unità, intervalli e regole di visibilità.
// Le usano i dati di prova (prisma/seed.js) e le escursioni create dal docente (services/gestioneService.js).
// Formato letto da server (src/services/validazione.js) e app (dominio/Configurazione.java).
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

// Attività di un'escursione nuova: nome, campi e regole di visibilità per ogni disciplina.
const ATTIVITA_STANDARD = {
  geologia: { nome: 'Rilevamento geologico', campi: CONFIG_GEOLOGIA },
  botanica: { nome: 'Rilievo della vegetazione', campi: CONFIG_BOTANICA },
  chimica: { nome: 'Chimica delle acque', campi: CONFIG_CHIMICA },
};

module.exports = { CONFIG_GEOLOGIA, CONFIG_BOTANICA, CONFIG_CHIMICA, VISIBILITA, ATTIVITA_STANDARD };
