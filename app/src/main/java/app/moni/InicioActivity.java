package app.moni;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.limelight.nvstream.http.ComputerDetails;

import java.io.IOException;

import static app.moni.Estilo.*;

/** Se abre, conecta sola y solo enseña algo cuando hace falta el usuario. */
public class InicioActivity extends Activity implements Conector.Pin {
    private static final int REINTENTOS = 5;
    /** Sunshine da 5 minutos por PIN: media hora en total. */
    private static final int RENOVACIONES_PIN = 5;
    private static final String TAILSCALE = Guia.TAILSCALE;
    /** Orden pública de Tailscale para que otras apps lo enciendan sin abrir su ventana. */
    private static final String TAILSCALE_ENCENDER = "com.tailscale.ipn.CONNECT_VPN";
    private static final String ENCENDIENDO = "Encendiendo Tailscale";
    private static final long MS_ENCENDER = 12000, MS_ENTRE_PETICIONES = 30000;

    private final Handler h = new Handler(Looper.getMainLooper());
    private Ajustes ajustes;
    private FrameLayout todo;
    private LinearLayout columna, cabecera, centro, acciones, pie, formulario;
    private TextView nombre, estado, mensaje, pin, conectar, cancelar, tailscale, calidad, cambiar, actualizar;
    private View punto, velo, hoja;
    private PantallasView pantallas;
    private EditText direccion;
    private Guia guia;
    private Apoyo apoyo;
    /** Descarta las respuestas de intentos ya abandonados. */
    private int turno;
    private boolean visible;
    private boolean emparejando;
    private int renovaciones;
    /** Esperando a que Tailscale termine de encenderse. */
    private boolean encendiendo;
    private long encendidoPedido = -MS_ENTRE_PETICIONES;
    /** Falló por la red: en cuanto cambie, se prueba otra vez sin esperar. */
    private boolean esperandoRed;

    private final ConnectivityManager.NetworkCallback avisoRed = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(Network n) {
            h.post(() -> {
                if (esperandoRed && visible) {
                    conectar();
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ajustes = new Ajustes(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        cabecera = vertical();
        nombre = texto(this, "", 40, 700, HUESO);
        cabecera.addView(nombre);
        LinearLayout linea = new LinearLayout(this);
        linea.setGravity(Gravity.CENTER_VERTICAL);
        linea.setMinimumHeight(dp(48));
        punto = new View(this);
        linea.addView(punto, dp(9), dp(9));
        estado = texto(this, "", 16, 500, SUAVE);
        estado.setPadding(dp(9), 0, 0, 0);
        linea.addView(estado, new LinearLayout.LayoutParams(0, -2, 1));
        // Sitio para el estado más largo, para que el botón no cambie de forma con cada aviso
        apoyo = new Apoyo(this, dp(9 + 9 + 16) + (int) estado.getPaint().measureText(ENCENDIENDO));
        linea.addView(apoyo);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.topMargin = dp(-4);
        cabecera.addView(linea, pl);

        centro = vertical();
        centro.setGravity(Gravity.CENTER);
        pantallas = new PantallasView(this, n -> {
            Sesion.pantalla = n;
            pantallas.elegir(n);
            deCero();
        });
        centro.addView(pantallas, new LinearLayout.LayoutParams(-1, 0, 1));
        pin = texto(this, "", 76, 700, HUESO);
        pin.setGravity(Gravity.CENTER);
        pin.setLetterSpacing(.12f);
        pin.setPadding(0, 0, 0, dp(24));
        centro.addView(pin, new LinearLayout.LayoutParams(-1, -2));
        mensaje = texto(this, "", 16, 500, SUAVE);
        mensaje.setGravity(Gravity.CENTER);
        mensaje.setLineSpacing(0, 1.25f);
        mensaje.setPadding(0, dp(14), 0, dp(14));
        mensaje.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        centro.addView(mensaje, new LinearLayout.LayoutParams(-1, -2));

        acciones = vertical();
        formulario = vertical();
        TextView et = texto(this, "Dirección de tu PC en Tailscale", 15, 600, HUESO);
        formulario.addView(et);
        direccion = campo(this, "100.x.y.z");
        direccion.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        direccion.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        direccion.setText(ajustes.direccion());
        direccion.setOnEditorActionListener((v, id, e) -> {
            guardar();
            return true;
        });
        LinearLayout.LayoutParams pd = new LinearLayout.LayoutParams(-1, dp(54));
        pd.topMargin = pd.bottomMargin = dp(10);
        formulario.addView(direccion, pd);
        formulario.addView(ancho(this, "Guardar y conectar", true, this::guardar), new LinearLayout.LayoutParams(-1, dp(60)));
        formulario.addView(enlace("¿Dónde la encuentro?", Gravity.CENTER, () -> verGuia(2)), new LinearLayout.LayoutParams(-1, dp(48)));
        acciones.addView(formulario);

        actualizar = enlace("", Gravity.CENTER, this::pedirActualizar);
        acciones.addView(actualizar, new LinearLayout.LayoutParams(-1, dp(48)));
        conectar = grande("Conectar", true, this::deCero);
        tailscale = grande("Abrir Tailscale", false, () -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(TAILSCALE);
            if (i != null) {
                Sesion.fin = Sesion.Fin.NINGUNO;
                startActivity(i);
            }
        });
        cancelar = grande("Cancelar", false, () -> {
            turno++;
            emparejando = false;
            encendiendo = false;
            esperandoRed = false;
            h.removeCallbacksAndMessages(null);
            parado(null);
        });
        pie = new LinearLayout(this);
        calidad = enlace("", Gravity.START, this::abrirCalidad);
        cambiar = enlace("Cambiar de PC", Gravity.END, () -> verFormulario(true));
        pie.addView(calidad, new LinearLayout.LayoutParams(0, dp(48), 1));
        pie.addView(cambiar, new LinearLayout.LayoutParams(0, dp(48), 1));
        acciones.addView(pie);

        columna = new LinearLayout(this);
        todo = new FrameLayout(this);
        todo.addView(columna, new FrameLayout.LayoutParams(-1, -1));
        todo.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            columna.setPadding(dp(22) + s.left, dp(16) + s.top, dp(22) + s.right, dp(12) + s.bottom);
            if (guia != null) {
                guia.setPadding(columna.getPaddingLeft(), columna.getPaddingTop(), columna.getPaddingRight(), columna.getPaddingBottom());
            }
            return i;
        });
        setContentView(todo);
        colocar(getResources().getConfiguration());

        // Aparece de abajo arriba, una sola vez
        int n = 0;
        for (View v : new View[]{cabecera, centro, acciones}) {
            v.setAlpha(0);
            v.setTranslationY(dp(18));
            v.animate().alpha(1).translationY(0).setStartDelay(50L * n++).setDuration(LARGA).setInterpolator(SALE).start();
        }
    }

    /** De pie, todo en una columna; tumbado, las pantallas a un lado y lo demás al otro. */
    private void colocar(Configuration c) {
        for (View v : new View[]{cabecera, centro, acciones}) {
            if (v.getParent() != null) {
                ((ViewGroup) v.getParent()).removeView(v);
            }
        }
        columna.removeAllViews();
        if (c.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            columna.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout lado = vertical();
            lado.addView(cabecera);
            lado.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
            lado.addView(acciones);
            columna.addView(centro, new LinearLayout.LayoutParams(0, -1, 1.15f));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.leftMargin = dp(28);
            columna.addView(lado, p);
        } else {
            columna.setOrientation(LinearLayout.VERTICAL);
            columna.addView(cabecera, new LinearLayout.LayoutParams(-1, -2));
            columna.addView(centro, new LinearLayout.LayoutParams(-1, 0, 1));
            columna.addView(acciones, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        cerrarHoja();
        colocar(c);
    }

    private int dp(float v) {
        return Estilo.dp(this, v);
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView grande(String s, boolean lleno, Runnable r) {
        TextView t = ancho(this, s, lleno, r);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(62));
        p.topMargin = dp(10);
        acciones.addView(t, p);
        return t;
    }

    private TextView enlace(String s, int lado, Runnable r) {
        TextView t = texto(this, s, 15, 600, HUESO);
        t.setGravity(Gravity.CENTER_VERTICAL | lado);
        fijo(t, 15);
        return pulsable(t, r);
    }

    private void deCero() {
        Sesion.reintentos = 0;
        Sesion.bajadas = 0;
        renovaciones = 0;
        encendidoPedido = -MS_ENTRE_PETICIONES;
        conectar();
    }

    // --- Hoja de calidad ---

    private void abrirCalidad() {
        cerrarHoja();
        velo = new View(this);
        velo.setBackgroundColor(0xB3000000);
        velo.setOnClickListener(v -> cerrarHoja());
        velo.setAlpha(0);
        todo.addView(velo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout l = vertical();
        l.setBackground(caja(this, PANEL, 26));
        l.setClickable(true);
        l.setPadding(dp(10), dp(20), dp(10), dp(10));
        TextView t = texto(this, "Calidad", 22, 700, HUESO);
        t.setPadding(dp(16), 0, 0, dp(12));
        l.addView(t);
        ScrollView s = new ScrollView(this);
        s.addView(calidades(this, ajustes.calidad(), null, c -> {
            ajustes.calidad(c);
            pintarCalidad();
            cerrarHoja();
        }));
        l.addView(s);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                Math.min(todo.getWidth() - dp(24), dp(420)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = columna.getPaddingBottom();
        p.topMargin = dp(24);
        hoja = l;
        todo.addView(l, p);
        l.setTranslationY(dp(420));
        velo.animate().alpha(1).setDuration(MEDIA).start();
        l.animate().translationY(0).setDuration(LARGA).setInterpolator(SALE).start();
    }

    private void cerrarHoja() {
        if (hoja == null) {
            return;
        }
        View a = hoja, b = velo;
        hoja = velo = null;
        b.setOnClickListener(null);
        b.setClickable(false);
        b.animate().alpha(0).setDuration(CORTA).withEndAction(() -> todo.removeView(b)).start();
        a.animate().translationY(a.getHeight() + dp(60)).setDuration(CORTA + 40)
                .withEndAction(() -> todo.removeView(a)).start();
    }

    private void pintarCalidad() {
        Calidad c = ajustes.calidad();
        calidad.setText("Calidad " + (c == null ? "automática" : c.nombre.toLowerCase()));
    }

    @Override
    public void onBackPressed() {
        if (hoja != null) {
            cerrarHoja();
        } else if (guia != null) {
            if (!guia.atras()) {
                if (Ajustes.leer(ajustes.direccion()) == null) {
                    super.onBackPressed();
                } else {
                    cerrarGuia();
                }
            }
        } else if (formulario.getVisibility() == View.VISIBLE && Ajustes.leer(ajustes.direccion()) != null) {
            verFormulario(false);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        esperandoRed = false;
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(avisoRed);
        Actualizar.aviso = this::parado;
        Actualizar.programar(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        pantallas.invalidate();
        pintarCalidad();
        if (encendiendo) {
            return;
        }
        if (emparejando) {
            // Ha ido a mirar algo mientras el PIN sigue en pantalla: no empezar otro
            return;
        }

        Sesion.Fin fin = Sesion.fin;
        Sesion.fin = Sesion.Fin.NINGUNO;
        if (Ajustes.leer(ajustes.direccion()) == null) {
            parado(null);
            if (guia == null) {
                verGuia(ajustes.paso());
            }
            guia.refrescar();
            return;
        }
        if (guia != null) {
            // Ha ido a Tailscale a buscar la dirección: no conectar con la de antes
            guia.refrescar();
            return;
        }
        if (Actualizar.pedida(this)) {
            // Vuelve de dar el permiso para instalar
            Actualizar.pedida(this, false);
            if (Actualizar.permitido(this)) {
                actualizar();
                return;
            }
        }
        // Si solo es una reconexión, no girar el móvil a medio camino
        setRequestedOrientation(fin == Sesion.Fin.RECONECTAR || fin == Sesion.Fin.CORTE
                ? ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        switch (fin) {
            case USUARIO:
                parado(null);
                break;
            case PC:
                parado("Tu PC ha cerrado la sesión.");
                break;
            case CORTE:
                reintentar(Sesion.detalle != null ? Sesion.detalle : "Se ha cortado la conexión.");
                break;
            default:
                conectar();
        }
    }

    @Override
    protected void onPause() {
        visible = false;
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        Actualizar.aviso = null;
        Actualizar.dejada = SystemClock.elapsedRealtime();
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(avisoRed);
        if (!emparejando) {
            turno++;
        }
        encendiendo = false;
        h.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onDestroy() {
        turno++;
        super.onDestroy();
    }

    private void verGuia(int paso) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(direccion.getWindowToken(), 0);
        guia = new Guia(this, ajustes, paso, d -> {
            cerrarGuia();
            direccion.setText(d);
            guardar();
        });
        todo.addView(guia, new FrameLayout.LayoutParams(-1, -1));
        todo.requestApplyInsets();
    }

    private void cerrarGuia() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(guia.getWindowToken(), 0);
        todo.removeView(guia);
        guia = null;
    }

    private void guardar() {
        String d = direccion.getText().toString().trim();
        if (Ajustes.leer(d) == null) {
            direccion.setError("No es una dirección válida");
            return;
        }
        if (!d.equals(ajustes.direccion())) {
            Fotos.borrar(this);
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(direccion.getWindowToken(), 0);
        ajustes.direccion(d);
        Sesion.pantalla = 1;
        Sesion.reintentos = 0;
        Sesion.bajadas = 0;
        conectar();
    }

    private void conectar() {
        h.removeCallbacksAndMessages(null);
        int mio = ++turno;
        emparejando = false;
        esperandoRed = false;
        ocupado();
        if (encenderTailscale(mio)) {
            return;
        }
        buscar(mio);
    }

    /** @return true si estaba apagado y se ha pedido encenderlo: la conexión sigue sola después */
    private boolean encenderTailscale(int mio) {
        long ahora = SystemClock.elapsedRealtime();
        if (Conector.hayVpn(this) || !hayTailscale() || ahora - encendidoPedido < MS_ENTRE_PETICIONES) {
            return false;
        }
        encendidoPedido = ahora;
        try {
            startActivity(new Intent(TAILSCALE_ENCENDER).setPackage(TAILSCALE));
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
        encendiendo = true;
        poner(AMBAR, ENCENDIENDO);
        esperarTailscale(mio, ahora + MS_ENCENDER);
        return true;
    }

    private void esperarTailscale(int mio, long limite) {
        h.postDelayed(() -> {
            if (mio != turno) {
                return;
            }
            if (!Conector.hayVpn(this) && SystemClock.elapsedRealtime() < limite) {
                esperarTailscale(mio, limite);
                return;
            }
            encendiendo = false;
            poner(AMBAR, "Conectando");
            buscar(mio);
        }, 250);
    }

    // --- Versión nueva ---

    private void pintarActualizar() {
        String v = Actualizar.nueva(this);
        actualizar.setText("Actualizar a Moni " + v);
        actualizar.setVisibility(v != null && conectar.getVisibility() == View.VISIBLE ? View.VISIBLE : View.GONE);
    }

    private void pedirActualizar() {
        if (Actualizar.permitido(this)) {
            actualizar();
            return;
        }
        Actualizar.pedida(this, true);
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            Toast.makeText(this, "Activa el permiso y vuelve atrás. Solo hace falta una vez.", Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException e) {
            Actualizar.pedida(this, false);
            parado("Da permiso a Moni para instalar apps en los ajustes de Android.");
        }
    }

    private void actualizar() {
        h.removeCallbacksAndMessages(null);
        int mio = ++turno;
        ocupado();
        poner(AMBAR, "Descargando");
        new Thread(() -> {
            try {
                Actualizar.descargar(this, n -> runOnUiThread(() -> {
                    if (mio == turno) {
                        estado.setText("Descargando, " + n + " %");
                    }
                }));
                runOnUiThread(() -> {
                    if (mio == turno) {
                        cancelar.setVisibility(View.GONE);
                        estado.setText("Instalando");
                        mensaje.setText("Moni se va a cerrar para actualizarse.\nÁbrela otra vez en unos segundos.");
                        h.postDelayed(() -> instalar(mio), 1500);
                    }
                });
            } catch (IOException e) {
                falloActualizar(mio, "No se ha podido descargar. Prueba otra vez en un rato.");
            }
        }, "actualizar").start();
    }

    private void instalar(int mio) {
        new Thread(() -> {
            try {
                Actualizar.instalar(this, false);
            } catch (IOException | RuntimeException e) {
                falloActualizar(mio, "No se ha podido actualizar Moni. Puedes seguir usándola.");
            }
        }, "actualizar").start();
    }

    private void falloActualizar(int mio, String s) {
        runOnUiThread(() -> {
            if (mio == turno) {
                parado(s);
            }
        });
    }

    private boolean hayTailscale() {
        return getPackageManager().getLaunchIntentForPackage(TAILSCALE) != null;
    }

    private void buscar(int mio) {
        new Thread(() -> {
            try {
                Intent i = new Conector(this).preparar(pin -> runOnUiThread(() -> {
                    if (mio == turno) {
                        mostrar(pin);
                    }
                }));
                runOnUiThread(() -> {
                    if (mio != turno) {
                        return;
                    }
                    emparejando = false;
                    if (visible) {
                        // Si la sesión muere sin explicar nada, cuenta como corte
                        startActivity(i);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                        // Así, si vuelve solo para reconectar, ya está tumbada y no gira
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
                    }
                });
            } catch (Conector.Fallo f) {
                runOnUiThread(() -> {
                    if (mio != turno) {
                        return;
                    }
                    emparejando = false;
                    if (f.pinCaducado && visible && renovaciones < RENOVACIONES_PIN) {
                        renovaciones++;
                        conectar();
                    } else if (f.reintentable && visible) {
                        reintentar(f.getMessage());
                    } else {
                        parado(f.getMessage());
                    }
                });
            }
        }, "conectar").start();
    }

    /** Espera 1, 2, 4, 8 y 15 segundos entre intentos; luego deja el botón. */
    private void reintentar(String motivo) {
        esperandoRed = true;
        if (Sesion.reintentos >= REINTENTOS) {
            parado(motivo);
            return;
        }
        int s = Math.min(15, 1 << Sesion.reintentos++);
        ocupado();
        poner(AMBAR, "Reconectando");
        mensaje.setText(motivo + "\nLo intento otra vez en " + s + " s.");
        h.postDelayed(this::conectar, s * 1000L);
    }

    @Override
    public void mostrar(String n) {
        emparejando = true;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        ocupado();
        poner(AMBAR, "Esperando tu permiso");
        pantallas.setVisibility(View.GONE);
        apoyo.setVisibility(View.GONE);
        pin.setVisibility(View.VISIBLE);
        pin.setText(n);
        mensaje.setText("Escribe este número en tu ordenador:\n1. Abre https://localhost:47990\n2. Entra en PIN\n3. Escríbelo, pon un nombre y envíalo\n\nSolo se hace una vez.");
    }

    private void poner(int color, String s) {
        punto.setBackground(caja(this, color, 5));
        estado.setText(s);
    }

    private void normal() {
        nombre.setText(ajustes.nombre());
        pin.setVisibility(View.GONE);
        pantallas.setVisibility(View.VISIBLE);
        apoyo.setVisibility(View.VISIBLE);
        mensaje.setVisibility(View.VISIBLE);
        formulario.setVisibility(View.GONE);
        tailscale.setVisibility(View.GONE);
    }

    private void ocupado() {
        normal();
        poner(AMBAR, "Conectando");
        mensaje.setText("");
        pantallas.conectando(true);
        conectar.setVisibility(View.GONE);
        pie.setVisibility(View.GONE);
        actualizar.setVisibility(View.GONE);
        cancelar.setVisibility(View.VISIBLE);
    }

    /** @param error lo que ha pasado, o null si está todo bien */
    private void parado(String error) {
        normal();
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        pantallas.conectando(false);
        cancelar.setVisibility(View.GONE);
        conectar.setVisibility(View.VISIBLE);
        pie.setVisibility(View.VISIBLE);
        mensaje.setText(error != null ? error : ultimaVez());
        mensaje.setTextColor(error != null ? HUESO : SUAVE);
        poner(LINEA, "Buscando tu PC");
        boolean falta = error != null && !Conector.hayVpn(this) && hayTailscale();
        tailscale.setVisibility(falta ? View.VISIBLE : View.GONE);
        pintarActualizar();
        Actualizar.revisar(this, () -> runOnUiThread(this::pintarActualizar));
        vigilar(turno);
    }

    private void verFormulario(boolean si) {
        formulario.setVisibility(si ? View.VISIBLE : View.GONE);
        conectar.setVisibility(si ? View.GONE : View.VISIBLE);
        pie.setVisibility(si ? View.GONE : View.VISIBLE);
        mensaje.setVisibility(si ? View.GONE : View.VISIBLE);
        apoyo.setVisibility(si ? View.GONE : View.VISIBLE);
        pintarActualizar();
        if (si) {
            tailscale.setVisibility(View.GONE);
        } else {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(direccion.getWindowToken(), 0);
        }
    }

    /** Mientras está parada, mira cada pocos segundos si el PC responde. */
    private void vigilar(int mio) {
        ComputerDetails.AddressTuple pc = Ajustes.leer(ajustes.direccion());
        if (pc == null) {
            poner(LINEA, "Sin PC todavía");
            return;
        }
        new Thread(() -> {
            int ms = Conector.medir(pc);
            h.post(() -> {
                if (mio != turno || !visible) {
                    return;
                }
                poner(ms < 0 ? ROJO : VERDE, ms < 0 ? "No responde" : "Encendido, a " + ms + " ms");
                h.postDelayed(() -> vigilar(mio), 5000);
            });
        }, "vigilar").start();
    }

    private String ultimaVez() {
        long t = Fotos.cuando(this, Sesion.pantalla);
        if (t == 0) {
            return "";
        }
        long min = (System.currentTimeMillis() - t) / 60000;
        return "Así lo dejaste " + (min < 1 ? "ahora mismo" : min < 60 ? "hace " + min + " min"
                : min < 1440 ? "hace " + cuantos(min / 60, "hora") : "hace " + cuantos(min / 1440, "día"));
    }

    private static String cuantos(long n, String s) {
        return n + " " + s + (n == 1 ? "" : "s");
    }
}
