package app.moni;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;

/** Abre el panel del móvil para enviar la pantalla a una tele. De lo demás se encarga Android. */
final class Tele {
    /** Samsung tiene su propio panel, Smart View. */
    private static final String SMART_VIEW = "com.samsung.wfd.LAUNCH_WFD_PICKER_DLG";
    private static final long MS_ENTRE_TOQUES = 1500;
    private static long abierto = -MS_ENTRE_TOQUES;

    private Tele() {}

    static void elegir(Activity a) {
        long ahora = SystemClock.elapsedRealtime();
        if (ahora - abierto < MS_ENTRE_TOQUES) {
            return;
        }
        abierto = ahora;
        if (!a.getApplicationContext().getSystemService(WifiManager.class).isWifiEnabled()) {
            // Sin wifi, algunos móviles enseñan el panel pero no dejan activarlo, y no dicen por qué
            abrir(a, Settings.Panel.ACTION_WIFI);
            Toast.makeText(a, "Enciende el wifi para enviar a la tele y toca Tele otra vez", Toast.LENGTH_LONG).show();
            return;
        }
        if ("samsung".equalsIgnoreCase(Build.MANUFACTURER) && abrir(a, SMART_VIEW) || abrir(a, Settings.ACTION_CAST_SETTINGS)) {
            return;
        }
        Toast.makeText(a, "Desliza desde arriba y busca «Enviar pantalla» o «Smart View»", Toast.LENGTH_LONG).show();
    }

    private static boolean abrir(Activity a, String panel) {
        try {
            a.startActivity(new Intent(panel));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
