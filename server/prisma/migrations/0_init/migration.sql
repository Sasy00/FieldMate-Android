-- FieldMate – migrazione iniziale del database del server (schema di fieldmate_v2.dbml, D5 Sezione 3.1).
-- Le tabelle sono generate da schema.prisma con «prisma migrate diff --from-empty --to-schema prisma/schema.prisma».
-- A mano sono aggiunte le parti che Prisma non esprime: la sequenza modifica_seq (cursore della sincronizzazione)
-- e i vincoli CHECK descritti nel D5.

-- Sequenza: ogni modifica a una rilevazione riceve un numero seq crescente (D5, «versioni e cursore»)
CREATE SEQUENCE "modifica_seq";

-- CreateSchema
CREATE SCHEMA IF NOT EXISTS "public";

-- CreateTable
CREATE TABLE "utente" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "email" TEXT NOT NULL,
    "nome" TEXT NOT NULL,
    "cognome" TEXT NOT NULL,
    "ruolo" TEXT NOT NULL,
    "password_hash" TEXT NOT NULL,
    "telefono" TEXT,
    "tentativi_falliti" INTEGER NOT NULL DEFAULT 0,
    "bloccato_fino" TIMESTAMPTZ(6),
    "attivo" BOOLEAN NOT NULL DEFAULT true,
    "creato_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "utente_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "anno_accademico" (
    "id" SERIAL NOT NULL,
    "etichetta" TEXT NOT NULL,

    CONSTRAINT "anno_accademico_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "escursione" (
    "id" SERIAL NOT NULL,
    "anno_id" INTEGER NOT NULL,
    "nome" TEXT NOT NULL,
    "tipo" TEXT NOT NULL,
    "data" DATE NOT NULL,
    "orario_rientro" TIME(6),
    "area_mappa" JSONB,
    "creata_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "escursione_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "escursione_docente" (
    "escursione_id" INTEGER NOT NULL,
    "docente_id" UUID NOT NULL,

    CONSTRAINT "escursione_docente_pkey" PRIMARY KEY ("escursione_id","docente_id")
);

-- CreateTable
CREATE TABLE "gruppo" (
    "id" SERIAL NOT NULL,
    "escursione_id" INTEGER NOT NULL,
    "nome" TEXT NOT NULL,
    "leader_id" UUID,

    CONSTRAINT "gruppo_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "appartenenza" (
    "utente_id" UUID NOT NULL,
    "gruppo_id" INTEGER NOT NULL,
    "escursione_id" INTEGER NOT NULL,

    CONSTRAINT "appartenenza_pkey" PRIMARY KEY ("utente_id","gruppo_id")
);

-- CreateTable
CREATE TABLE "attivita" (
    "id" SERIAL NOT NULL,
    "escursione_id" INTEGER NOT NULL,
    "disciplina" TEXT NOT NULL,
    "nome" TEXT NOT NULL,

    CONSTRAINT "attivita_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "configurazione" (
    "attivita_id" INTEGER NOT NULL,
    "versione" INTEGER NOT NULL,
    "campi" JSONB NOT NULL,
    "regole_visibilita" JSONB NOT NULL,
    "pubblicata_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "configurazione_pkey" PRIMARY KEY ("attivita_id","versione")
);

-- CreateTable
CREATE TABLE "punto_campionamento" (
    "id" SERIAL NOT NULL,
    "escursione_id" INTEGER NOT NULL,
    "codice" TEXT NOT NULL,
    "descrizione" TEXT,
    "lat" DOUBLE PRECISION NOT NULL,
    "lon" DOUBLE PRECISION NOT NULL,
    "riservato" BOOLEAN NOT NULL DEFAULT false,

    CONSTRAINT "punto_campionamento_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "contatto_emergenza" (
    "id" SERIAL NOT NULL,
    "escursione_id" INTEGER NOT NULL,
    "nome" TEXT NOT NULL,
    "ruolo" TEXT,
    "telefono" TEXT NOT NULL,

    CONSTRAINT "contatto_emergenza_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "rilevazione" (
    "id" UUID NOT NULL,
    "attivita_id" INTEGER NOT NULL,
    "gruppo_id" INTEGER NOT NULL,
    "autore_id" UUID NOT NULL,
    "punto_id" INTEGER,
    "lat" DOUBLE PRECISION,
    "lon" DOUBLE PRECISION,
    "quota" REAL,
    "accuratezza_m" REAL,
    "fonte_posizione" TEXT,
    "stato" TEXT NOT NULL DEFAULT 'bozza',
    "versione" INTEGER NOT NULL DEFAULT 1,
    "versione_config" INTEGER NOT NULL,
    "versione_catalogo" INTEGER,
    "commento_docente" TEXT,
    "creata_il" TIMESTAMPTZ(6) NOT NULL,
    "modificata_il" TIMESTAMPTZ(6) NOT NULL,
    "ricevuta_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "consegnata_il" TIMESTAMPTZ(6),
    "pubblicata_il" TIMESTAMPTZ(6),
    "seq" BIGINT NOT NULL DEFAULT nextval('modifica_seq'::regclass),

    CONSTRAINT "rilevazione_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "scheda_geologia" (
    "rilevazione_id" UUID NOT NULL,
    "litologia" TEXT,
    "strutture" TEXT,
    "note" TEXT,

    CONSTRAINT "scheda_geologia_pkey" PRIMARY KEY ("rilevazione_id")
);

-- CreateTable
CREATE TABLE "giacitura" (
    "id" UUID NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "tipo" TEXT,
    "direzione" DECIMAL(5,1) NOT NULL,
    "inclinazione" DECIMAL(4,1) NOT NULL,
    "convenzione" TEXT NOT NULL,
    "fonte" TEXT NOT NULL DEFAULT 'manuale',

    CONSTRAINT "giacitura_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "scheda_botanica" (
    "rilevazione_id" UUID NOT NULL,
    "superficie_id" UUID,
    "localita" TEXT,
    "tipo_fisionomico" TEXT,
    "substrato" TEXT,
    "superficie_mq" REAL DEFAULT 16,
    "esposizione" TEXT,
    "inclinazione_gradi" REAL,
    "copertura_totale" INTEGER,
    "altezza_media_cm" REAL,
    "note" TEXT,

    CONSTRAINT "scheda_botanica_pkey" PRIMARY KEY ("rilevazione_id")
);

-- CreateTable
CREATE TABLE "osservazione_specie" (
    "id" UUID NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "specie_id" INTEGER,
    "nome_provvisorio" TEXT,
    "abbondanza" TEXT NOT NULL,

    CONSTRAINT "osservazione_specie_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "misura_chimica" (
    "id" UUID NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "parametro" TEXT NOT NULL,
    "valore" DECIMAL NOT NULL,
    "unita" TEXT NOT NULL,
    "strumento" TEXT,
    "flag_qualita" TEXT NOT NULL DEFAULT 'ok',
    "nota" TEXT,
    "misurata_il" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "misura_chimica_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "foto" (
    "id" UUID NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "percorso_file" TEXT,
    "nota" TEXT,
    "lat" DOUBLE PRECISION,
    "lon" DOUBLE PRECISION,
    "annotazioni" JSONB,
    "scattata_il" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "foto_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "specie" (
    "id" SERIAL NOT NULL,
    "nome_accettato" TEXT NOT NULL,
    "famiglia" TEXT,
    "versione_catalogo" INTEGER NOT NULL,

    CONSTRAINT "specie_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "sinonimo" (
    "nome" TEXT NOT NULL,
    "specie_id" INTEGER NOT NULL,

    CONSTRAINT "sinonimo_pkey" PRIMARY KEY ("nome","specie_id")
);

-- CreateTable
CREATE TABLE "superficie" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "codice" TEXT NOT NULL,
    "lat" DOUBLE PRECISION NOT NULL,
    "lon" DOUBLE PRECISION NOT NULL,
    "orientamento_gradi" REAL,
    "anno_creazione" TEXT,

    CONSTRAINT "superficie_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "dato_storico" (
    "id" BIGSERIAL NOT NULL,
    "anno" TEXT NOT NULL,
    "disciplina" TEXT NOT NULL,
    "punto_codice" TEXT NOT NULL,
    "lat" DOUBLE PRECISION,
    "lon" DOUBLE PRECISION,
    "parametro" TEXT NOT NULL,
    "valore" DECIMAL,
    "valore_testo" TEXT,
    "unita" TEXT,
    "rilevato_il" DATE,
    "fonte" TEXT NOT NULL,
    "importato_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "dato_storico_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "modifica_ricevuta" (
    "id_modifica" UUID NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "esito" TEXT NOT NULL,
    "ricevuta_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "modifica_ricevuta_pkey" PRIMARY KEY ("id_modifica")
);

-- CreateTable
CREATE TABLE "registro_modifiche" (
    "id" BIGSERIAL NOT NULL,
    "rilevazione_id" UUID NOT NULL,
    "autore_id" UUID NOT NULL,
    "azione" TEXT NOT NULL,
    "campo" TEXT,
    "valore_prima" JSONB,
    "valore_dopo" JSONB,
    "commento" TEXT,
    "modificato_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "registro_modifiche_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "evento_sos" (
    "id" UUID NOT NULL,
    "utente_id" UUID NOT NULL,
    "gruppo_id" INTEGER NOT NULL,
    "lat" DOUBLE PRECISION,
    "lon" DOUBLE PRECISION,
    "accuratezza_m" REAL,
    "avvenuto_il" TIMESTAMPTZ(6) NOT NULL,
    "sms_inviato" BOOLEAN NOT NULL DEFAULT false,
    "ricevuto_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "evento_sos_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "check_in" (
    "id" UUID NOT NULL,
    "gruppo_id" INTEGER NOT NULL,
    "utente_id" UUID NOT NULL,
    "lat" DOUBLE PRECISION,
    "lon" DOUBLE PRECISION,
    "avvenuto_il" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "check_in_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "registro_accessi" (
    "id" BIGSERIAL NOT NULL,
    "utente_id" UUID,
    "email" TEXT,
    "evento" TEXT NOT NULL,
    "risorsa" TEXT,
    "avvenuto_il" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "registro_accessi_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "utente_email_key" ON "utente"("email");

-- CreateIndex
CREATE UNIQUE INDEX "anno_accademico_etichetta_key" ON "anno_accademico"("etichetta");

-- CreateIndex
CREATE UNIQUE INDEX "gruppo_escursione_id_nome_key" ON "gruppo"("escursione_id", "nome");

-- CreateIndex
CREATE UNIQUE INDEX "gruppo_id_escursione_id_key" ON "gruppo"("id", "escursione_id");

-- CreateIndex
CREATE UNIQUE INDEX "appartenenza_utente_id_escursione_id_key" ON "appartenenza"("utente_id", "escursione_id");

-- CreateIndex
CREATE UNIQUE INDEX "attivita_escursione_id_disciplina_nome_key" ON "attivita"("escursione_id", "disciplina", "nome");

-- CreateIndex
CREATE UNIQUE INDEX "punto_campionamento_escursione_id_codice_key" ON "punto_campionamento"("escursione_id", "codice");

-- CreateIndex
CREATE INDEX "rilevazione_gruppo_id_idx" ON "rilevazione"("gruppo_id");

-- CreateIndex
CREATE INDEX "rilevazione_attivita_id_idx" ON "rilevazione"("attivita_id");

-- CreateIndex
CREATE INDEX "rilevazione_seq_idx" ON "rilevazione"("seq");

-- CreateIndex
CREATE UNIQUE INDEX "osservazione_specie_rilevazione_id_specie_id_key" ON "osservazione_specie"("rilevazione_id", "specie_id");

-- CreateIndex
CREATE UNIQUE INDEX "specie_nome_accettato_versione_catalogo_key" ON "specie"("nome_accettato", "versione_catalogo");

-- CreateIndex
CREATE UNIQUE INDEX "superficie_codice_key" ON "superficie"("codice");

-- CreateIndex
CREATE UNIQUE INDEX "dato_storico_anno_disciplina_punto_codice_parametro_rilevat_key" ON "dato_storico"("anno", "disciplina", "punto_codice", "parametro", "rilevato_il");

-- AddForeignKey
ALTER TABLE "escursione" ADD CONSTRAINT "escursione_anno_id_fkey" FOREIGN KEY ("anno_id") REFERENCES "anno_accademico"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "escursione_docente" ADD CONSTRAINT "escursione_docente_escursione_id_fkey" FOREIGN KEY ("escursione_id") REFERENCES "escursione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "escursione_docente" ADD CONSTRAINT "escursione_docente_docente_id_fkey" FOREIGN KEY ("docente_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "gruppo" ADD CONSTRAINT "gruppo_escursione_id_fkey" FOREIGN KEY ("escursione_id") REFERENCES "escursione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "gruppo" ADD CONSTRAINT "gruppo_leader_id_fkey" FOREIGN KEY ("leader_id") REFERENCES "utente"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "appartenenza" ADD CONSTRAINT "appartenenza_utente_id_fkey" FOREIGN KEY ("utente_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "appartenenza" ADD CONSTRAINT "appartenenza_gruppo_id_escursione_id_fkey" FOREIGN KEY ("gruppo_id", "escursione_id") REFERENCES "gruppo"("id", "escursione_id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attivita" ADD CONSTRAINT "attivita_escursione_id_fkey" FOREIGN KEY ("escursione_id") REFERENCES "escursione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "configurazione" ADD CONSTRAINT "configurazione_attivita_id_fkey" FOREIGN KEY ("attivita_id") REFERENCES "attivita"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "punto_campionamento" ADD CONSTRAINT "punto_campionamento_escursione_id_fkey" FOREIGN KEY ("escursione_id") REFERENCES "escursione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "contatto_emergenza" ADD CONSTRAINT "contatto_emergenza_escursione_id_fkey" FOREIGN KEY ("escursione_id") REFERENCES "escursione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_attivita_id_fkey" FOREIGN KEY ("attivita_id") REFERENCES "attivita"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_gruppo_id_fkey" FOREIGN KEY ("gruppo_id") REFERENCES "gruppo"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_autore_id_fkey" FOREIGN KEY ("autore_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_punto_id_fkey" FOREIGN KEY ("punto_id") REFERENCES "punto_campionamento"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "scheda_geologia" ADD CONSTRAINT "scheda_geologia_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "giacitura" ADD CONSTRAINT "giacitura_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "scheda_geologia"("rilevazione_id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "scheda_botanica_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "scheda_botanica_superficie_id_fkey" FOREIGN KEY ("superficie_id") REFERENCES "superficie"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "osservazione_specie" ADD CONSTRAINT "osservazione_specie_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "scheda_botanica"("rilevazione_id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "osservazione_specie" ADD CONSTRAINT "osservazione_specie_specie_id_fkey" FOREIGN KEY ("specie_id") REFERENCES "specie"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "misura_chimica" ADD CONSTRAINT "misura_chimica_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "foto" ADD CONSTRAINT "foto_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "sinonimo" ADD CONSTRAINT "sinonimo_specie_id_fkey" FOREIGN KEY ("specie_id") REFERENCES "specie"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "modifica_ricevuta" ADD CONSTRAINT "modifica_ricevuta_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "registro_modifiche" ADD CONSTRAINT "registro_modifiche_rilevazione_id_fkey" FOREIGN KEY ("rilevazione_id") REFERENCES "rilevazione"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "registro_modifiche" ADD CONSTRAINT "registro_modifiche_autore_id_fkey" FOREIGN KEY ("autore_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "evento_sos" ADD CONSTRAINT "evento_sos_utente_id_fkey" FOREIGN KEY ("utente_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "evento_sos" ADD CONSTRAINT "evento_sos_gruppo_id_fkey" FOREIGN KEY ("gruppo_id") REFERENCES "gruppo"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "check_in" ADD CONSTRAINT "check_in_gruppo_id_fkey" FOREIGN KEY ("gruppo_id") REFERENCES "gruppo"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "check_in" ADD CONSTRAINT "check_in_utente_id_fkey" FOREIGN KEY ("utente_id") REFERENCES "utente"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "registro_accessi" ADD CONSTRAINT "registro_accessi_utente_id_fkey" FOREIGN KEY ("utente_id") REFERENCES "utente"("id") ON DELETE SET NULL ON UPDATE CASCADE;


-- ---------------------------------------------------------------- vincoli CHECK (D5, note di fieldmate_v2.dbml)
ALTER TABLE "utente" ADD CONSTRAINT "utente_email_ateneo" CHECK ("email" ~* '^[^@\s]+@(stud\.)?unive\.it$');
ALTER TABLE "utente" ADD CONSTRAINT "utente_ruolo" CHECK ("ruolo" IN ('studente', 'docente', 'amministratore'));
ALTER TABLE "escursione" ADD CONSTRAINT "escursione_tipo" CHECK ("tipo" IN ('mezza_giornata', 'giornata_intera'));
ALTER TABLE "attivita" ADD CONSTRAINT "attivita_disciplina" CHECK ("disciplina" IN ('geologia', 'botanica', 'chimica'));
ALTER TABLE "punto_campionamento" ADD CONSTRAINT "punto_coordinate" CHECK ("lat" BETWEEN -90 AND 90 AND "lon" BETWEEN -180 AND 180);
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_coordinate" CHECK ("lat" BETWEEN -90 AND 90 AND "lon" BETWEEN -180 AND 180);
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_accuratezza" CHECK ("accuratezza_m" >= 0);
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_fonte_posizione" CHECK ("fonte_posizione" IN ('gps', 'manuale', 'non_attendibile'));
ALTER TABLE "rilevazione" ADD CONSTRAINT "rilevazione_stato" CHECK ("stato" IN ('bozza', 'consegnata', 'restituita', 'pubblicata'));
ALTER TABLE "giacitura" ADD CONSTRAINT "giacitura_direzione" CHECK ("direzione" BETWEEN 0 AND 360);
ALTER TABLE "giacitura" ADD CONSTRAINT "giacitura_inclinazione" CHECK ("inclinazione" BETWEEN 0 AND 90);
ALTER TABLE "giacitura" ADD CONSTRAINT "giacitura_convenzione" CHECK ("convenzione" IN ('immersione_inclinazione', 'direzione_inclinazione'));
ALTER TABLE "giacitura" ADD CONSTRAINT "giacitura_fonte" CHECK ("fonte" IN ('manuale', 'sensore'));
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "botanica_esposizione" CHECK ("esposizione" IN ('N', 'NE', 'E', 'SE', 'S', 'SO', 'O', 'NO', 'pianeggiante'));
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "botanica_inclinazione" CHECK ("inclinazione_gradi" BETWEEN 0 AND 90);
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "botanica_superficie" CHECK ("superficie_mq" > 0);
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "botanica_copertura" CHECK ("copertura_totale" BETWEEN 0 AND 100);
ALTER TABLE "scheda_botanica" ADD CONSTRAINT "botanica_altezza" CHECK ("altezza_media_cm" >= 0);
ALTER TABLE "osservazione_specie" ADD CONSTRAINT "osservazione_specie_o_nome" CHECK ("specie_id" IS NOT NULL OR "nome_provvisorio" IS NOT NULL);
ALTER TABLE "misura_chimica" ADD CONSTRAINT "misura_flag" CHECK ("flag_qualita" IN ('ok', 'fuori_range', 'da_verificare'));
ALTER TABLE "misura_chimica" ADD CONSTRAINT "misura_nota_fuori_range" CHECK ("flag_qualita" <> 'fuori_range' OR "nota" IS NOT NULL);
ALTER TABLE "superficie" ADD CONSTRAINT "superficie_orientamento" CHECK ("orientamento_gradi" BETWEEN 0 AND 360);
ALTER TABLE "dato_storico" ADD CONSTRAINT "storico_disciplina" CHECK ("disciplina" IN ('geologia', 'botanica', 'chimica'));
ALTER TABLE "modifica_ricevuta" ADD CONSTRAINT "modifica_esito" CHECK ("esito" IN ('applicata', 'rifiutata'));
