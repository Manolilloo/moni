package app.mipc;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import com.limelight.BuildConfig;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvHTTP;

import java.io.ByteArrayInputStream;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

/** Lo único que la app guarda: dirección del PC, su certificado y tus preferencias. */
public final class Ajustes {
    private final SharedPreferences p;

    public Ajustes(Context c) {
        p = c.getSharedPreferences("mipc", Context.MODE_PRIVATE);
    }

    public String direccion() {
        return p.getString("direccion", BuildConfig.MIPC_PC);
    }

    /** Cambiar de PC invalida el emparejado anterior. */
    public void direccion(String d) {
        if (!d.equals(direccion())) {
            p.edit().putString("direccion", d).remove("certificado").remove("nombre").apply();
        }
    }

    /** Acepta "host" o "host:puerto". Devuelve null si no es válida. */
    public static ComputerDetails.AddressTuple leer(String d) {
        d = d == null ? "" : d.trim();
        String host = d;
        int puerto = NvHTTP.DEFAULT_HTTP_PORT;
        int i = d.lastIndexOf(':');
        if (i >= 0 && d.indexOf(':') == i) {
            host = d.substring(0, i);
            try {
                puerto = Integer.parseInt(d.substring(i + 1));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (host.isEmpty() || host.contains(" ") || host.contains("/") || puerto < 1 || puerto > 65535) {
            return null;
        }
        return new ComputerDetails.AddressTuple(host, puerto);
    }

    public X509Certificate certificado() {
        String s = p.getString("certificado", null);
        if (s == null) {
            return null;
        }
        try {
            return (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(Base64.decode(s, Base64.DEFAULT)));
        } catch (CertificateException | IllegalArgumentException e) {
            return null;
        }
    }

    public void certificado(X509Certificate c) throws CertificateException {
        p.edit().putString("certificado", Base64.encodeToString(c.getEncoded(), Base64.NO_WRAP)).apply();
    }

    public String nombre() {
        return p.getString("nombre", "Mi PC");
    }

    /** Windows da el nombre en mayúsculas; se lee mejor en normal. */
    public void nombre(String n) {
        if (n != null && !n.isEmpty()) {
            p.edit().putString("nombre", n.equals(n.toUpperCase()) ? n.charAt(0) + n.substring(1).toLowerCase() : n).apply();
        }
    }

    /** Por dónde va la guía del principio: ir a instalar Tailscale no debe hacer empezar de nuevo. */
    public int paso() {
        return p.getInt("paso", 0);
    }

    public void paso(int n) {
        p.edit().putInt("paso", n).apply();
    }

    /** null = automática. */
    public Calidad calidad() {
        return Calidad.porNombre(p.getString("calidad", null), null);
    }

    public void calidad(Calidad c) {
        p.edit().putString("calidad", c == null ? null : c.name()).apply();
    }

    /** false = tocar donde se quiere hacer clic; true = mover el ratón como en un portátil. */
    public boolean raton() {
        return p.getBoolean("raton", false);
    }

    public void raton(boolean r) {
        p.edit().putBoolean("raton", r).apply();
    }
}
