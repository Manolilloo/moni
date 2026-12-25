package app.moni;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.widget.TextView;

import com.limelight.R;

import java.util.function.Consumer;

/** Colores, letra y piezas del diseño «Marco». */
final class Estilo {
    static final int HUESO = 0xFFECE7DC, SUAVE = 0xFFC5C0B4, LINEA = 0xFF6F6B62, GRIS = 0xFF2A2823,
            PANEL = 0xFF171613, TINTA = 0xFF0B0B0A, VERDE = 0xFF86D694, AMBAR = 0xFFF0B44A, ROJO = 0xFFFF5A36;

    /** Entra rápido y frena suave. */
    static final Interpolator SALE = new PathInterpolator(.16f, 1f, .3f, 1f);
    static final int CORTA = 160, MEDIA = 260, LARGA = 380;

    private static final ArgbEvaluator MEZCLA = new ArgbEvaluator();

    private Estilo() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static Typeface letra(Context c, int peso) {
        return c.getResources().getFont(peso >= 700 ? R.font.archivo_700 : peso >= 600 ? R.font.archivo_600 : R.font.archivo_500);
    }

    static int mezcla(int a, int b, float t) {
        return (int) MEZCLA.evaluate(t, a, b);
    }

    static GradientDrawable caja(Context c, int color, float radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radio));
        return g;
    }

    static TextView texto(Context c, String s, float tam, int peso, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(tam);
        t.setTypeface(letra(c, peso));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Las etiquetas de sitio fijo crecen con el ajuste de letra del móvil, pero sin salirse. */
    static void fijo(TextView t, float tam) {
        float escala = Math.min(1.15f, t.getResources().getConfiguration().fontScale);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, tam * escala);
        t.setSingleLine();
    }

    static EditText campo(Context c, String pista) {
        EditText e = new EditText(c);
        e.setHint(pista);
        e.setHintTextColor(0xFFA8A296);
        e.setTextColor(HUESO);
        e.setTextSize(18);
        e.setTypeface(letra(c, 500));
        e.setBackground(caja(c, GRIS, 14));
        e.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        e.setSingleLine();
        return e;
    }

    /** Se hunde un poco bajo el dedo y vibra lo justo. */
    @SuppressLint("ClickableViewAccessibility")
    static <T extends View> T pulsable(T v, Runnable accion) {
        v.setFocusable(false);
        v.setOnTouchListener((w, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                w.animate().scaleX(.93f).scaleY(.93f).setDuration(80).start();
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                w.animate().scaleX(1).scaleY(1).setDuration(CORTA).setInterpolator(SALE).start();
            }
            return false;
        });
        v.setOnClickListener(w -> {
            w.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            accion.run();
        });
        return v;
    }

    /** Botón ancho con texto. Lleno para la acción principal, con borde para las demás. */
    static TextView ancho(Context c, String s, boolean lleno, Runnable accion) {
        TextView t = texto(c, s, 20, 700, lleno ? TINTA : HUESO);
        GradientDrawable g = caja(c, lleno ? HUESO : 0, 18);
        if (!lleno) {
            g.setStroke(dp(c, 2), LINEA);
        }
        t.setBackground(g);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 20), 0, dp(c, 20), 0);
        return pulsable(t, accion);
    }

    /** Icono con su nombre debajo. */
    static final class Boton extends LinearLayout {
        private final ImageView icono;
        private final TextView nombre;
        private final int reposo;
        private float t;
        private ValueAnimator anim;

        Boton(Context c, int dibujo, String s, int reposo, Runnable accion) {
            super(c);
            this.reposo = reposo;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            icono = new ImageView(c);
            addView(icono, new LayoutParams(dp(c, 25), dp(c, 25)));
            nombre = texto(c, s, 12, 600, HUESO);
            fijo(nombre, 12);
            LayoutParams p = new LayoutParams(-2, -2);
            p.topMargin = dp(c, 4);
            addView(nombre, p);
            poner(dibujo, s);
            pintar(0);
            pulsable(this, accion);
        }

        void poner(int dibujo, String s) {
            icono.setImageResource(dibujo);
            nombre.setText(s);
            setContentDescription(s);
        }

        /** Cambia el icono con un pequeño giro de escala. */
        void cambiar(int dibujo, String s) {
            icono.animate().scaleX(.4f).scaleY(.4f).alpha(0).setDuration(90).withEndAction(() -> {
                poner(dibujo, s);
                icono.animate().scaleX(1).scaleY(1).alpha(1).setDuration(MEDIA).setInterpolator(SALE).start();
            }).start();
        }

        void activo(boolean a) {
            if (anim != null) {
                anim.cancel();
            }
            anim = ValueAnimator.ofFloat(t, a ? 1 : 0).setDuration(CORTA);
            anim.addUpdateListener(v -> pintar((float) v.getAnimatedValue()));
            anim.start();
            setSelected(a);
        }

        private void pintar(float f) {
            t = f;
            setBackground(caja(getContext(), mezcla(reposo, reposo == 0 && f == 0 ? 0 : HUESO, f), 14));
            int tinta = mezcla(HUESO, TINTA, f);
            icono.setImageTintList(ColorStateList.valueOf(tinta));
            nombre.setTextColor(tinta);
        }
    }

    /** Lista de calidades, igual en el inicio y durante la sesión. */
    static LinearLayout calidades(Context c, Calidad elegida, Calidad ahora, Consumer<Calidad> alElegir) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        fila(c, l, "Automática", ahora == null ? "Según tu conexión" : "Ahora va en " + ahora.nombre,
                elegida == null, () -> alElegir.accept(null));
        Calidad[] todas = Calidad.values();
        for (int i = todas.length - 1; i >= 0; i--) {
            Calidad q = todas[i];
            fila(c, l, q.nombre, q.alto + "p, " + q.fps + " FPS, " + q.kbps / 1000 + " Mbps",
                    elegida == q, () -> alElegir.accept(q));
        }
        return l;
    }

    private static void fila(Context c, LinearLayout l, String titulo, String detalle, boolean si, Runnable r) {
        LinearLayout f = new LinearLayout(c);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(c, 16), dp(c, 8), dp(c, 14), dp(c, 8));
        f.setBackground(caja(c, si ? HUESO : 0, 14));
        LinearLayout tx = new LinearLayout(c);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(texto(c, titulo, 16, 700, si ? TINTA : HUESO));
        TextView d = texto(c, detalle, 13, 500, si ? 0xFF4A473F : SUAVE);
        d.setPadding(0, dp(c, 3), 0, 0);
        tx.addView(d);
        f.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        if (si) {
            ImageView v = new ImageView(c);
            v.setImageResource(R.drawable.moni_check);
            v.setImageTintList(ColorStateList.valueOf(TINTA));
            f.addView(v, dp(c, 24), dp(c, 24));
        }
        f.setMinimumHeight(dp(c, 56));
        f.setSelected(si);
        l.addView(pulsable(f, r), new LinearLayout.LayoutParams(-1, -2));
    }
}
