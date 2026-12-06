package io.github.musicalista.fit3mapas;

import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

public final class MapScreen extends MainActivity {
    private static final int PICK_AREA = 70;
    private boolean saveWhenReady;

    @Override protected void onCreate(Bundle savedState) {
        L.PT = false;
        super.onCreate(savedState);

        LinearLayout section = (LinearLayout) area.getParent();
        Button draw = new Button(this);
        draw.setAllCaps(false);
        draw.setText("Draw area on map");
        draw.setOnClickListener(view -> openPicker());
        section.addView(draw, 1, new LinearLayout.LayoutParams(-1, -2));
        section.getViewTreeObserver().addOnPreDrawListener(() -> {
            if (saveWhenReady && !busy && hasWindowFocus()) {
                saveWhenReady = false;
                if (btnSave.getVisibility() == View.VISIBLE) btnSave.performClick();
            }
            return true;
        });
    }

    private void openPicker() {
        if (busy) {
            Toast.makeText(this, "Wait for the current operation to finish.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, AreaPicker.class);
        if (AreaPicker.valid(bbox)) {
            intent.putExtra(AreaPicker.BOUNDS, bbox);
        } else {
            intent.putExtra(AreaPicker.VIEWPORT, nearbyViewport());
        }
        startActivityForResult(intent, PICK_AREA);
    }

    private double[] nearbyViewport() {
        LocationManager manager = getSystemService(LocationManager.class);
        if (manager == null) return null;
        Location recent = null;
        for (String provider : manager.getProviders(true)) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (recent == null || candidate.getTime() > recent.getTime())) {
                    recent = candidate;
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // This provider is unavailable to the app.
            }
        }
        if (recent == null) return null;
        double lat = recent.getLatitude();
        double lon = recent.getLongitude();
        return new double[]{Math.max(-85, lat - 0.02), Math.max(-180, lon - 0.02),
                Math.min(85, lat + 0.02), Math.min(180, lon + 0.02)};
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != PICK_AREA || result != RESULT_OK || data == null) return;
        double[] bounds = data.getDoubleArrayExtra(AreaPicker.BOUNDS);
        if (busy || !AreaPicker.valid(bounds)) return;

        setArea(bounds[0], bounds[1], bounds[2], bounds[3], "Selected area");
        saveWhenReady = true;
        doBuild();
    }
}
