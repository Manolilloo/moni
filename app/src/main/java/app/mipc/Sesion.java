package app.mipc;

/** Estado que sobrevive entre una sesión de vídeo y la pantalla de inicio. */
public final class Sesion {
    public enum Fin {
        /** Primera apertura o vuelta desde otra app: conectar sin preguntar. */
        NINGUNO,
        /** El usuario ha pulsado Salir o Atrás. */
        USUARIO,
        /** El PC ha cerrado la sesión. */
        PC,
        /** Se ha caído la red o no se pudo arrancar el vídeo: reintentar. */
        CORTE,
        /** Reinicio pedido por la app para cambiar la calidad. */
        RECONECTAR
    }

    public static volatile Fin fin = Fin.NINGUNO;
    public static volatile String detalle;
    /** Texto a medio escribir cuando se cortó la conexión. */
    public static volatile String borrador = "";
    /** Pantalla del PC que se está viendo (1 o 2). */
    public static volatile int pantalla = 1;
    /** Escalones que se ha bajado la calidad automática por mala red. */
    public static volatile int bajadas = 0;
    /** Reintentos seguidos sin haber llegado a conectar. */
    public static volatile int reintentos = 0;

    private Sesion() {}
}
