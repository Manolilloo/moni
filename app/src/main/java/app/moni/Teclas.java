package app.moni;

import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.KeyboardPacket;

import java.util.ArrayList;
import java.util.List;

/** Traduce botones y texto a pulsaciones en el PC. */
public final class Teclas {
    public static final int CTRL = 0xA2, ALT = 0xA4, MAYUS = 0xA0, WIN = 0x5B;
    public static final int RETROCESO = 0x08, TAB = 0x09, INTRO = 0x0D, ESC = 0x1B, SUPR = 0x2E;
    public static final int IZQUIERDA = 0x25, ARRIBA = 0x26, DERECHA = 0x27, ABAJO = 0x28;
    public static final int F1 = 0x70;

    /** Tamaño máximo de cada envío de texto que admite el protocolo. */
    static final int BYTES_TEXTO = 32;

    private final NvConnection conn;

    public Teclas(NvConnection conn) {
        this.conn = conn;
    }

    /** Pulsa las teclas en orden y las suelta al revés, como con los dedos. */
    public void combo(int... teclas) {
        byte mod = 0;
        for (int t : teclas) {
            mod |= modificador(t);
            enviar(t, KeyboardPacket.KEY_DOWN, mod);
        }
        for (int i = teclas.length - 1; i >= 0; i--) {
            mod &= (byte) ~modificador(teclas[i]);
            enviar(teclas[i], KeyboardPacket.KEY_UP, mod);
        }
    }

    /** Sunshine cambia de pantalla con Ctrl+Alt+Mayús+F1, F2... sin cortar la sesión. */
    public void pantalla(int n) {
        combo(CTRL, ALT, MAYUS, F1 + n - 1);
    }

    /** Los saltos de línea se mandan como Intro. */
    public void texto(String s) {
        String[] lineas = s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (int i = 0; i < lineas.length; i++) {
            if (i > 0) {
                combo(INTRO);
            }
            for (String trozo : trocear(lineas[i])) {
                conn.sendUtf8Text(trozo);
            }
        }
    }

    /** Parte el texto sin romper tildes ni emojis por la mitad. */
    static List<String> trocear(String s) {
        List<String> r = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < s.length(); ) {
            int c = s.codePointAt(i);
            int n = c < 0x80 ? 1 : c < 0x800 ? 2 : c < 0x10000 ? 3 : 4;
            if (bytes + n > BYTES_TEXTO) {
                r.add(b.toString());
                b.setLength(0);
                bytes = 0;
            }
            b.appendCodePoint(c);
            bytes += n;
            i += Character.charCount(c);
        }
        if (bytes > 0) {
            r.add(b.toString());
        }
        return r;
    }

    private static byte modificador(int t) {
        switch (t) {
            case CTRL: return KeyboardPacket.MODIFIER_CTRL;
            case ALT: return KeyboardPacket.MODIFIER_ALT;
            case MAYUS: return KeyboardPacket.MODIFIER_SHIFT;
            case WIN: return KeyboardPacket.MODIFIER_META;
            default: return 0;
        }
    }

    private void enviar(int t, byte sentido, byte mod) {
        conn.sendKeyboardInput((short) (0x8000 | t), sentido, mod, (byte) 0);
    }
}
