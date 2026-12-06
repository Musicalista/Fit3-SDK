package io.github.musicalista.fit3mapas;

import android.app.Activity;
import android.widget.Button;
import android.widget.TextView;

// Compilation signatures. The original APK supplies the implementation.
public class MainActivity extends Activity {
    TextView area;
    double[] bbox;
    volatile boolean busy;
    Button btnSave;

    void setArea(double south, double west, double north, double east, String name) {
        throw new UnsupportedOperationException();
    }

    void doBuild() {
        throw new UnsupportedOperationException();
    }
}
