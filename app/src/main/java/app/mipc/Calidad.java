package app.mipc;

import com.limelight.preferences.PreferenceConfiguration;

/** Perfiles de imagen y elección automática según la red. */
public enum Calidad {
    MINIMA("Mínima", 1280, 720, 30, 2000),
    AHORRO("Ahorro", 1280, 720, 30, 4000),
    MEDIA("Media", 1280, 720, 60, 8000),
    ALTA("Alta", 1920, 1080, 60, 20000);

    public static final String EXTRA = "mipc.calidad";

    /** Por debajo de este retraso el móvil está, casi seguro, en la misma red que el PC. */
    private static final int MS_RED_LOCAL = 20;
    private static final int MS_RED_LENTA = 120;

    public final String nombre;
    public final int ancho, alto, fps, kbps;

    Calidad(String nombre, int ancho, int alto, int fps, int kbps) {
        this.nombre = nombre;
        this.ancho = ancho;
        this.alto = alto;
        this.fps = fps;
        this.kbps = kbps;
    }

    /** @param ms retraso medido hasta el PC, o negativo si no se pudo medir */
    public static Calidad automatica(boolean datosMoviles, int ms, int bajadas) {
        Calidad base;
        if (ms < 0 || ms > MS_RED_LENTA || datosMoviles) {
            base = AHORRO;
        } else if (ms <= MS_RED_LOCAL) {
            base = ALTA;
        } else {
            base = MEDIA;
        }
        return values()[Math.max(0, base.ordinal() - Math.max(0, bajadas))];
    }

    public static Calidad porNombre(String nombre, Calidad defecto) {
        for (Calidad c : values()) {
            if (c.name().equals(nombre)) {
                return c;
            }
        }
        return defecto;
    }

    public void aplicar(PreferenceConfiguration p, boolean raton) {
        p.width = ancho;
        p.height = alto;
        p.fps = fps;
        p.bitrate = kbps;
        // Reparte los fotogramas: algo menos de tirones a cambio de un retraso mínimo
        p.framePacing = PreferenceConfiguration.FRAME_PACING_BALANCED;
        p.touchscreenTrackpad = raton;
        // No cambia la resolución de los monitores del PC
        p.enableSops = false;
        p.usbDriver = false;
        p.disableWarnings = true;
    }
}
