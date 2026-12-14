// Regole di validazione delle schede (RF12, RF22, RF26).
// Sono le stesse del Validatore dell'app (app-android/.../domain/Validatore.java) e si leggono dalla
// configurazione dell'attività: così un dato non valido non entra nel database centrale anche se l'app
// non è aggiornata (D5, Sezione 3.2).
//
// La configurazione (colonna configurazione.campi) contiene:
//   campi:      campi della scheda di geologia o botanica  {codice, etichetta, tipo, obbligatorio, dominio, opzioni, intero}
//   parametri:  parametri della chimica                    {codice, etichetta, unita, obbligatorio, dominio, operativo}
//   giaciture_minime, specie_minime, scala_abbondanza, punto_obbligatorio, posizione_obbligatoria

const vuoto = (v) => v === undefined || v === null || (typeof v === 'string' && v.trim() === '');

// Scheda della disciplina dentro i dati inviati dal telefono (stessa forma di RilevazioneCompleta).
function schedaDi(disciplina, dati) {
  if (disciplina === 'geologia') return dati.schedaGeologia || {};
  if (disciplina === 'botanica') return dati.schedaBotanica || {};
  return {};
}

// Controlla il valore di un campo della scheda; restituisce il messaggio di errore oppure null.
function erroreCampo(campo, valore) {
  if (vuoto(valore)) return null; // un campo vuoto non è un errore: al massimo è un campo mancante
  if (campo.tipo === 'numero') {
    if (typeof valore !== 'number' || Number.isNaN(valore)) return `${campo.etichetta}: serve un numero`;
    if (campo.intero && !Number.isInteger(valore)) return `${campo.etichetta}: serve un numero intero`;
    if (campo.dominio && (valore < campo.dominio[0] || valore > campo.dominio[1])) {
      return `${campo.etichetta}: valore impossibile (${campo.dominio[0]}–${campo.dominio[1]})`;
    }
  }
  if (campo.tipo === 'scelta' && !(campo.opzioni || []).includes(valore)) return `${campo.etichetta}: valore non ammesso`;
  return null;
}

// Misure di chimica: fuori dal dominio → rifiutata; fuori dall'intervallo operativo → flag «fuori_range»
// con nota obbligatoria (classi C2, C3, C4 della Tabella 3 del D4). Imposta anche flag e unità della misura.
function controllaMisure(config, misure) {
  const errori = [];
  const parametri = config.parametri || [];
  const visti = new Set();
  for (const m of misure) {
    const p = parametri.find((x) => x.codice === m.parametro);
    if (!p) { errori.push(`Parametro sconosciuto: ${m.parametro}`); continue; }
    if (visti.has(p.codice)) { errori.push(`${p.etichetta}: una sola misura per parametro`); continue; }
    visti.add(p.codice);
    if (typeof m.valore !== 'number' || Number.isNaN(m.valore)) { errori.push(`${p.etichetta}: serve un numero`); continue; }
    if (m.valore < p.dominio[0] || m.valore > p.dominio[1]) {
      errori.push(`${p.etichetta}: valore impossibile (${p.dominio[0]}–${p.dominio[1]})`);
      continue;
    }
    const fuori = m.valore < p.operativo[0] || m.valore > p.operativo[1];
    if (fuori && vuoto(m.nota)) errori.push(`${p.etichetta}: fuori dall'intervallo operativo, serve una nota`);
    m.flag_qualita = fuori ? 'fuori_range' : 'ok';
    m.unita = p.unita;
  }
  return errori;
}

// Giaciture di geologia: direzione 0–360°, inclinazione 0–90° (RF15).
function controllaGiaciture(giaciture) {
  const errori = [];
  for (const g of giaciture) {
    if (!(g.direzione >= 0 && g.direzione <= 360)) errori.push(`Direzione ${g.direzione} fuori da 0–360°`);
    if (!(g.inclinazione >= 0 && g.inclinazione <= 90)) errori.push(`Inclinazione ${g.inclinazione} fuori da 0–90°`);
  }
  return errori;
}

// Specie di botanica: abbondanza nella scala configurata e nessun doppione (RF17).
function controllaSpecie(config, specie) {
  const errori = [];
  const scala = config.scala_abbondanza || [];
  const viste = new Set();
  for (const o of specie) {
    if (o.specie_id === undefined || o.specie_id === null) { errori.push('Specie mancante'); continue; }
    if (viste.has(o.specie_id)) errori.push('Specie già presente nel rilievo');
    viste.add(o.specie_id);
    if (!scala.includes(String(o.abbondanza))) errori.push(`Abbondanza «${o.abbondanza}» fuori dalla scala ${scala.join(', ')}`);
  }
  return errori;
}

// Tutti i controlli sui valori di una rilevazione; restituisce l'elenco degli errori (vuoto se è tutto valido).
function controlla(disciplina, config, dati) {
  const scheda = schedaDi(disciplina, dati);
  const errori = [];
  for (const campo of config.campi || []) {
    const errore = erroreCampo(campo, scheda[campo.codice]);
    if (errore) errori.push(errore);
  }
  if (disciplina === 'geologia') errori.push(...controllaGiaciture(dati.giaciture || []));
  if (disciplina === 'botanica') errori.push(...controllaSpecie(config, dati.specie || []));
  if (disciplina === 'chimica') errori.push(...controllaMisure(config, dati.misure || []));
  return errori;
}

// Campi obbligatori ancora vuoti: se l'elenco è vuoto la rilevazione si può consegnare (RF26).
function campiMancanti(disciplina, config, dati) {
  const r = dati.rilevazione || {};
  const scheda = schedaDi(disciplina, dati);
  const mancanti = [];
  if (config.posizione_obbligatoria && (vuoto(r.lat) || vuoto(r.lon))) mancanti.push('Posizione');
  if (config.punto_obbligatorio && vuoto(r.punto_id)) mancanti.push('Punto di campionamento');
  for (const campo of config.campi || []) {
    if (campo.obbligatorio && vuoto(scheda[campo.codice])) mancanti.push(campo.etichetta);
  }
  for (const p of config.parametri || []) {
    if (p.obbligatorio && !(dati.misure || []).some((m) => m.parametro === p.codice)) mancanti.push(p.etichetta);
  }
  if ((dati.giaciture || []).length < (config.giaciture_minime || 0)) mancanti.push('Giaciture');
  if ((dati.specie || []).length < (config.specie_minime || 0)) mancanti.push('Specie');
  return mancanti;
}

module.exports = { controlla, campiMancanti };
