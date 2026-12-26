package app.moni;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.net.Uri;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import static app.moni.Estilo.*;

/** «Invítame a un café»: abre la página de donaciones en el navegador. Quieto salvo al tocarlo. */
@SuppressLint("ViewConstructor")
final class Apoyo extends View {
    private static final String WEB = "https://ko-fi.com/manolilloo";
    /** De más a menos claro: se usa el primero que cabe, y si no, solo la taza. */
    private static final String[] TEXTOS = {"Invítame a un café", "Apoyar", ""};
    private static final long MS_ENTRE_TOQUES = 1500;

    private final Activity a;
    private final int reserva, lado, hueco;
    private final Paint letra = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path taza = new Path(), tramo = new Path();
    private final PathMeasure[] vapor = {vapor(7.6f), vapor(12.4f)};
    private final ValueAnimator anim = ValueAnimator.ofFloat(0, 1).setDuration(LARGA + MEDIA);
    private String texto = TEXTOS[0];
    private long abierto = -MS_ENTRE_TOQUES;

    /** @param reserva ancho que hay que dejar libre en la fila para lo que tiene al lado */
    Apoyo(Activity a, int reserva) {
        super(a);
        this.a = a;
        this.reserva = reserva;
        lado = dp(a, 22);
        hueco = dp(a, 7);
        letra.setColor(HUESO);
        letra.setTypeface(letra(a, 600));
        letra.setTextSize(dp(a, 15) * Math.min(1.15f, getResources().getConfiguration().fontScale));
        linea.setColor(HUESO);
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeWidth(2);
        linea.setStrokeCap(Paint.Cap.ROUND);
        linea.setStrokeJoin(Paint.Join.ROUND);
        // Todo el dibujo va en una cuadrícula de 24
        taza.moveTo(4, 10.5f);
        taza.lineTo(16, 10.5f);
        taza.lineTo(16, 16);
        taza.quadTo(16, 20.5f, 11.5f, 20.5f);
        taza.lineTo(8.5f, 20.5f);
        taza.quadTo(4, 20.5f, 4, 16);
        taza.close();
        taza.moveTo(16, 12);
        taza.lineTo(17.5f, 12);
        taza.cubicTo(21.5f, 12, 21.5f, 17.5f, 17.5f, 17.5f);
        taza.lineTo(16, 17.5f);
        anim.addUpdateListener(v -> invalidate());
        setContentDescription("Invítame a un café. Apoya a Moni en Ko-fi; se abre en el navegador");
        pulsable(this, this::abrir);
    }

    private static PathMeasure vapor(float x) {
        Path p = new Path();
        p.moveTo(x, 7);
        p.cubicTo(x - 1.8f, 5.4f, x + 1.8f, 4.1f, x, 2.5f);
        return new PathMeasure(p, false);
    }

    private void abrir() {
        long ahora = SystemClock.elapsedRealtime();
        if (ahora - abierto < MS_ENTRE_TOQUES) {
            return;
        }
        abierto = ahora;
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(WEB)).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException | SecurityException e) {
            a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Apoyar a Moni", WEB));
            Toast.makeText(a, "No encuentro un navegador. He copiado la dirección: " + WEB, Toast.LENGTH_LONG).show();
        }
    }

    /** Al tocar, el vapor se va hacia arriba y sale otro. */
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && !anim.isStarted() && ValueAnimator.areAnimatorsEnabled()) {
            anim.start();
        }
        return super.onTouchEvent(e);
    }

    @Override
    protected void onDetachedFromWindow() {
        anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int libre = MeasureSpec.getMode(w) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(w) - reserva;
        int ancho = 0;
        for (String s : TEXTOS) {
            texto = s;
            ancho = lado + (s.isEmpty() ? 0 : hueco + (int) Math.ceil(letra.measureText(s)));
            if (ancho <= libre) {
                break;
            }
        }
        int minimo = dp(a, 48);
        setMeasuredDimension(Math.max(ancho, minimo), minimo);
    }

    @Override
    protected void onDraw(Canvas c) {
        float ancho = texto.isEmpty() ? 0 : letra.measureText(texto), medio = getHeight() / 2f;
        c.drawText(texto, getWidth() - ancho, medio - (letra.ascent() + letra.descent()) / 2, letra);
        c.save();
        c.translate(getWidth() - ancho - (texto.isEmpty() ? 0 : hueco) - lado, medio - lado / 2f);
        c.scale(lado / 24f, lado / 24f);
        c.drawPath(taza, linea);
        for (int i = 0; i < vapor.length; i++) {
            if (!anim.isStarted()) {
                humo(c, vapor[i], 0, 1);
                continue;
            }
            // El segundo hilo va un poco por detrás del primero
            float t = Math.max(0, Math.min(1, (anim.getAnimatedFraction() - .15f * i) / .85f));
            humo(c, vapor[i], SALE.getInterpolation(Math.min(1, t / .5f)), 1);
            humo(c, vapor[i], 0, SALE.getInterpolation(Math.max(0, (t - .4f) / .6f)));
        }
        c.restore();
    }

    private void humo(Canvas c, PathMeasure m, float desde, float hasta) {
        if (hasta - desde > .01f) {
            tramo.rewind();
            m.getSegment(desde * m.getLength(), hasta * m.getLength(), tramo, true);
            c.drawPath(tramo, linea);
        }
    }
}
