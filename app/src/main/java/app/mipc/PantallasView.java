package app.mipc;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** Las dos pantallas del PC colocadas como en la realidad: la 2 encima de la 1. */
@SuppressLint("ViewConstructor")
final class PantallasView extends View {
    private static final float PROPORCION = .63f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF[] sitio = {new RectF(), new RectF()};
    private final RectF borde = new RectF();
    private final Path recorte = new Path();
    private final Rect origen = new Rect();
    private final IntConsumer alTocar;
    private final Trazo trazo;
    private final int margen, hueco;
    /** 0 = elegida la 1, 1 = elegida la 2. */
    private float eleccion = Sesion.pantalla - 1;
    private float apagado;
    private boolean conectando;
    private int pulsada;

    PantallasView(Context c, IntConsumer alTocar) {
        super(c);
        this.alTocar = alTocar;
        margen = Estilo.dp(c, 6);
        hueco = Estilo.dp(c, 12);
        trazo = new Trazo(this, Estilo.dp(c, 3));
        setContentDescription("Pantallas del PC. Arriba la 2, abajo la 1");
    }

    void conectando(boolean si) {
        if (si == conectando) {
            return;
        }
        conectando = si;
        trazo.andar(si);
        ValueAnimator a = ValueAnimator.ofFloat(apagado, si ? 1 : 0).setDuration(Estilo.MEDIA);
        a.addUpdateListener(v -> {
            apagado = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    void elegir(int n) {
        ValueAnimator a = ValueAnimator.ofFloat(eleccion, n - 1).setDuration(Estilo.MEDIA);
        a.setInterpolator(Estilo.SALE);
        a.addUpdateListener(v -> {
            eleccion = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        trazo.andar(false);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float ancho = w - 2 * margen, alto = h - 2 * margen - hueco;
        ancho = Math.min(ancho, alto / ((1 + PROPORCION) * 9 / 16));
        float a1 = ancho * 9 / 16, a2 = a1 * PROPORCION, x = w / 2f, y = (h - a1 - a2 - hueco) / 2;
        sitio[1].set(x - ancho * PROPORCION / 2, y, x + ancho * PROPORCION / 2, y + a2);
        sitio[0].set(x - ancho / 2, y + a2 + hueco, x + ancho / 2, y + a2 + hueco + a1);
    }

    @Override
    protected void onDraw(Canvas c) {
        float radio = Estilo.dp(getContext(), 9);
        for (int i = 0; i < 2; i++) {
            RectF r = sitio[i];
            float mia = i == 0 ? 1 - eleccion : eleccion;
            c.save();
            if (pulsada == i + 1) {
                c.scale(.97f, .97f, r.centerX(), r.centerY());
            }
            recorte.rewind();
            recorte.addRoundRect(r, radio, radio, Path.Direction.CW);
            c.save();
            c.clipPath(recorte);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Estilo.PANEL);
            c.drawRect(r, p);
            Bitmap b = Fotos.ver(getContext(), i + 1);
            if (b != null) {
                origen.set(0, 0, b.getWidth(), b.getHeight());
                p.setAlpha((int) (255 * (.62f + .38f * mia) * (1 - .55f * apagado)));
                c.drawBitmap(b, origen, r, p);
                p.setAlpha(255);
            } else {
                p.setColor(Estilo.SUAVE);
                p.setTypeface(Estilo.letra(getContext(), 700));
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(r.height() * .3f);
                c.drawText(String.valueOf(i + 1), r.centerX(), r.centerY() + r.height() * .1f, p);
            }
            c.restore();
            c.restore();
        }
        // El marco viaja de una pantalla a la otra
        float s = Estilo.dp(getContext(), 4), t = eleccion;
        borde.set(entre(sitio[0].left, sitio[1].left, t) - s, entre(sitio[0].top, sitio[1].top, t) - s,
                entre(sitio[0].right, sitio[1].right, t) + s, entre(sitio[0].bottom, sitio[1].bottom, t) + s);
        if (conectando) {
            trazo.dibujar(c, borde, radio + s);
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Estilo.dp(getContext(), 3));
            p.setColor(Estilo.HUESO);
            c.drawRoundRect(borde, radio + s, radio + s, p);
        }
    }

    private static float entre(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int n = sitio[1].contains(e.getX(), e.getY()) ? 2 : sitio[0].contains(e.getX(), e.getY()) ? 1 : 0;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pulsada = conectando ? 0 : n;
                break;
            case MotionEvent.ACTION_UP:
                if (n != 0 && n == pulsada) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    alTocar.accept(n);
                }
                pulsada = 0;
                break;
            case MotionEvent.ACTION_CANCEL:
                pulsada = 0;
                break;
            default:
                return true;
        }
        invalidate();
        return true;
    }
}
