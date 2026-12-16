package com.rnpz.fieldmate.ui;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;

import java.util.TimeZone;

/** La data dell'escursione è un giorno, senza ora: non deve spostarsi con il fuso orario del telefono. */
public class FormatoTest {

    private final TimeZone fusoDelComputer = TimeZone.getDefault();

    @After
    public void ripristinaFuso() {
        TimeZone.setDefault(fusoDelComputer);
    }

    @Test
    public void ilGiornoSceltoEQuelloMostrato() {
        for (String fuso : new String[]{"Europe/Rome", "America/Los_Angeles", "Pacific/Auckland"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(fuso));
            long giorno = Formato.giorno(2027, 5, 15); // i mesi partono da 0: 5 = giugno
            assertEquals(1813017600000L, giorno);      // 15/06/2027 a mezzanotte UTC
            assertEquals("15 giugno 2027", Formato.dataEscursione(giorno));
        }
    }

    @Test
    public void tipiDiEscursione() {
        assertEquals("Mezza giornata", Formato.tipoEscursione("mezza_giornata"));
        assertEquals("Giornata intera", Formato.tipoEscursione("giornata_intera"));
    }
}
