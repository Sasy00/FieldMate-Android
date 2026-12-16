# FieldMate

App Android per le rilevazioni sul campo durante le escursioni didattiche (geologia, botanica, chimica delle acque),
con un server che raccoglie i dati dei gruppi.
Progetto del corso di Ingegneria del Software dell'Università Ca' Foscari di Venezia, team RNPZ.

Questa è la **versione 1.0** descritta nel D5 (documento di progetto): il D5 è il riferimento per requisiti,
architettura e scelte. Le funzioni previste per la 1.1 non ci sono.

## Struttura del repository

| Cartella | Contenuto |
|---|---|
| `app-android/` | App Android in Java + XML (minSdk 24), architettura MVVM: Fragment → ViewModel (LiveData) → Repository → Room |
| `server/` | Server Node.js + Express + Prisma con database PostgreSQL |
| `docker-compose.yml` | PostgreSQL per lo sviluppo (database `fieldmate` e `fieldmate_test`) |

## Cosa serve

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (per PostgreSQL)
- [Node.js](https://nodejs.org/) 20.19 o più recente
- [Android Studio](https://developer.android.com/studio) (contiene JDK e SDK Android; l'app compila con l'SDK 37)

## Avviare il server

Dalla cartella principale del repository:

```powershell
docker compose up -d
```

Poi, nella cartella `server`:

```powershell
cd server
npm install
copy .env.example .env
npm run db:reset
npm start
```

- `npm run db:reset` cancella il database, applica le migrazioni e carica i **dati di prova** (va usato anche per ripartire da zero).
- Il server risponde su `http://localhost:3000/api` (prova: `http://localhost:3000/api/salute` → `{"stato":"ok"}`).
- Le foto caricate dai telefoni finiscono in `server/uploads/`.

### Test del server

Con PostgreSQL avviato (`docker compose up -d`):

```powershell
cd server
npm test
```

I test usano il database `fieldmate_test` (lo ricreano da zero, non toccano i dati di sviluppo) e sono in due file:

- `test/sync.test.js`, la sincronizzazione: invio ripetuto senza doppioni, 100 rilevazioni inviate a blocchi con
  interruzioni, versioni superate rifiutate, solo il leader scrive, consegna, revisione del docente, visibilità
  tra gruppi ed evento SOS;
- `test/gestione.test.js`, la gestione del docente: permessi, creazione e modifica di un'escursione, regole dei gruppi
  e del leader, eliminazioni bloccate se ci sono già dei dati.

## Avviare l'app Android

1. In Android Studio: **File → Open** e scegliere la cartella `app-android` (non quella principale).
2. Attendere la sincronizzazione di Gradle (la prima volta scarica le librerie).
3. Avviare su un emulatore con il pulsante ▶ (configurazione `app`).

L'emulatore raggiunge il server del computer all'indirizzo `10.0.2.2`, già impostato: con il server avviato non serve altro.
Su Android 17 o superiore, al primo accesso l'app chiede il permesso **dispositivi nelle vicinanze** (serve per la
rete locale): va concesso, altrimenti l'app non raggiunge il server sul computer.

Per un **telefono vero** sulla stessa rete Wi-Fi del computer, aggiungere a `app-android/gradle.properties`
l'indirizzo del computer (con la barra finale) e ricompilare:

```properties
fieldmateServer=http://192.168.1.20:3000/api/
```

La versione di debug accetta `http`; la versione di release accetta solo `https`.

### Test dell'app

I test JUnit (controlli dei valori, campi mancanti alla consegna, data dell'escursione) girano sul computer, senza telefono:
in Android Studio tasto destro su `app/src/test` → **Run Tests**, oppure da terminale nella cartella `app-android`:

```powershell
.\gradlew.bat test
```

## Account di prova

Tutti gli account hanno la password **`Prova2026!`**. L'escursione di prova è «Passo Rolle – prova» (15 giugno 2027).

| Ruolo | Email |
|---|---|
| Docenti | `docente.geologia@unive.it`, `docente.botanica@unive.it`, `docente.chimica@unive.it` |
| Gruppo G1 (leader) | `s.prova01@stud.unive.it` — membri da `s.prova02` a `s.prova06` |
| Gruppo G2 (leader) | `s.prova07@stud.unive.it` — membri da `s.prova08` a `s.prova13` |
| Gruppo G3 (leader) | `s.prova14@stud.unive.it` — membri da `s.prova15` a `s.prova20` |

Solo il leader del gruppo crea, modifica e consegna le rilevazioni; gli altri membri le vedono in sola lettura.
Dopo 5 password sbagliate l'account si blocca per 15 minuti.

## Cosa fa la versione 1.0

- **Accesso** con email e password; dopo il primo accesso l'app si apre anche senza rete.
- **Escursione assegnata** e download del **pacchetto offline**: configurazione delle attività, punti di campionamento,
  catalogo delle specie e rubrica di emergenza.
- **Mappa** (OpenStreetMap) con posizione GPS e accuratezza, punti di campionamento e rilevazioni;
  il leader registra un nuovo punto con il GPS o tenendo premuto sulla mappa.
- **Rilevazioni** con tre schede: geologia (litologia, giaciture), botanica (rilievo della vegetazione con le specie
  del catalogo e l'abbondanza), chimica (misure per punto di campionamento). Ogni campo si salva subito sul telefono;
  valori impossibili rifiutati, valori fuori dall'intervallo operativo accettati solo con una nota; foto con nota.
- **Consegna** (solo il leader, solo se non mancano campi obbligatori) e **sincronizzazione** automatica appena c'è
  rete, con la coda di invio, gli identificativi di modifica (niente doppioni) e il rifiuto delle versioni superate.
- **SOS**: si tiene premuto 3 secondi, poi 5 secondi per annullare; registra l'evento, manda un SMS ai docenti con
  la posizione e apre il telefono con il 112. **Rubrica** con orario di rientro, chiamate e SMS.
- **Area docente**: avanzamento dei gruppi, rilevazioni consegnate da pubblicare o restituire con un commento,
  gestione di escursioni e gruppi.

### Gestire escursioni e gruppi (docenti)

Serve la rete. Da **Profilo → Cambia escursione** (oppure subito dopo il primo accesso):

1. **Nuova escursione**: nome, data, orario di rientro, durata, discipline ed eventuali altri docenti.
   Chi la crea è assegnato in automatico; ogni disciplina riceve la sua scheda standard e la rubrica di emergenza
   contiene il 112 e i docenti assegnati.
2. **Gestisci → Nuovo gruppo**: nome, da 1 a 7 studenti e un leader. Uno studente sta in un solo gruppo per escursione
   e vede l'escursione solo quando è in un gruppo.
3. Se si cambia qualcosa dopo che gli studenti hanno scaricato l'escursione, loro toccano **Aggiorna** nell'elenco.

Un'escursione la gestiscono solo i docenti assegnati. Non si può eliminare un'escursione o un gruppo, né togliere
una disciplina, se ci sono già dei dati raccolti sul campo.

### Cosa non si fa dall'app

- Creare gli account e importare il catalogo delle specie: si caricano con `server/prisma/seed.js`.
- Modificare punti di campionamento, campi obbligatori, intervalli e regole di visibilità: le escursioni nuove usano
  le schede standard di `server/src/configurazioni.js`. Non avendo punti di campionamento, in chimica basta la posizione.

Sicurezza (D5, CR-02): il database del telefono non è cifrato ma è escluso dai backup; il token di rinnovo è cifrato
con l'Android Keystore e la password non viene mai salvata.

## Dichiarazione sull'uso dell'intelligenza artificiale

Il codice è stato scritto con l'aiuto di Claude (Anthropic) e rivisto dal team RNPZ.
