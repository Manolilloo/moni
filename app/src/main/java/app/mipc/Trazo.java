package app.mipc;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Una línea que recorre el borde de la pantalla mientras se conecta. */
final class Trazo {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path entero = new Path(), tramo = new Path();
    private final PathMeasure medida = new PathMeasure();
    private final ValueAnimator anim = ValueAnimator.ofFloat(0, 1).setDuration(1500);
    private float t;

    Trazo(View v, float grosor) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(grosor);
        p.setStrokeCap(Paint.Cap.ROUND);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            t = (float) a.getAnimatedValue();
            v.invalidate();
        });
    }

    void andar(boolean si) {
        if (si && !anim.isStarted()) {
            anim.start();
        } else if (!si) {
            anim.cancel();
        }
    }

    void dibujar(Canvas c, RectF r, float radio) {
        p.setColor(Estilo.LINEA);
        c.drawRoundRect(r, radio, radio, p);
        p.setColor(Estilo.HUESO);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            c.drawRoundRect(r, radio, radio, p);
            return;
        }
        entero.rewind();
        entero.addRoundRect(r, radio, radio, Path.Direction.CW);
        medida.setPath(entero, true);
        float largo = medida.getLength(), a = t * largo, b = a + largo * .28f;
        tramo.rewind();
        medida.getSegment(a, Math.min(b, largo), tramo, true);
        if (b > largo) {
            medida.getSegment(0, b - largo, tramo, true);
        }
        c.drawPath(tramo, p);
    }

    /** Solo el borde de una vista, para tapar la imagen mientras llega. */
    static final class Vista extends View {
        private final Trazo trazo;
        private final RectF r = new RectF();

        Vista(Context c) {
            super(c);
            trazo = new Trazo(this, Estilo.dp(c, 3));
        }

        void andar(boolean si) {
            trazo.andar(si);
        }

        @Override
        protected void onDraw(Canvas c) {
            float m = Estilo.dp(getContext(), 3);
            r.set(m, m, getWidth() - m, getHeight() - m);
            trazo.dibujar(c, r, Estilo.dp(getContext(), 10));
        }
    }
}
