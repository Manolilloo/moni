package app.mipc;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;

import com.limelight.Game;
import com.limelight.binding.PlatformBinding;
import com.limelight.computers.IdentityManager;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.HostHttpResponseException;
import com.limelight.nvstream.http.LimelightCryptoProvider;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.nvstream.http.PairingManager;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.LinkedList;

/** Habla con Sunshine: comprueba, empareja y prepara la sesión. Todo fuera del hilo principal. */
final class Conector {
    /** Fallo con un mensaje que el usuario puede entender. */
    static final class Fallo extends Exception {
        final boolean reintentable;
        boolean pinCaducado;

        Fallo(String mensaje, boolean reintentable) {
            super(mensaje);
            this.reintentable = reintentable;
        }
    }

    interface Pin {
        void mostrar(String pin);
    }

    private final Context ctx;
    private final Ajustes ajustes;

    Conector(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.ajustes = new Ajustes(ctx);
    }

    static boolean hayVpn(Context ctx) {
        NetworkCapabilities c = red(ctx);
        return c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
    }

    private static NetworkCapabilities red(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        return cm.getNetworkCapabilities(cm.getActiveNetwork());
    }

    private static boolean datosMoviles(Context ctx) {
        NetworkCapabilities c = red(ctx);
        return c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                && !c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    /** @return la sesión lista para abrir */
    Intent preparar(Pin pin) throws Fallo {
        ComputerDetails.AddressTuple pc = Ajustes.leer(ajustes.direccion());
        if (pc == null) {
            throw new Fallo("Falta la dirección de tu PC, o no es válida.", false);
        }

        int ms = medir(pc);
        if (ms < 0 && red(ctx) != null && ajustes.certificado() == null) {
            // La primera vez lo normal es que falte algo: mejor decirlo ya que reintentar
            throw new Fallo("No encuentro tu ordenador. Comprueba que está encendido, que Tailscale está conectado"
                    + " en los dos y que el número es correcto.", false);
        }
        if (ms < 0) {
            throw new Fallo(red(ctx) == null
                    ? "Este móvil no tiene internet ahora mismo."
                    : hayVpn(ctx)
                    ? "Tu PC no responde. Comprueba que está encendido y conectado a internet."
                    : "No llego a tu PC. Parece que Tailscale está apagado en el móvil.", true);
        }

        try {
            String id = new IdentityManager(ctx).getUniqueId();
            LimelightCryptoProvider cripto = PlatformBinding.getCryptoProvider(ctx);
            X509Certificate cert = ajustes.certificado();
            NvHTTP http = new NvHTTP(pc, 0, id, cert, cripto);
            String info = http.getServerInfo(true);

            if (cert == null || http.getPairState(info) != PairingManager.PairState.PAIRED) {
                cert = emparejar(http, info, id, pin);
                http = new NvHTTP(pc, 0, id, cert, cripto);
                info = http.getServerInfo(true);
                if (http.getPairState(info) != PairingManager.PairState.PAIRED) {
                    throw new Fallo("Tu PC no ha aceptado el emparejado. Inténtalo otra vez.", false);
                }
            }

            ComputerDetails d = http.getComputerDetails(info);
            ajustes.nombre(d.name);
            NvApp escritorio = escritorio(http.getAppList());
            Calidad c = ajustes.calidad();
            if (c == null) {
                c = Calidad.automatica(datosMoviles(ctx), ms, Sesion.bajadas);
            }

            Intent i = new Intent(ctx, Game.class);
            i.putExtra(Game.EXTRA_HOST, pc.address);
            i.putExtra(Game.EXTRA_PORT, pc.port);
            i.putExtra(Game.EXTRA_HTTPS_PORT, d.httpsPort);
            i.putExtra(Game.EXTRA_APP_NAME, escritorio.getAppName());
            i.putExtra(Game.EXTRA_APP_ID, escritorio.getAppId());
            i.putExtra(Game.EXTRA_UNIQUEID, id);
            i.putExtra(Game.EXTRA_PC_UUID, d.uuid);
            i.putExtra(Game.EXTRA_PC_NAME, d.name);
            i.putExtra(Game.EXTRA_SERVER_CERT, cert.getEncoded());
            i.putExtra(Calidad.EXTRA, c.name());
            return i;
        } catch (Fallo f) {
            throw f;
        } catch (HostHttpResponseException e) {
            switch (e.getErrorCode()) {
                case 408:
                    Fallo f = new Fallo("El PIN ha caducado. Pulsa Conectar y te doy otro.", false);
                    f.pinCaducado = true;
                    throw f;
                case 409:
                case 503:
                    throw new Fallo("Tu PC ya está esperando otro PIN. Prueba en unos minutos.", false);
                default:
                    throw new Fallo("Tu PC ha rechazado la conexión: " + e.getErrorMessage()
                            + " (" + e.getErrorCode() + ").", false);
            }
        } catch (IOException e) {
            throw new Fallo("Se ha cortado la conexión con tu PC.", true);
        } catch (Exception e) {
            e.printStackTrace();
            throw new Fallo("Tu PC ha respondido algo inesperado (" + e.getClass().getSimpleName() + ").", false);
        }
    }

    private X509Certificate emparejar(NvHTTP http, String info, String id, Pin pin) throws Exception {
        http.startPairingAs(id, "Mi PC - " + Build.MODEL);
        String n = PairingManager.generatePinString();
        pin.mostrar(n);
        PairingManager pm = http.getPairingManager();
        switch (pm.pair(info, n)) {
            case PAIRED:
                X509Certificate c = pm.getPairedCert();
                if (c == null) {
                    throw new CertificateException("sin certificado");
                }
                ajustes.certificado(c);
                return c;
            case PIN_WRONG:
                throw new Fallo("El PIN no coincide. Inténtalo otra vez.", false);
            case ALREADY_IN_PROGRESS:
                throw new Fallo("Tu PC ya está esperando otro PIN. Espera un momento.", false);
            default:
                throw new Fallo("No se ha podido emparejar con tu PC.", false);
        }
    }

    private static NvApp escritorio(LinkedList<NvApp> apps) throws Fallo {
        for (NvApp a : apps) {
            if ("Desktop".equalsIgnoreCase(a.getAppName())) {
                return a;
            }
        }
        throw new Fallo("Sunshine no tiene la entrada «Desktop».", false);
    }

    /** Milisegundos hasta el PC (el mejor de tres intentos), o -1 si no responde. */
    static int medir(ComputerDetails.AddressTuple pc) {
        long mejor = -1;
        for (int i = 0; i < 3; i++) {
            try (Socket s = new Socket()) {
                long t = System.nanoTime();
                s.connect(new InetSocketAddress(pc.address, pc.port), 4000);
                t = (System.nanoTime() - t) / 1_000_000;
                mejor = mejor < 0 ? t : Math.min(mejor, t);
            } catch (IOException e) {
                if (mejor < 0 && i == 1) {
                    return -1;
                }
            }
        }
        return (int) mejor;
    }
}
