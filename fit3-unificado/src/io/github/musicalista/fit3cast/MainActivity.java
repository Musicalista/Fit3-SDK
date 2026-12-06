package io.github.musicalista.fit3cast;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class MainActivity extends Activity implements Probe.Listener {
    private static final int BLUETOOTH_PERMISSION = 1;
    private static final int EXPORT_RECEIVER = 2;
    private Probe probe;
    private TextView status;
    private TextView report;
    private Button connect;
    private Button run;
    private Button copy;
    private boolean connected;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        probe = new Probe(this, this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(22), dp(16), dp(16));
        scroll.addView(column);
        column.addView(text("Fit3 Cast", 27));
        column.addView(text("Open Cast Probe on your watch. Connect and test the Bluetooth link.", 15));
        status = text("Not connected.", 16);
        column.addView(status);
        connect = button("Connect", column);
        connect.setOnClickListener(view -> {
            if (connected || busy) {
                probe.disconnect();
            } else if (permissionsGranted()) {
                startConnection();
            } else {
                requestPermissions(permissions(), BLUETOOTH_PERMISSION);
            }
        });
        run = button("Run speed test", column);
        run.setOnClickListener(view -> {
            run.setEnabled(false);
            probe.test();
        });
        report = text("", 14);
        report.setTextIsSelectable(true);
        report.setTypeface(Typeface.MONOSPACE);
        report.setVisibility(android.view.View.GONE);
        column.addView(report);
        copy = button("Copy results", column);
        copy.setVisibility(android.view.View.GONE);
        copy.setOnClickListener(view -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("Fit3 Cast", report.getText()));
        });
        Button receiver = button("Save watch app (.f3x)", column);
        receiver.setOnClickListener(view -> {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_TITLE, "castprobe.f3x");
            startActivityForResult(intent, EXPORT_RECEIVER);
        });
        setContentView(scroll);
        update("Not connected.", false, false);
    }

    private void startConnection() {
        update("Starting Bluetooth scan…", false, true);
        probe.connect();
    }

    private String[] permissions() {
        return Build.VERSION.SDK_INT >= 31
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean permissionsGranted() {
        for (String permission : permissions()) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code != BLUETOOTH_PERMISSION) return;
        if (permissionsGranted()) startConnection();
        else update("Allow Bluetooth and precise location to find the watch.", false, false);
    }

    @Override protected void onActivityResult(int code, int result, Intent intent) {
        super.onActivityResult(code, result, intent);
        if (code != EXPORT_RECEIVER || result != RESULT_OK || intent == null || intent.getData() == null) return;
        try (InputStream input = getAssets().open("castprobe.f3x");
                OutputStream output = getContentResolver().openOutputStream(intent.getData(), "wt")) {
            if (output == null) throw new IOException("Document is not writable");
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            Toast.makeText(this, "Saved. Install castprobe.f3x from the Apps tab.", Toast.LENGTH_LONG).show();
        } catch (IOException | SecurityException e) {
            Toast.makeText(this, "Could not save the watch app.", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void state(String message, boolean connected, boolean busy) {
        runOnUiThread(() -> {
            if (!isDestroyed()) update(message, connected, busy);
        });
    }

    @Override public void result(String text) {
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            report.setText(text);
            report.setVisibility(android.view.View.VISIBLE);
            copy.setVisibility(android.view.View.VISIBLE);
        });
    }

    private void update(String message, boolean isConnected, boolean isBusy) {
        connected = isConnected;
        busy = isBusy;
        status.setText(message);
        connect.setText(isBusy ? "Cancel" : isConnected ? "Disconnect" : "Connect");
        run.setEnabled(isConnected && !isBusy);
    }

    @Override protected void onDestroy() {
        probe.close();
        super.onDestroy();
    }

    private TextView text(String label, int size) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setPadding(0, dp(7), 0, dp(7));
        return view;
    }

    private Button button(String label, LinearLayout parent) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        parent.addView(button, params);
        return button;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
