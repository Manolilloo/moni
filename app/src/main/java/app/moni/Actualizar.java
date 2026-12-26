package app.moni;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.SystemClock;

import com.limelight.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Moni se pone al día sola desde sus versiones de GitHub: mira una vez al día, descarga por wifi e instala
 * cuando no se está usando. Android solo acepta la nueva si lleva la misma firma que esta.
 */
final class Actualizar {
    private static final String REPO = "Manolilloo/moni", APK = "Moni.apk";
    private static final long DIA = 24 * 60 * 60 * 1000L, MS_SIN_USAR = 10 * 60 * 1000L;
    private static final long MAXIMO = 200L * 1024 * 1024;
    private static final int TAREA = 71;

    /** La pantalla de inicio, si está abierta: recibe lo que haya que contar. */
    static volatile Consumer<String> aviso;
    /** Cuándo se dejó de ver la app por última vez en este proceso; 0 si no se ha visto. */
    static volatile long dejada;

    private Actualizar() {}

    // --- Qué hay ---

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("actualizar", Context.MODE_PRIVATE);
    }

    private static File archivo(Context c) {
        return new File(c.getNoBackupFilesDir(), APK);
    }

    /** @return la versión que espera («1.3»), o null si ya está al día */
    static String nueva(Context c) {
        String v = datos(c).getString("version", null);
        return BuildConfig.ACTUALIZABLE && v != null && masNueva(v, BuildConfig.VERSION_NAME) ? v : null;
    }

    /** Compara «1.10» con «1.9» por números. Lo que no sea una versión no es más nuevo que nada. */
    static boolean masNueva(String a, String b) {
        if (!a.matches("\\d{1,6}(\\.\\d{1,6}){1,3}")) {
            return false;
        }
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int n = i < x.length ? Integer.parseInt(x[i]) : 0, m = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (n != m) {
                return n > m;
            }
        }
        return false;
    }

    /** Pregunta a GitHub por la última versión publicada. Fuera del hilo principal. */
    private static void mirar(Context c) throws IOException {
        HttpURLConnection h = abrir("https://api.github.com/repos/" + REPO + "/releases/latest");
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            copiar(in, o, 1024 * 1024, null);
            JSONObject j = new JSONObject(new String(o.toByteArray(), StandardCharsets.UTF_8));
            String v = j.getString("tag_name").replaceFirst("^v", "");
            JSONArray l = j.getJSONArray("assets");
            for (int i = 0; i < l.length(); i++) {
                JSONObject a = l.getJSONObject(i);
                String suma = a.optString("digest");
                if (APK.equals(a.getString("name")) && suma.startsWith("sha256:") && masNueva(v, "0")) {
                    datos(c).edit().putString("version", v).putString("suma", suma.substring(7))
                            .putLong("tamano", a.getLong("size")).apply();
                }
            }
            datos(c).edit().putLong("mirado", System.currentTimeMillis()).apply();
        } catch (JSONException e) {
            throw new IOException(e);
        } finally {
            h.disconnect();
        }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "Moni");
        if (h.getResponseCode() != 200) {
            h.disconnect();
            throw new IOException("respuesta " + h.getResponseCode());
        }
        return h;
    }

    private static void copiar(InputStream in, OutputStream out, long maximo, IntConsumer progreso) throws IOException {
        byte[] b = new byte[65536];
        long van = 0;
        int n, antes = -1;
        while ((n = in.read(b)) > 0) {
            van += n;
            if (van > maximo) {
                throw new IOException("demasiado grande");
            }
            out.write(b, 0, n);
            int p = (int) (van * 100 / maximo);
            if (progreso != null && p != antes) {
                progreso.accept(antes = p);
            }
        }
    }

    // --- Descargar ---

    /** Deja la versión nueva comprobada en el móvil. Si ya estaba, no la baja otra vez. */
    static synchronized void descargar(Context c, IntConsumer progreso) throws IOException {
        String v = nueva(c);
        long tamano = datos(c).getLong("tamano", 0);
        if (v == null || tamano <= 0 || tamano > MAXIMO) {
            throw new IOException("no hay versión");
        }
        File f = archivo(c);
        if (vale(c, f)) {
            return;
        }
        HttpURLConnection h = abrir("https://github.com/" + REPO + "/releases/download/v" + v + "/" + APK);
        try (InputStream in = h.getInputStream(); FileOutputStream o = new FileOutputStream(f)) {
            copiar(in, o, tamano, progreso);
        } finally {
            h.disconnect();
        }
        if (!vale(c, f)) {
            f.delete();
            throw new IOException("la descarga no coincide");
        }
    }

    /** Entera, de esta misma app y más nueva. La firma la comprueba Android al instalar. */
    private static boolean vale(Context c, File f) {
        if (f.length() == 0 || f.length() != datos(c).getLong("tamano", 0)) {
            return false;
        }
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) {
                d.update(b, 0, n);
            }
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) {
                s.append(String.format("%02x", x));
            }
            if (!s.toString().equalsIgnoreCase(datos(c).getString("suma", ""))) {
                return false;
            }
        } catch (IOException | NoSuchAlgorithmException e) {
            return false;
        }
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        return p != null && c.getPackageName().equals(p.packageName) && p.getLongVersionCode() > BuildConfig.VERSION_CODE;
    }

    // --- Instalar ---

    static boolean permitido(Context c) {
        return c.getPackageManager().canRequestPackageInstalls();
    }

    /** El usuario ha pulsado «Actualizar» y ha ido a dar el permiso: seguir cuando vuelva. */
    static void pedida(Context c, boolean si) {
        datos(c).edit().putBoolean("pedida", si).commit();
    }

    static boolean pedida(Context c) {
        return datos(c).getBoolean("pedida", false) && nueva(c) != null;
    }

    /** Entrega la versión descargada a Android, que cierra la app para cambiarla. */
    static synchronized void instalar(Context c, boolean soloSinUsar) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo s : pi.getMySessions()) {
            try {
                pi.abandonSession(s.getSessionId());
            } catch (SecurityException e) {
                // Ya no era nuestra
            }
        }
        File f = archivo(c);
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(f.length());
        int mutable = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            // Android escribe el resultado dentro
            mutable = PendingIntent.FLAG_MUTABLE;
        }
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream o = s.openWrite(APK, 0, f.length())) {
                copiar(in, o, f.length(), null);
                s.fsync(o);
            }
            if (soloSinUsar && enUso(c)) {
                s.abandon();
                return;
            }
            s.commit(PendingIntent.getBroadcast(c, 0, new Intent(c, Resultado.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | mutable).getIntentSender());
        }
    }

    /** A la vista, viendo el PC o recién dejada (quizá está copiando el PIN o la dirección). */
    private static boolean enUso(Context c) {
        ActivityManager.RunningAppProcessInfo i = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(i);
        return aviso != null || i.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
                || dejada != 0 && SystemClock.elapsedRealtime() - dejada < MS_SIN_USAR;
    }

    // --- Cuándo ---

    /** Deja puesta la revisión diaria. Repetirlo no hace nada. */
    static void programar(Context c) {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (BuildConfig.ACTUALIZABLE && j.getPendingJob(TAREA) == null) {
            j.schedule(new JobInfo.Builder(TAREA, new ComponentName(c, Tarea.class))
                    .setPeriodic(DIA)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .setBackoffCriteria(60 * 60 * 1000L, JobInfo.BACKOFF_POLICY_LINEAR)
                    .setPersisted(true)
                    .build());
        }
    }

    /** Con la app abierta y parada: por si el móvil retrasa la revisión diaria. No instala nada. */
    static void revisar(Context ctx, Runnable listo) {
        Context c = ctx.getApplicationContext();
        long hace = System.currentTimeMillis() - datos(c).getLong("mirado", 0);
        if (!BuildConfig.ACTUALIZABLE || hace >= 0 && hace < DIA / 2) {
            return;
        }
        new Thread(() -> {
            try {
                mirar(c);
                if (nueva(c) != null) {
                    listo.run();
                    if (!c.getSystemService(ConnectivityManager.class).isActiveNetworkMetered()) {
                        descargar(c, null);
                    }
                }
            } catch (IOException e) {
                // Sin red o sin GitHub: otra vez será
            }
        }, "actualizar").start();
    }

    /** La revisión diaria, con la app cerrada. */
    public static final class Tarea extends JobService {
        @Override
        public boolean onStartJob(JobParameters p) {
            new Thread(() -> {
                boolean otraVez = false;
                try {
                    mirar(this);
                    String v = nueva(this);
                    if (v != null) {
                        descargar(this, null);
                        // En Android 11 hay que confirmar siempre: se ofrece al abrir la app
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && permitido(this)
                                && !v.equals(datos(this).getString("aMano", null))) {
                            otraVez = enUso(this);
                            if (!otraVez) {
                                instalar(this, true);
                            }
                        }
                    }
                } catch (IOException | RuntimeException e) {
                    otraVez = true;
                }
                jobFinished(p, otraVez);
            }, "actualizar").start();
            return true;
        }

        @Override
        public boolean onStopJob(JobParameters p) {
            return true;
        }
    }

    /** Lo que responde Android a la instalación, y el primer aviso tras cambiar de versión. */
    public static final class Resultado extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
                archivo(c).delete();
                datos(c).edit().clear().apply();
                programar(c);
                return;
            }
            int estado = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            Consumer<String> a = aviso;
            if (estado == PackageInstaller.STATUS_SUCCESS) {
                return;
            }
            if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION && a != null) {
                Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirmar != null) {
                    c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
            }
            // Sola no se puede: no insistir con esta versión y dejarlo en el botón
            datos(c).edit().putString("aMano", nueva(c)).apply();
            if (a != null) {
                a.accept(estado == PackageInstaller.STATUS_FAILURE_ABORTED ? null
                        : estado == PackageInstaller.STATUS_FAILURE_STORAGE ? "No hay sitio en el móvil para actualizar Moni."
                        : "No se ha podido actualizar Moni. Puedes seguir usándola.");
            }
        }
    }
}
