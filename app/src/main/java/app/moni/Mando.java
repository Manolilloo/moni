package app.moni;

import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limelight.Game;
import com.limelight.R;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.jni.MoonBridge;

import java.util.List;

import static app.moni.Estilo.*;

/** Los botones de las franjas de los lados y todo lo que hacen. */
public final class Mando {
    /** Tiempo seguido con mala red antes de bajar la calidad automática. */
    private static final long MS_MALA_RED = 6000;
    /** La red va atascada si la respuesta tarda más de esto en varias medidas seguidas (una cada 2 s). */
    private static final int MS_ATASCO = 150, MEDIDAS_ATASCO = 4;
    /** Lo que tarda el PC en empezar a mandar la otra pantalla, con margen. */
    private static final long MS_CAMBIO = 900;
    private static final int FRANJA_MINIMA = 76, ALTO_BARRA = 54;

    private final Game juego;
    private final Teclas teclas;
    private final Zoom zoom;
    private final Ajustes ajustes;
    private final Calidad calidad;
    private final SurfaceView imagen;
    private final Handler h = new Handler(Looper.getMainLooper());

    private final FrameLayout todo;
    private final LinearLayout franjaPantallas, franjaBotones;
    private final TextView m1, m2, ms;
    private final View punto;
    private final Boton bEscribir, bTeclas, bTactil, bCalidad, bEntero;
    /** Tapa la imagen mientras se conecta o se cambia de pantalla. */
    private final FrameLayout tapa;
    private final ImageView sale, entra;
    private final TextView numero, aviso;
    private final Trazo.Vista trazo;
    private final LinearLayout barra;
    private final CampoTexto campo;

    private View panel;
    private Boton duenoPanel;
    private int franja, colorMs = VERDE, atascos;
    private boolean botonesALaDerecha = true;
    private boolean conectado, cambiando, escribiendo, tecladoVisto, terminado;
    private float ultimoX = .5f, ultimoY = .5f;

    private final Runnable bajarCalidad = new Runnable() {
        @Override
        public void run() {
            if (escribiendo || panel != null || cambiando) {
                // Reconectar ahora cortaría lo que se está haciendo
                h.postDelayed(this, 2000);
                return;
            }
            Sesion.bajadas++;
            terminar(Sesion.Fin.RECONECTAR, null);
        }
    };
    private final Runnable medirRed = new Runnable() {
        @Override
        public void run() {
            pintarRed();
            h.postDelayed(this, 2000);
        }
    };
    private final Runnable foto = new Runnable() {
        @Override
        public void run() {
            if (!cambiando) {
                Fotos.hacer(imagen, Sesion.pantalla, b -> {});
            }
            h.postDelayed(this, 20000);
        }
    };

    /** Alias corto: el botón de icono y nombre del diseño. */
    private static final class Boton {
        final Estilo.Boton v;

        Boton(Context c, int icono, String s, int reposo, Runnable r) {
            v = new Estilo.Boton(c, icono, s, reposo, r);
        }
    }

    public Mando(Game juego, NvConnection conn, SurfaceView imagen, Calidad calidad) {
        this.juego = juego;
        this.calidad = calidad;
        this.imagen = imagen;
        teclas = new Teclas(conn);
        ajustes = new Ajustes(juego);

        todo = new FrameLayout(juego);
        todo.setClipChildren(false);

        // --- Tapa ---
        tapa = new FrameLayout(juego);
        tapa.setBackgroundColor(0xFF000000);
        entra = new ImageView(juego);
        sale = new ImageView(juego);
        numero = texto(juego, "", 96, 700, LINEA);
        aviso = texto(juego, "Conectando", 18, 600, HUESO);
        trazo = new Trazo.Vista(juego);
        for (ImageView v : new ImageView[]{entra, sale}) {
            v.setScaleType(ImageView.ScaleType.FIT_XY);
        }
        tapa.addView(numero, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        tapa.addView(entra, new FrameLayout.LayoutParams(-1, -1));
        tapa.addView(sale, new FrameLayout.LayoutParams(-1, -1));
        tapa.addView(trazo, new FrameLayout.LayoutParams(-1, -1));
        aviso.setBackground(caja(juego, 0xE6000000, 14));
        aviso.setPadding(dp(18), dp(12), dp(18), dp(12));
        tapa.addView(aviso, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        todo.addView(tapa);

        // --- Franja de las pantallas ---
        franjaPantallas = franja();
        franjaPantallas.setPadding(0, dp(2), 0, dp(14));
        m2 = monitor("2", 46, 30, () -> pantalla(2));
        m1 = monitor("1", 66, 41, () -> pantalla(1));
        franjaPantallas.addView(zona(m2, 46, 30, Gravity.BOTTOM), new LinearLayout.LayoutParams(-1, dp(48)));
        franjaPantallas.addView(zona(m1, 66, 41, Gravity.TOP), new LinearLayout.LayoutParams(-1, dp(56)));
        franjaPantallas.addView(new View(juego), new LinearLayout.LayoutParams(1, dp(8)));
        boton(franjaPantallas, R.drawable.moni_tele, "Tele", 0, this::tele).v.setContentDescription("Ver en la tele");
        franjaPantallas.addView(new View(juego), new LinearLayout.LayoutParams(1, 0, 1));
        bEntero = boton(franjaPantallas, R.drawable.moni_zoom_out_map, "Entero", 0, () -> quitarZoom(true));
        boton(franjaPantallas, R.drawable.moni_close, "Salir", 0, () -> terminar(Sesion.Fin.USUARIO, null));
        bEntero.v.setAlpha(0);
        bEntero.v.setVisibility(View.INVISIBLE);

        // --- Franja de los botones ---
        franjaBotones = franja();
        bEscribir = boton(franjaBotones, R.drawable.moni_edit, "Escribir", GRIS, this::escribir);
        bTeclas = boton(franjaBotones, R.drawable.moni_keyboard, "Teclas", 0, this::teclas);
        boolean raton = ajustes.raton();
        bTactil = boton(franjaBotones, raton ? R.drawable.moni_mouse : R.drawable.moni_touch_app,
                raton ? "Ratón" : "Tocar", 0, this::tactil);
        bCalidad = boton(franjaBotones, R.drawable.moni_high_quality, "Calidad", 0, this::calidad);
        franjaBotones.addView(new View(juego), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout red = new LinearLayout(juego);
        red.setGravity(Gravity.CENTER);
        punto = new View(juego);
        punto.setBackground(caja(juego, VERDE, 4));
        red.addView(punto, dp(8), dp(8));
        ms = texto(juego, "", 13, 600, SUAVE);
        fijo(ms, 13);
        ms.setPadding(dp(6), 0, 0, 0);
        red.addView(ms);
        red.setAlpha(0);
        franjaBotones.addView(red, new LinearLayout.LayoutParams(-1, dp(24)));

        // --- Barra de escribir ---
        barra = new LinearLayout(juego);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        barra.setBackgroundColor(0xFF000000);
        barra.setClickable(true);
        campo = new CampoTexto(juego, () -> teclas.combo(Teclas.RETROCESO));
        campo.setHint("Escribe y aparecerá en tu PC");
        campo.setHintTextColor(0xFFA8A296);
        campo.setTextColor(HUESO);
        campo.setTextSize(17);
        campo.setTypeface(letra(juego, 500));
        campo.setBackground(caja(juego, GRIS, 13));
        campo.setPadding(dp(16), 0, dp(16), 0);
        campo.setSingleLine();
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        campo.setTextCursorDrawable(cursor());
        campo.setHighlightColor(0x66FF5A36);
        campo.setText(Sesion.borrador);
        campo.setSelection(campo.length());
        campo.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_SEND) {
                mandar(true);
                return true;
            }
            return false;
        });
        barra.addView(campo, new LinearLayout.LayoutParams(0, dp(48), 1));
        accion(R.drawable.moni_backspace, "Borrar en el PC", null, false, () -> teclas.combo(Teclas.RETROCESO));
        accion(0, "Poner", "Poner", false, () -> mandar(false));
        accion(R.drawable.moni_keyboard_return, "Poner e Intro", "Intro", true, () -> mandar(true));
        accion(R.drawable.moni_keyboard_hide, "Dejar de escribir", null, false, this::dejarDeEscribir);
        barra.setVisibility(View.GONE);

        todo.addView(franjaPantallas);
        todo.addView(franjaBotones);
        todo.addView(barra, new FrameLayout.LayoutParams(-1, dp(ALTO_BARRA), Gravity.BOTTOM));
        ((ViewGroup) juego.findViewById(android.R.id.content)).addView(todo, new FrameLayout.LayoutParams(-1, -1));

        zoom = new Zoom(imagen, this::alCambiarZoom);
        juego.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        escucharTeclado();
        todo.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) {
                v.post(this::colocar);
            }
        });
        marcar(false);
        tapar();
    }

    private int dp(float v) {
        return Estilo.dp(juego, v);
    }

    // --- Colocación ---

    /** Reparte la pantalla: la imagen en medio y una franja a cada lado. */
    private void colocar() {
        int w = todo.getWidth(), a = todo.getHeight();
        if (w == 0 || a == 0) {
            return;
        }
        franja = Math.max(dp(FRANJA_MINIMA), (w - a * 16 / 9) / 2);
        int iw = w - 2 * franja, ih = Math.min(a, iw * 9 / 16);

        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) imagen.getLayoutParams();
        p.leftMargin = p.rightMargin = franja;
        p.gravity = Gravity.CENTER;
        imagen.setLayoutParams(p);
        tapa.setLayoutParams(new FrameLayout.LayoutParams(iw, ih, Gravity.CENTER));
        franjaPantallas.setLayoutParams(new FrameLayout.LayoutParams(franja, -1,
                botonesALaDerecha ? Gravity.LEFT : Gravity.RIGHT));
        franjaBotones.setLayoutParams(new FrameLayout.LayoutParams(franja, -1,
                botonesALaDerecha ? Gravity.RIGHT : Gravity.LEFT));
        int m = dp(20);
        barra.setPadding(Math.max(m, franja / 2), dp(3), Math.max(m, franja / 2), dp(3));
        cerrarPanel();
        zoom.quitar(false);
    }

    /** Los botones van siempre en el lado sin cámara, para que no los tape. */
    private void mirarCamara(WindowInsets i) {
        DisplayCutout c = i.getDisplayCutout();
        boolean derecha = c == null || c.getSafeInsetRight() == 0 || c.getSafeInsetLeft() > 0;
        if (derecha != botonesALaDerecha) {
            botonesALaDerecha = derecha;
            todo.post(this::colocar);
        }
    }

    private void escucharTeclado() {
        todo.setOnApplyWindowInsetsListener((v, i) -> {
            mirarCamara(i);
            boolean abierto = i.isVisible(WindowInsets.Type.ime());
            if (escribiendo) {
                int alto = i.getInsets(WindowInsets.Type.ime()).bottom;
                if (abierto) {
                    tecladoVisto = true;
                    acercar(alto);
                } else if (tecladoVisto) {
                    dejarDeEscribir();
                }
            }
            return i;
        });
        todo.setWindowInsetsAnimationCallback(
                new WindowInsetsAnimation.Callback(WindowInsetsAnimation.Callback.DISPATCH_MODE_STOP) {
                    @Override
                    public WindowInsets onProgress(WindowInsets i, List<WindowInsetsAnimation> l) {
                        if (barra.getVisibility() == View.VISIBLE) {
                            subirBarra(i.getInsets(WindowInsets.Type.ime()).bottom);
                        }
                        return i;
                    }

                    @Override
                    public void onEnd(WindowInsetsAnimation a) {
                        WindowInsets i = todo.getRootWindowInsets();
                        if (i != null && barra.getVisibility() == View.VISIBLE) {
                            subirBarra(i.getInsets(WindowInsets.Type.ime()).bottom);
                        }
                    }
                });
    }

    /** La barra va pegada al teclado del móvil, también mientras se mueve. */
    private void subirBarra(int teclado) {
        barra.setTranslationY(escribiendo || teclado > 0 ? -teclado : barra.getHeight());
        if (!escribiendo && teclado == 0) {
            barra.setVisibility(View.GONE);
        }
    }

    // --- Avisos del motor (hilo principal) ---

    public void conectado() {
        conectado = true;
        Sesion.reintentos = 0;
        long espera = 450;
        if (Sesion.pantalla != 1) {
            // Sunshine siempre empieza por la principal: volver a la que se estaba viendo
            h.postDelayed(() -> teclas.pantalla(Sesion.pantalla), 700);
            espera = 700 + MS_CAMBIO;
        }
        h.postDelayed(this::destapar, espera);
        h.postDelayed(medirRed, 1000);
        h.postDelayed(foto, espera + 1500);
    }

    public void red(boolean mala) {
        h.removeCallbacks(bajarCalidad);
        if (mala && conectado && ajustes.calidad() == null && calidad != Calidad.MINIMA) {
            h.postDelayed(bajarCalidad, MS_MALA_RED);
        }
    }

    public void cortado(boolean loCerroElPc) {
        if (loCerroElPc) {
            terminar(Sesion.Fin.PC, null);
        } else {
            terminar(Sesion.Fin.CORTE, conectado
                    ? "Se ha cortado la conexión."
                    : "No ha llegado la imagen de tu PC.");
        }
    }

    public boolean tocar(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            ultimoX = fraccion(e.getRawX() - imagen.getX(), imagen.getWidth() * imagen.getScaleX());
            ultimoY = fraccion(e.getRawY() - imagen.getY(), imagen.getHeight() * imagen.getScaleY());
        }
        return zoom.tocar(e);
    }

    private static float fraccion(float a, float b) {
        return b <= 0 ? .5f : Math.max(0, Math.min(1, a / b));
    }

    public boolean ampliando() {
        return zoom.activo();
    }

    /** Atrás cierra primero lo que haya abierto y después sale. */
    public void atras() {
        if (escribiendo) {
            dejarDeEscribir();
        } else if (panel != null) {
            cerrarPanel();
        } else {
            terminar(Sesion.Fin.USUARIO, null);
        }
    }

    public void cerrar() {
        h.removeCallbacksAndMessages(null);
        trazo.andar(false);
    }

    private void terminar(Sesion.Fin fin, String detalle) {
        if (terminado) {
            return;
        }
        terminado = true;
        Sesion.fin = fin;
        Sesion.detalle = detalle;
        Sesion.borrador = fin == Sesion.Fin.USUARIO ? "" : campo.getText().toString();
        cerrar();
        Runnable adios = () -> {
            if (!juego.isFinishing()) {
                juego.finish();
                juego.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        };
        if (conectado && !cambiando) {
            Fotos.hacer(imagen, Sesion.pantalla, b -> adios.run());
            h.postDelayed(adios, 250);
        } else {
            adios.run();
        }
    }

    // --- Tapa: conectar y cambiar de pantalla ---

    private void tapar() {
        Bitmap b = Fotos.ver(juego, Sesion.pantalla);
        entra.setImageBitmap(b);
        entra.setAlpha(.45f);
        numero.setText("");
        sale.setVisibility(View.GONE);
        tapa.setAlpha(1);
        tapa.setVisibility(View.VISIBLE);
        aviso.setVisibility(View.VISIBLE);
        trazo.setVisibility(View.VISIBLE);
        trazo.andar(true);
    }

    private void destapar() {
        trazo.andar(false);
        tapa.animate().alpha(0).setDuration(MEDIA).withEndAction(() -> {
            tapa.setVisibility(View.GONE);
            aviso.setVisibility(View.GONE);
            trazo.setVisibility(View.GONE);
            entra.setImageBitmap(null);
            sale.setImageBitmap(null);
            cambiando = false;
        }).start();
        View red = (View) ms.getParent();
        red.animate().alpha(1).setDuration(MEDIA).start();
    }

    /** La imagen se desliza hacia donde está la otra pantalla en la mesa: la 2 está encima de la 1. */
    private void pantalla(int n) {
        if (!conectado || cambiando || n == Sesion.pantalla || tapa.getVisibility() == View.VISIBLE) {
            return;
        }
        cambiando = true;
        int antes = Sesion.pantalla;
        Sesion.pantalla = n;
        marcar(true);
        Fotos.hacer(imagen, antes, actual -> {
            if (terminado) {
                return;
            }
            teclas.pantalla(n);
            float alto = tapa.getHeight(), signo = n == 2 ? 1 : -1;
            Bitmap otra = Fotos.ver(juego, n);
            numero.setText(otra == null ? String.valueOf(n) : "");
            entra.setImageBitmap(otra);
            entra.setAlpha(1f);
            sale.setImageBitmap(actual);
            sale.setVisibility(View.VISIBLE);
            tapa.setAlpha(1);
            tapa.setVisibility(View.VISIBLE);
            zoom.quitar(false);
            for (View v : new View[]{entra, numero}) {
                v.setTranslationY(-signo * alto);
                v.animate().translationY(0).setDuration(LARGA).setInterpolator(SALE).start();
            }
            sale.setTranslationY(0);
            sale.animate().translationY(signo * alto).setDuration(LARGA).setInterpolator(SALE)
                    .withEndAction(() -> {
                        sale.setVisibility(View.GONE);
                        sale.setTranslationY(0);
                    }).start();
            h.postDelayed(this::destapar, MS_CAMBIO);
        });
    }

    private void marcar(boolean suave) {
        pintarMonitor(m1, Sesion.pantalla == 1, suave);
        pintarMonitor(m2, Sesion.pantalla == 2, suave);
    }

    private void pintarMonitor(TextView t, boolean si, boolean suave) {
        GradientDrawable g = (GradientDrawable) t.getBackground();
        g.setStroke(dp(2), si ? HUESO : LINEA);
        t.setSelected(si);
        int fondo = si ? HUESO : 0xFF000000, tinta = si ? TINTA : HUESO;
        if (!suave) {
            g.setColor(fondo);
            t.setTextColor(tinta);
            return;
        }
        ObjectAnimator a = ObjectAnimator.ofObject(g, "color", new ArgbEvaluator(), si ? 0xFF000000 : HUESO, fondo);
        ObjectAnimator b = ObjectAnimator.ofObject(t, "textColor", new ArgbEvaluator(), si ? HUESO : TINTA, tinta);
        a.setDuration(MEDIA).start();
        b.setDuration(MEDIA).start();
    }

    // --- Escribir ---

    public void escribir() {
        if (escribiendo || !conectado) {
            return;
        }
        cerrarPanel();
        escribiendo = true;
        tecladoVisto = false;
        barra.setVisibility(View.VISIBLE);
        barra.setTranslationY(dp(ALTO_BARRA));
        apartarFranjas(true);
        campo.requestFocus();
        InputMethodManager imm = juego.getSystemService(InputMethodManager.class);
        campo.post(() -> imm.showSoftInput(campo, 0));
        // Con un teclado físico no sale el del móvil: la barra se queda abajo
        h.postDelayed(() -> {
            if (escribiendo && !tecladoVisto) {
                barra.animate().translationY(0).setDuration(MEDIA).setInterpolator(SALE).start();
                acercar(0);
            }
        }, 700);
    }

    public boolean escribiendo() {
        return escribiendo;
    }

    private void acercar(int teclado) {
        RectF hueco = new RectF(0, 0, todo.getWidth(), todo.getHeight() - teclado - dp(ALTO_BARRA));
        if (hueco.height() > dp(60)) {
            zoom.llenar(hueco, ultimoX, ultimoY);
        }
    }

    private void dejarDeEscribir() {
        if (!escribiendo) {
            return;
        }
        escribiendo = false;
        juego.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(campo.getWindowToken(), 0);
        imagen.requestFocus();
        zoom.quitar(true);
        apartarFranjas(false);
        WindowInsets i = todo.getRootWindowInsets();
        if (i == null || !i.isVisible(WindowInsets.Type.ime())) {
            barra.animate().translationY(dp(ALTO_BARRA)).setDuration(CORTA)
                    .withEndAction(() -> barra.setVisibility(escribiendo ? View.VISIBLE : View.GONE)).start();
        }
    }

    private void apartarFranjas(boolean fuera) {
        int lado = botonesALaDerecha ? 1 : -1;
        mover(franjaPantallas, fuera ? -lado * franja : 0);
        mover(franjaBotones, fuera ? lado * franja : 0);
    }

    private static void mover(View v, float x) {
        v.animate().translationX(x).setDuration(MEDIA).setInterpolator(SALE).start();
    }

    private void mandar(boolean intro) {
        String s = campo.getText().toString();
        if (!s.isEmpty()) {
            teclas.texto(s);
            campo.setText("");
        }
        if (intro) {
            teclas.combo(Teclas.INTRO);
        }
    }

    // --- Paneles ---

    private void teclas() {
        if (alternar(bTeclas)) {
            return;
        }
        Object[][] t = {
                {R.drawable.moni_content_copy, "Copiar", new int[]{Teclas.CTRL, 'C'}},
                {R.drawable.moni_content_paste, "Pegar", new int[]{Teclas.CTRL, 'V'}},
                {R.drawable.moni_undo, "Deshacer", new int[]{Teclas.CTRL, 'Z'}},
                {R.drawable.moni_select_all, "Todo", new int[]{Teclas.CTRL, 'A'}},
                {R.drawable.moni_backspace, "Borrar", new int[]{Teclas.RETROCESO}},
                {R.drawable.moni_keyboard_return, "Intro", new int[]{Teclas.INTRO}},
                {R.drawable.moni_arrow_back, "Escape", new int[]{Teclas.ESC}},
                {R.drawable.moni_grid_view, "Inicio", new int[]{Teclas.WIN}},
                {R.drawable.moni_select_window, "Ventana", new int[]{Teclas.ALT, Teclas.TAB}},
                {R.drawable.moni_desktop_windows, "Escritorio", new int[]{Teclas.WIN, 'D'}},
                {R.drawable.moni_browse_activity, "Tareas", new int[]{Teclas.CTRL, Teclas.MAYUS, Teclas.ESC}},
                {R.drawable.moni_tab_close, "Cerrar", new int[]{Teclas.ALT, Teclas.F1 + 3}},
        };
        LinearLayout col = new LinearLayout(juego);
        col.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < 4; i++) {
            LinearLayout fila = new LinearLayout(juego);
            for (int j = 0; j < 3; j++) {
                Object[] o = t[i * 3 + j];
                Boton b = new Boton(juego, (int) o[0], (String) o[1], GRIS, () -> teclas.combo((int[]) o[2]));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
                p.setMargins(dp(4), dp(4), dp(4), dp(4));
                fila.addView(b.v, p);
            }
            col.addView(fila, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        abrirPanel(col, bTeclas, -1);
    }

    /** Si el panel tapa la imagen, la sesión se cierra y al volver se conecta sola. */
    private void tele() {
        Sesion.borrador = campo.getText().toString();
        Tele.elegir(juego);
    }

    private void calidad() {
        if (alternar(bCalidad)) {
            return;
        }
        ScrollView s = new ScrollView(juego);
        s.setVerticalScrollBarEnabled(false);
        s.addView(calidades(juego, ajustes.calidad(), calidad, c -> {
            ajustes.calidad(c);
            Sesion.bajadas = 0;
            terminar(Sesion.Fin.RECONECTAR, null);
        }));
        abrirPanel(s, bCalidad, -2);
    }

    private boolean alternar(Boton b) {
        boolean mismo = duenoPanel == b;
        cerrarPanel();
        return mismo;
    }

    /** Sale de la franja de los botones y se queda abierto hasta que se vuelve a pulsar su botón. */
    private void abrirPanel(View dentro, Boton dueno, int alto) {
        FrameLayout p = new FrameLayout(juego);
        p.setBackground(caja(juego, PANEL, 22));
        p.setPadding(dp(8), dp(8), dp(8), dp(8));
        p.setClickable(true);
        p.addView(dentro, new FrameLayout.LayoutParams(-1, alto));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(dp(276), alto,
                botonesALaDerecha ? Gravity.RIGHT : Gravity.LEFT);
        l.topMargin = l.bottomMargin = dp(12);
        l.leftMargin = l.rightMargin = franja + dp(8);
        todo.addView(p, todo.indexOfChild(franjaPantallas), l);
        panel = p;
        duenoPanel = dueno;
        dueno.v.activo(true);
        p.setTranslationX((botonesALaDerecha ? 1 : -1) * dp(48));
        p.setAlpha(0);
        p.animate().translationX(0).alpha(1).setDuration(MEDIA).setInterpolator(SALE).start();
    }

    private void cerrarPanel() {
        if (panel == null) {
            return;
        }
        View p = panel;
        duenoPanel.v.activo(false);
        panel = null;
        duenoPanel = null;
        p.animate().translationX((botonesALaDerecha ? 1 : -1) * dp(32)).alpha(0).setDuration(CORTA)
                .withEndAction(() -> todo.removeView(p)).start();
    }

    // --- Lo demás ---

    private void tactil() {
        boolean raton = !ajustes.raton();
        ajustes.raton(raton);
        juego.modoTactil(raton);
        bTactil.v.cambiar(raton ? R.drawable.moni_mouse : R.drawable.moni_touch_app, raton ? "Ratón" : "Tocar");
    }

    private void quitarZoom(boolean suave) {
        zoom.quitar(suave);
    }

    private void alCambiarZoom() {
        boolean ver = zoom != null && zoom.ampliado();
        if (ver == (bEntero.v.getTag() != null)) {
            return;
        }
        bEntero.v.setTag(ver ? "si" : null);
        bEntero.v.setVisibility(View.VISIBLE);
        bEntero.v.animate().alpha(ver ? 1 : 0).setDuration(CORTA)
                .withEndAction(() -> bEntero.v.setVisibility(ver ? View.VISIBLE : View.INVISIBLE)).start();
    }

    private void pintarRed() {
        long info = MoonBridge.getEstimatedRttInfo();
        if (info == -1) {
            return;
        }
        int v = (int) (info >> 32);
        ms.setText(v + " ms");
        atascos = v > MS_ATASCO ? atascos + 1 : 0;
        if (atascos >= MEDIDAS_ATASCO && ajustes.calidad() == null && calidad != Calidad.MINIMA) {
            h.removeCallbacks(bajarCalidad);
            h.post(bajarCalidad);
        }
        int c = v <= 60 ? VERDE : v <= 150 ? AMBAR : ROJO;
        if (c != colorMs) {
            colorMs = c;
            punto.setBackground(caja(juego, c, 4));
        }
    }

    // --- Piezas ---

    private LinearLayout franja() {
        LinearLayout l = new LinearLayout(juego);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setBackgroundColor(0xFF000000);
        l.setPadding(0, dp(14), 0, dp(14));
        l.setClickable(true);
        return l;
    }

    private Boton boton(LinearLayout l, int icono, String s, int reposo, Runnable r) {
        Boton b = new Boton(juego, icono, s, reposo, r);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(72), dp(60));
        p.bottomMargin = dp(4);
        l.addView(b.v, p);
        return b;
    }

    private TextView monitor(String s, int w, int a, Runnable r) {
        TextView t = texto(juego, s, 18, 700, HUESO);
        fijo(t, 18);
        t.setGravity(Gravity.CENTER);
        t.setBackground(caja(juego, 0xFF000000, 7));
        t.setContentDescription("Pantalla " + s);
        t.setTag(r);
        return t;
    }

    /** El dibujo es pequeño, pero se puede tocar en toda su zona. */
    private View zona(TextView t, int w, int a, int gravedad) {
        FrameLayout f = new FrameLayout(juego);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(w), dp(a), Gravity.CENTER_HORIZONTAL | gravedad);
        p.topMargin = gravedad == Gravity.TOP ? dp(5) : 0;
        f.addView(t, p);
        return pulsable(f, (Runnable) t.getTag());
    }

    private void accion(int icono, String descripcion, String s, boolean lleno, Runnable r) {
        LinearLayout b = new LinearLayout(juego);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = caja(juego, lleno ? HUESO : 0, 13);
        if (!lleno && s != null) {
            g.setStroke(dp(2), LINEA);
        }
        b.setBackground(g);
        b.setContentDescription(descripcion);
        int tinta = lleno ? TINTA : HUESO;
        if (s != null) {
            b.addView(texto(juego, s, 16, 700, tinta));
            b.setPadding(dp(16), 0, dp(16), 0);
        }
        if (icono != 0) {
            ImageView v = new ImageView(juego);
            v.setImageResource(icono);
            v.setImageTintList(ColorStateList.valueOf(tinta));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(24), dp(24));
            p.leftMargin = s != null ? dp(8) : 0;
            b.addView(v, p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s != null ? -2 : dp(48), dp(48));
        p.leftMargin = dp(8);
        barra.addView(pulsable(b, r), p);
    }

    private GradientDrawable cursor() {
        GradientDrawable g = caja(juego, ROJO, 1);
        g.setSize(dp(2), dp(22));
        return g;
    }
}
