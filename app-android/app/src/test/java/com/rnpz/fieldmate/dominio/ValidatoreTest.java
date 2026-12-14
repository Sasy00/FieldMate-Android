package com.rnpz.fieldmate.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.rnpz.fieldmate.dati.RilevazioneCompleta;
import com.rnpz.fieldmate.dati.entita.GiacituraEntity;
import com.rnpz.fieldmate.dati.entita.MisuraChimicaEntity;
import com.rnpz.fieldmate.dati.entita.OsservazioneSpecieEntity;
import com.rnpz.fieldmate.dati.entita.RilevazioneEntity;
import com.rnpz.fieldmate.dati.entita.SchedaBotanicaEntity;
import com.rnpz.fieldmate.dati.entita.SchedaGeologiaEntity;

import org.junit.Test;

import java.util.List;

/**
 * Test del Validatore (D5, piano di test): controlli dei valori mentre si compila e campi mancanti alla consegna.
 * Le configurazioni sono le stesse dei dati di prova del server (server/prisma/seed.js).
 * Si eseguono sul computer, senza telefono: ./gradlew test
 */
public class ValidatoreTest {

    private static final Configurazione CHIMICA = Configurazione.da("{"
            + "\"punto_obbligatorio\": true,"
            + "\"parametri\": ["
            + "  {\"codice\": \"temperatura\", \"etichetta\": \"Temperatura dell'acqua\", \"unita\": \"°C\", \"obbligatorio\": true, \"dominio\": [-5, 40], \"operativo\": [0, 25]},"
            + "  {\"codice\": \"ph\", \"etichetta\": \"pH\", \"unita\": \"\", \"obbligatorio\": true, \"dominio\": [0, 14], \"operativo\": [4, 10]},"
            + "  {\"codice\": \"torbidita\", \"etichetta\": \"Torbidità\", \"unita\": \"NTU\", \"obbligatorio\": false, \"dominio\": [0, 1000], \"operativo\": [0, 100]}"
            + "]}");

    private static final Configurazione BOTANICA = Configurazione.da("{"
            + "\"posizione_obbligatoria\": true, \"specie_minime\": 1,"
            + "\"scala_abbondanza\": [\"r\", \"+\", \"1\", \"2\", \"3\", \"4\", \"5\"],"
            + "\"campi\": ["
            + "  {\"codice\": \"localita\", \"etichetta\": \"Località\", \"tipo\": \"testo\", \"obbligatorio\": true},"
            + "  {\"codice\": \"esposizione\", \"etichetta\": \"Esposizione\", \"tipo\": \"scelta\", \"obbligatorio\": true, \"opzioni\": [\"N\", \"NE\", \"E\", \"SE\", \"S\", \"SO\", \"O\", \"NO\", \"pianeggiante\"]},"
            + "  {\"codice\": \"inclinazione_gradi\", \"etichetta\": \"Inclinazione\", \"tipo\": \"numero\", \"unita\": \"°\", \"obbligatorio\": true, \"dominio\": [0, 90]},"
            + "  {\"codice\": \"copertura_totale\", \"etichetta\": \"Copertura totale\", \"tipo\": \"numero\", \"unita\": \"%\", \"obbligatorio\": true, \"dominio\": [0, 100], \"intero\": true},"
            + "  {\"codice\": \"note\", \"etichetta\": \"Note\", \"tipo\": \"testo\", \"obbligatorio\": false}"
            + "]}");

    private static final Configurazione GEOLOGIA = Configurazione.da("{"
            + "\"convenzione\": \"immersione_inclinazione\", \"posizione_obbligatoria\": true, \"giaciture_minime\": 1,"
            + "\"campi\": [{\"codice\": \"litologia\", \"etichetta\": \"Litologia\", \"tipo\": \"testo\", \"obbligatorio\": true}]}");

    private final Validatore validatore = new Validatore();

    // ---------------------------------------------------------------- numeri

    @Test
    public void numeroAccettaVirgolaEPunto() {
        assertEquals(7.5, Validatore.numero("7,5"), 0.0);
        assertEquals(7.5, Validatore.numero(" 7.5 "), 0.0);
        assertEquals(-2.0, Validatore.numero("-2"), 0.0);
        assertEquals(3.0, Validatore.numero(3), 0.0);
        assertNull(Validatore.numero("sette"));
        assertNull(Validatore.numero(""));
        assertNull(Validatore.numero(null));
        assertNull(Validatore.numero("NaN"));
    }

    // ---------------------------------------------------------------- chimica: dominio e intervallo operativo (RF22)

    @Test
    public void phNelIntervalloOperativoEValido() {
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("ph", "7,2", CHIMICA));
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("ph", "4", CHIMICA)); // estremi compresi
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("ph", "10", CHIMICA));
    }

    @Test
    public void phFuoriIntervalloOperativoRichiedeLaNota() {
        Validatore.Esito esito = validatore.valida("ph", "11", CHIMICA);
        assertEquals(Validatore.Esito.FUORI_RANGE, esito);
        assertFalse(esito.salvabile());
        assertTrue(validatore.messaggio(esito, null, CHIMICA.parametro("ph").operativo).contains("nota"));
    }

    @Test
    public void phImpossibileERifiutato() {
        Validatore.Esito esito = validatore.valida("ph", "15", CHIMICA);
        assertEquals(Validatore.Esito.FUORI_DOMINIO, esito);
        assertEquals("Valore impossibile: ammesso da 0 a 14",
                validatore.messaggio(esito, CHIMICA.parametro("ph").dominio, null));
        assertEquals(Validatore.Esito.FUORI_DOMINIO, validatore.valida("temperatura", "-6", CHIMICA));
    }

    @Test
    public void testoAlPostoDelNumero() {
        assertEquals(Validatore.Esito.NON_NUMERICO, validatore.valida("ph", "acido", CHIMICA));
    }

    @Test
    public void valoreVuotoNonEUnErrore() {
        Validatore.Esito esito = validatore.valida("ph", "  ", CHIMICA);
        assertEquals(Validatore.Esito.VUOTO, esito);
        assertTrue(esito.salvabile());
        assertNull(validatore.messaggio(esito, null, null));
    }

    @Test
    public void codiceSconosciuto() {
        assertEquals(Validatore.Esito.CAMPO_SCONOSCIUTO, validatore.valida("salinita", "3", CHIMICA));
    }

    // ---------------------------------------------------------------- botanica: numeri interi e scelte

    @Test
    public void coperturaDeveEssereIntera() {
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("copertura_totale", "85", BOTANICA));
        assertEquals(Validatore.Esito.NON_INTERO, validatore.valida("copertura_totale", "85,5", BOTANICA));
        assertEquals(Validatore.Esito.FUORI_DOMINIO, validatore.valida("copertura_totale", "120", BOTANICA));
    }

    @Test
    public void sceltaSoloTraLeOpzioni() {
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("esposizione", "NE", BOTANICA));
        assertEquals(Validatore.Esito.NON_AMMESSO, validatore.valida("esposizione", "Nord", BOTANICA));
    }

    @Test
    public void testoLiberoSempreValido() {
        assertEquals(Validatore.Esito.VALIDO, validatore.valida("localita", "Passo Rolle, versante est", BOTANICA));
    }

    // ---------------------------------------------------------------- giaciture: intervalli fissi

    @Test
    public void direzioneEInclinazione() {
        assertEquals(Validatore.Esito.VALIDO, validatore.validaIntervallo("360", 0, 360));
        assertEquals(Validatore.Esito.FUORI_DOMINIO, validatore.validaIntervallo("361", 0, 360));
        assertEquals(Validatore.Esito.FUORI_DOMINIO, validatore.validaIntervallo("-1", 0, 90));
        assertEquals(Validatore.Esito.VUOTO, validatore.validaIntervallo("", 0, 90));
    }

    // ---------------------------------------------------------------- campi mancanti alla consegna (RF26)

    @Test
    public void chimicaVuotaHaTuttiGliObbligatoriMancanti() {
        RilevazioneCompleta r = nuova();
        List<String> mancanti = validatore.campiMancanti(r, CHIMICA);
        assertTrue(mancanti.contains("Punto di campionamento"));
        assertTrue(mancanti.contains("Temperatura dell'acqua"));
        assertTrue(mancanti.contains("pH"));
        assertFalse("la torbidità è facoltativa", mancanti.contains("Torbidità"));
        assertEquals(3, mancanti.size());
    }

    @Test
    public void chimicaCompletaSiPuoConsegnare() {
        RilevazioneCompleta r = nuova();
        r.rilevazione.punto_id = 1;
        r.misure.add(misura("temperatura", 9.5));
        r.misure.add(misura("ph", 7.8));
        assertTrue(validatore.campiMancanti(r, CHIMICA).isEmpty());
    }

    @Test
    public void botanicaRichiedePosizioneCampiESpecie() {
        RilevazioneCompleta r = nuova();
        r.schedaBotanica = new SchedaBotanicaEntity();
        r.schedaBotanica.localita = "Passo Rolle";
        r.schedaBotanica.esposizione = "NE";
        List<String> mancanti = validatore.campiMancanti(r, BOTANICA);
        assertTrue(mancanti.contains("Posizione"));
        assertTrue(mancanti.contains("Inclinazione"));
        assertTrue(mancanti.contains("Copertura totale"));
        assertTrue(mancanti.contains("Specie"));
        assertFalse(mancanti.contains("Località"));
        assertFalse(mancanti.contains("Note"));

        r.rilevazione.lat = 46.30;
        r.rilevazione.lon = 11.77;
        r.schedaBotanica.inclinazione_gradi = 25.0;
        r.schedaBotanica.copertura_totale = 85;
        OsservazioneSpecieEntity o = new OsservazioneSpecieEntity();
        o.specie_id = 1;
        o.abbondanza = "3";
        r.specie.add(o);
        assertTrue(validatore.campiMancanti(r, BOTANICA).isEmpty());
    }

    @Test
    public void geologiaRichiedeAlmenoUnaGiacitura() {
        RilevazioneCompleta r = nuova();
        r.rilevazione.lat = 46.30;
        r.rilevazione.lon = 11.77;
        r.schedaGeologia = new SchedaGeologiaEntity();
        r.schedaGeologia.litologia = "Porfido";
        assertEquals(1, validatore.campiMancanti(r, GEOLOGIA).size());
        assertEquals("Giaciture", validatore.campiMancanti(r, GEOLOGIA).get(0));

        GiacituraEntity g = new GiacituraEntity();
        g.direzione = 120;
        g.inclinazione = 35;
        r.giaciture.add(g);
        assertTrue(validatore.campiMancanti(r, GEOLOGIA).isEmpty());
    }

    @Test
    public void configurazioneNonValidaDiventaVuota() {
        Configurazione c = Configurazione.da("{ non è json");
        assertTrue(c.campi.isEmpty());
        assertTrue(c.parametri.isEmpty());
        assertTrue(validatore.campiMancanti(nuova(), c).isEmpty());
    }

    // ---------------------------------------------------------------- utilità

    private static RilevazioneCompleta nuova() {
        RilevazioneCompleta r = new RilevazioneCompleta();
        r.rilevazione = new RilevazioneEntity();
        r.rilevazione.id = "11111111-0000-4000-8000-000000000099";
        r.rilevazione.stato = RilevazioneEntity.BOZZA;
        return r;
    }

    private static MisuraChimicaEntity misura(String parametro, double valore) {
        MisuraChimicaEntity m = new MisuraChimicaEntity();
        m.parametro = parametro;
        m.valore = valore;
        return m;
    }
}
