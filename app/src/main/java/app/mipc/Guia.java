package app.mipc;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static app.mipc.Estilo.*;

/** La primera vez: del «no sé qué es esto» a estar conectado, paso a paso. */
@SuppressLint("ViewConstructor")
final class Guia extends ScrollView {
    static final String TAILSCALE = "com.tailscale.ipn";
    private static final String WEB = "https://github.com/Manolilloo/mi-pc/blob/main/docs/GUIA.md";
    private static final Pattern IP = Pattern.compile("(?<![\\d.])100(?:\\.\\d{1,3}){3}(?![\\d.])");
    private static final int PASOS = 3;

    private final Activity a;
    private final Ajustes ajustes;
    private final Consumer<String> alAcabar;
    private final LinearLayout l;
    private View punto;
    private TextView estado, abrir;
    private EditText direccion;
    private int paso;

    Guia(Activity a, Ajustes ajustes, int paso, Consumer<String> alAcabar) {
        super(a);
        this.a = a;
        this.ajustes = ajustes;
        this.alAcabar = alAcabar;
        setBackgroundColor(0xFF000000);
        setFillViewport(true);
        setClickable(true);
        l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        addView(l);
        ir(paso);
    }

    /** @return false si ya estaba en el primer paso */
    boolean atras() {
        if (paso == 0) {
            return false;
        }
        ir(paso - 1);
        return true;
    }

    /** Al volver de otra app: puede que Tailscale ya esté instalado o encendido. */
    void refrescar() {
        if (paso != 1) {
            return;
        }
        boolean hay = hay(a), vpn = Conector.hayVpn(a);
        punto.setBackground(caja(a, hay && vpn ? VERDE : AMBAR, 5));
        estado.setText(!hay ? "Falta instalar Tailscale" : vpn ? "Tailscale está encendido" : "Tailscale está apagado");
        abrir.setText(hay ? "Abrir Tailscale" : "Instalar Tailscale");
    }

    static boolean hay(Activity a) {
        return a.getPackageManager().getLaunchIntentForPackage(TAILSCALE) != null;
    }

    private void ir(int n) {
        paso = n;
        ajustes.paso(n);
        l.removeAllViews();
        direccion = null;
        scrollTo(0, 0);

        LinearLayout barras = new LinearLayout(a);
        for (int i = 0; i < PASOS; i++) {
            View b = new View(a);
            b.setBackground(caja(a, i <= n ? HUESO : GRIS, 2));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(4), 1);
            p.rightMargin = i < PASOS - 1 ? dp(6) : 0;
            barras.addView(b, p);
        }
        l.addView(barras);
        poner(texto(a, "Paso " + (n + 1) + " de " + PASOS, 15, 600, SUAVE), 18);

        switch (n) {
            case 0:
                titulo("Prepara tu ordenador", "Hay que instalar dos programas gratuitos. Se hace una sola vez.");
                linea(1, "Pulsa «Enviarme la guía» y mándatela, por ejemplo, por correo.");
                linea(2, "Ábrela en el ordenador y sigue los pasos.");
                linea(3, "Cuando acabes, vuelve aquí.");
                hueco();
                boton("Enviarme la guía", false, this::enviar);
                boton("Ya está, siguiente", true, () -> ir(1));
                break;
            case 1:
                titulo("Conecta este móvil", "Tailscale une tu móvil y tu ordenador por un camino privado, también fuera de casa.");
                linea(1, "Instala Tailscale y ábrelo.");
                linea(2, "Entra con la misma cuenta que en el ordenador.");
                linea(3, "Acepta el permiso de VPN y vuelve aquí.");
                LinearLayout e = new LinearLayout(a);
                e.setGravity(Gravity.CENTER_VERTICAL);
                punto = new View(a);
                e.addView(punto, dp(9), dp(9));
                estado = texto(a, "", 16, 600, HUESO);
                estado.setPadding(dp(9), 0, 0, 0);
                estado.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
                e.addView(estado);
                poner(e, 22);
                hueco();
                abrir = boton("", false, this::abrirTailscale);
                boton("Siguiente", true, () -> ir(2));
                refrescar();
                break;
            default:
                titulo("Busca tu ordenador", "Mi PC necesita saber cuál es el tuyo.");
                linea(1, "Abre Tailscale y toca el nombre de tu ordenador.");
                linea(2, "Copia el número que empieza por 100.");
                linea(3, "Vuelve y pulsa «Pegar».");
                campo();
                hueco();
                boton("Abrir Tailscale", false, this::abrirTailscale);
                boton("Conectar", true, this::acabar);
        }
    }

    private void campo() {
        LinearLayout f = new LinearLayout(a);
        direccion = Estilo.campo(a, "100.x.y.z");
        direccion.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        direccion.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        direccion.setContentDescription("Dirección de tu ordenador");
        direccion.setOnEditorActionListener((v, id, ev) -> {
            acabar();
            return true;
        });
        f.addView(direccion, new LinearLayout.LayoutParams(0, dp(54), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(110), dp(54));
        p.leftMargin = dp(10);
        f.addView(ancho(a, "Pegar", false, this::pegar), p);
        poner(f, 24);
    }

    /** Vale aunque se haya copiado con más texto alrededor. */
    private void pegar() {
        ClipData c = a.getSystemService(ClipboardManager.class).getPrimaryClip();
        CharSequence s = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).coerceToText(a);
        Matcher m = IP.matcher(s == null ? "" : s);
        if (m.find()) {
            direccion.setText(m.group());
            direccion.setSelection(direccion.length());
            direccion.setError(null);
        } else {
            direccion.requestFocus();
            direccion.setError("No has copiado un número que empiece por 100");
        }
    }

    private void acabar() {
        String d = direccion.getText().toString().trim();
        if (Ajustes.leer(d) == null) {
            direccion.requestFocus();
            direccion.setError(d.isEmpty() ? "Pega aquí el número" : "No es una dirección válida");
            return;
        }
        alAcabar.accept(d);
    }

    private void enviar() {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Preparar mi ordenador para Mi PC")
                .putExtra(Intent.EXTRA_TEXT, "Abre esto en tu ordenador: " + WEB);
        a.startActivity(Intent.createChooser(i, "Enviarme la guía"));
    }

    private void abrirTailscale() {
        Intent i = a.getPackageManager().getLaunchIntentForPackage(TAILSCALE);
        try {
            a.startActivity(i != null ? i : new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + TAILSCALE)));
        } catch (ActivityNotFoundException e) {
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://tailscale.com/download/android")));
            } catch (ActivityNotFoundException sinNavegador) {
                Toast.makeText(a, "Busca Tailscale en tu tienda de apps", Toast.LENGTH_LONG).show();
            }
        }
    }

    // --- Piezas ---

    private void titulo(String t, String s) {
        TextView v = texto(a, t, 32, 700, HUESO);
        v.setAccessibilityHeading(true);
        poner(v, 6);
        TextView d = texto(a, s, 17, 500, SUAVE);
        d.setLineSpacing(0, 1.25f);
        d.setPadding(0, 0, 0, dp(6));
        poner(d, 12);
    }

    private void linea(int n, String s) {
        LinearLayout f = new LinearLayout(a);
        TextView c = texto(a, String.valueOf(n), 15, 700, TINTA);
        c.setGravity(Gravity.CENTER);
        fijo(c, 15);
        c.setBackground(caja(a, HUESO, 14));
        f.addView(c, dp(28), dp(28));
        TextView t = texto(a, s, 17, 500, HUESO);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(dp(14), dp(2), 0, dp(4));
        f.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        poner(f, 16);
    }

    private void hueco() {
        l.addView(new View(a), new LinearLayout.LayoutParams(1, dp(14), 1));
    }

    private TextView boton(String s, boolean lleno, Runnable r) {
        TextView t = ancho(a, s, lleno, r);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(62));
        p.topMargin = dp(10);
        l.addView(t, p);
        return t;
    }

    private void poner(View v, int arriba) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(arriba);
        l.addView(v, p);
    }

    private int dp(float v) {
        return Estilo.dp(a, v);
    }
}
