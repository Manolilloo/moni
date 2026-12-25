package app.moni;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.function.Consumer;

/** La última imagen de cada pantalla del PC. Se guarda solo en la zona privada de la app. */
final class Fotos {
    private static final Bitmap[] memoria = new Bitmap[2];

    private Fotos() {}

    private static File archivo(Context c, int n) {
        return new File(c.getNoBackupFilesDir(), "pantalla" + n + ".jpg");
    }

    static Bitmap ver(Context c, int n) {
        if (memoria[n - 1] == null) {
            memoria[n - 1] = BitmapFactory.decodeFile(archivo(c, n).getPath());
        }
        return memoria[n - 1];
    }

    /** Cuándo se hizo la foto, o 0 si no hay. */
    static long cuando(Context c, int n) {
        return archivo(c, n).lastModified();
    }

    static void borrar(Context c) {
        for (int n = 1; n <= 2; n++) {
            memoria[n - 1] = null;
            archivo(c, n).delete();
        }
    }

    /** Copia lo que se ve ahora. Responde siempre en el hilo principal; con null si no se pudo. */
    static void hacer(SurfaceView v, int n, Consumer<Bitmap> listo) {
        Handler h = new Handler(Looper.getMainLooper());
        if (!v.getHolder().getSurface().isValid()) {
            listo.accept(null);
            return;
        }
        Bitmap b = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(v, b, r -> {
                if (r != PixelCopy.SUCCESS) {
                    listo.accept(null);
                    return;
                }
                memoria[n - 1] = b;
                guardar(v.getContext().getApplicationContext(), n, b);
                listo.accept(b);
            }, h);
        } catch (IllegalArgumentException e) {
            listo.accept(null);
        }
    }

    private static void guardar(Context c, int n, Bitmap b) {
        new Thread(() -> {
            synchronized (memoria) {
                File tmp = new File(c.getNoBackupFilesDir(), "pantalla" + n + ".tmp");
                try (FileOutputStream o = new FileOutputStream(tmp)) {
                    b.compress(Bitmap.CompressFormat.JPEG, 82, o);
                } catch (IOException e) {
                    return;
                }
                tmp.renameTo(archivo(c, n));
            }
        }, "foto").start();
    }
}
