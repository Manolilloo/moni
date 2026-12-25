package app.mipc;

import android.content.Context;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.widget.EditText;

/** Cuadro de texto que, cuando está vacío, borra en el PC en vez de no hacer nada. */
final class CampoTexto extends EditText {
    private final Runnable borrarFuera;

    CampoTexto(Context c, Runnable borrarFuera) {
        super(c);
        this.borrarFuera = borrarFuera;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo e) {
        InputConnection base = super.onCreateInputConnection(e);
        return base == null ? null : new InputConnectionWrapper(base, true) {
            @Override
            public boolean deleteSurroundingText(int antes, int despues) {
                if (antes > 0 && length() == 0) {
                    borrarFuera.run();
                    return true;
                }
                return super.deleteSurroundingText(antes, despues);
            }

            @Override
            public boolean sendKeyEvent(KeyEvent k) {
                if (k.getKeyCode() == KeyEvent.KEYCODE_DEL && length() == 0) {
                    if (k.getAction() == KeyEvent.ACTION_DOWN) {
                        borrarFuera.run();
                    }
                    return true;
                }
                return super.sendKeyEvent(k);
            }
        };
    }
}
