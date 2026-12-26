package app.moni;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class LogicaTest {
    @Test
    public void elTextoSeTroceaSinRomperCaracteres() {
        String s = "¿Qué tal, señor? 😀😀😀😀😀 áéíóú ñ € " + "x".repeat(70);
        StringBuilder junto = new StringBuilder();
        for (String t : Teclas.trocear(s)) {
            int n = t.getBytes(StandardCharsets.UTF_8).length;
            assertTrue("trozo de " + n, n > 0 && n <= Teclas.BYTES_TEXTO);
            junto.append(t);
        }
        assertEquals(s, junto.toString());
        assertTrue(Teclas.trocear("").isEmpty());
        assertEquals(1, Teclas.trocear("x".repeat(32)).size());
        assertEquals(2, Teclas.trocear("x".repeat(33)).size());
    }

    @Test
    public void laCalidadSigueALaRed() {
        assertEquals(Calidad.ALTA, Calidad.automatica(false, 3, 0));
        assertEquals(Calidad.MEDIA, Calidad.automatica(false, 60, 0));
        assertEquals(Calidad.AHORRO, Calidad.automatica(false, 300, 0));
        assertEquals(Calidad.AHORRO, Calidad.automatica(true, 10, 0));
        assertEquals(Calidad.AHORRO, Calidad.automatica(false, -1, 0));
        assertEquals(Calidad.MINIMA, Calidad.automatica(true, 80, 1));
        assertEquals(Calidad.MINIMA, Calidad.automatica(true, 80, 9));
        assertEquals(Calidad.MEDIA, Calidad.automatica(false, 3, 1));
    }

    @Test
    public void soloSeActualizaHaciaDelante() {
        assertTrue(Actualizar.masNueva("1.2", "1.1.1"));
        assertTrue(Actualizar.masNueva("1.10", "1.9"));
        assertTrue(Actualizar.masNueva("1.2.1", "1.2"));
        assertFalse(Actualizar.masNueva("1.2", "1.2"));
        assertFalse(Actualizar.masNueva("1.2.0", "1.2"));
        assertFalse(Actualizar.masNueva("1.1.1", "1.2"));
        assertFalse(Actualizar.masNueva("12.2-beta", "1.2"));
        assertFalse(Actualizar.masNueva("../otra", "1.2"));
    }

    @Test
    public void direcciones() {
        assertEquals(47989, Ajustes.leer(" 100.64.0.1 ").port);
        assertEquals("100.64.0.1", Ajustes.leer("100.64.0.1").address);
        assertEquals(48989, Ajustes.leer("moni:48989").port);
        assertNull(Ajustes.leer(""));
        assertNull(Ajustes.leer(null));
        assertNull(Ajustes.leer("http://x"));
        assertNull(Ajustes.leer("a b"));
        assertNull(Ajustes.leer("x:abc"));
        assertNull(Ajustes.leer("x:70000"));
        assertNull(Ajustes.leer(":47989"));
    }
}
