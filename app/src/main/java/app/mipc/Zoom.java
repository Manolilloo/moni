package app.mipc;

import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Pellizcar amplía la imagen; mover dos dedos en paralelo sigue siendo la rueda del ratón.
 * Todo se calcula en coordenadas de pantalla, porque las de la imagen cambian al ampliarla.
 */
final class Zoom {
    private enum Modo { NADA, DUDA, ZOOM, RUEDA }

    private static final float MAXIMO = 5f;

    private final View v;
    private final Runnable alCambiar;
    private final float margenPellizco, margenRueda;
    /** Hueco que la imagen tiene que llenar siempre; null = su sitio normal. */
    private RectF hueco;
    private Modo modo = Modo.NADA;
    private float separacion, focoX, focoY;

    Zoom(View v, Runnable alCambiar) {
        this.v = v;
        this.alCambiar = alCambiar;
        float d = v.getResources().getDisplayMetrics().density;
        margenPellizco = 24 * d;
        margenRueda = 12 * d;
        v.setPivotX(0);
        v.setPivotY(0);
    }

    /** @return true si el gesto es de zoom y no debe llegar al PC */
    boolean tocar(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                modo = Modo.NADA;
                return false;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (modo == Modo.ZOOM) {
                    return true;
                }
                modo = e.getPointerCount() == 2 ? Modo.DUDA : Modo.NADA;
                recordar(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() < 2) {
                    return modo == Modo.ZOOM;
                }
                if (modo == Modo.DUDA) {
                    if (Math.abs(separacion(e) - separacion) > margenPellizco) {
                        modo = Modo.ZOOM;
                        recordar(e);
                    } else if (Math.hypot(focoX(e) - focoX, focoY(e) - focoY) > margenRueda) {
                        modo = Modo.RUEDA;
                    }
                    return modo != Modo.RUEDA;
                }
                if (modo == Modo.ZOOM) {
                    mover(e);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_POINTER_UP:
                return modo == Modo.ZOOM;
            default: // UP o CANCEL
                boolean mio = modo == Modo.ZOOM;
                modo = Modo.NADA;
                return mio;
        }
    }

    /** true mientras los dedos están ampliando o arrastrando la imagen. */
    boolean activo() {
        return modo == Modo.ZOOM;
    }

    boolean ampliado() {
        return hueco == null && v.getScaleX() > 1.01f;
    }

    void quitar(boolean suave) {
        hueco = null;
        ir(1, v.getLeft(), v.getTop(), suave);
    }

    /** Llena un hueco de la pantalla dejando el punto (fx, fy) de la imagen, de 0 a 1, lo más centrado posible. */
    void llenar(RectF h, float fx, float fy) {
        hueco = h;
        float s = minimo();
        float w = v.getWidth() * s, a = v.getHeight() * s;
        ir(s, limitar(h.centerX() - fx * w, h.left, h.right, w), limitar(h.centerY() - fy * a, h.top, h.bottom, a), true);
    }

    private void ir(float s, float x, float y, boolean suave) {
        v.animate().cancel();
        if (suave) {
            v.animate().scaleX(s).scaleY(s).x(x).y(y).setDuration(Estilo.MEDIA).setInterpolator(Estilo.SALE)
                    .withEndAction(alCambiar).start();
        } else {
            v.setScaleX(s);
            v.setScaleY(s);
            v.setX(x);
            v.setY(y);
        }
        alCambiar.run();
    }

    private float minimo() {
        return hueco == null ? 1 : Math.max(hueco.width() / v.getWidth(), hueco.height() / v.getHeight());
    }

    private void mover(MotionEvent e) {
        v.animate().cancel();
        float antes = v.getScaleX();
        float s = Math.max(minimo(), Math.min(MAXIMO, antes * separacion(e) / Math.max(1f, separacion)));
        // El punto entre los dedos se queda debajo de los dedos
        float x = focoX(e) - (focoX - v.getX()) * s / antes;
        float y = focoY(e) - (focoY - v.getY()) * s / antes;
        float w = v.getWidth(), a = v.getHeight();
        v.setScaleX(s);
        v.setScaleY(s);
        if (hueco == null) {
            v.setX(limitar(x, v.getLeft(), v.getLeft() + w, w * s));
            v.setY(limitar(y, v.getTop(), v.getTop() + a, a * s));
        } else {
            v.setX(limitar(x, hueco.left, hueco.right, w * s));
            v.setY(limitar(y, hueco.top, hueco.bottom, a * s));
        }
        recordar(e);
        alCambiar.run();
    }

    /** No deja que la imagen se separe de los bordes del hueco que llena. */
    static float limitar(float pos, float ini, float fin, float lado) {
        return Math.min(ini, Math.max(fin - lado, pos));
    }

    private void recordar(MotionEvent e) {
        separacion = separacion(e);
        focoX = focoX(e);
        focoY = focoY(e);
    }

    private static float separacion(MotionEvent e) {
        return (float) Math.hypot(e.getRawX(0) - e.getRawX(1), e.getRawY(0) - e.getRawY(1));
    }

    private static float focoX(MotionEvent e) {
        return (e.getRawX(0) + e.getRawX(1)) / 2;
    }

    private static float focoY(MotionEvent e) {
        return (e.getRawY(0) + e.getRawY(1)) / 2;
    }
}
