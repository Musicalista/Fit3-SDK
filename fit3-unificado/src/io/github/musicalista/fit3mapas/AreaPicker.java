package io.github.musicalista.fit3mapas;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONException;

public final class AreaPicker extends Activity {
    static final String BOUNDS = "fit3.area.bounds";
    static final String VIEWPORT = "fit3.area.viewport";
    private static final String ORIGIN = "https://fit3.local";
    private static final String MAP_URL = ORIGIN + "/index.html";
    private static final String COPYRIGHT = "https://www.openstreetmap.org/copyright";

    private WebView web;

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(Color.BLACK);
        setContentView(content);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setUserAgentString(web.getSettings().getUserAgentString() + " Fit3Unificado/1.4");
        web.setWebViewClient(new MapClient());
        content.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        Button save = new Button(this);
        save.setAllCaps(false);
        save.setText("Save offline map");
        save.setOnClickListener(view -> web.evaluateJavascript(
                "window.fit3 ? window.fit3.selection() : null", this::returnArea));
        content.addView(save, new LinearLayout.LayoutParams(-1, -2));
        web.loadUrl(MAP_URL);
    }

    private void returnArea(String result) {
        try {
            JSONArray coordinates = new JSONArray(result);
            double[] bounds = new double[4];
            for (int i = 0; i < bounds.length; i++) bounds[i] = coordinates.getDouble(i);
            if (!valid(bounds)) throw new JSONException("Invalid map bounds");
            setResult(RESULT_OK, new Intent().putExtra(BOUNDS, bounds));
            finish();
        } catch (JSONException e) {
            Toast.makeText(this, "Draw an area on the map first.", Toast.LENGTH_SHORT).show();
        }
    }

    static boolean valid(double[] b) {
        return b != null && b.length == 4 && b[0] >= -85 && b[2] <= 85
                && b[1] >= -180 && b[3] <= 180 && b[2] > b[0] && b[3] > b[1];
    }

    @Override protected void onDestroy() {
        ((LinearLayout) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }

    private final class MapClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            String url = request.getUrl().toString();
            if (COPYRIGHT.equals(url) && request.isForMainFrame()) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(COPYRIGHT)));
                } catch (ActivityNotFoundException ignored) {
                    // The attribution remains visible on the map.
                }
            }
            return !MAP_URL.equals(url);
        }

        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (!"fit3.local".equals(url.getHost())) return null;
            String path = url.getPath();
            if (path == null || !path.matches("/(index\\.html|area\\.(css|js)|leaflet\\.(css|js))")) return null;
            String mime = path.endsWith(".html") ? "text/html"
                    : path.endsWith(".css") ? "text/css" : "application/javascript";
            try {
                return new WebResourceResponse(mime, "UTF-8", getAssets().open("area" + path));
            } catch (IOException e) {
                return null;
            }
        }

        @Override public void onPageFinished(WebView view, String url) {
            if (!MAP_URL.equals(url)) return;
            double[] bounds = getIntent().getDoubleArrayExtra(BOUNDS);
            boolean selected = valid(bounds);
            if (!selected) bounds = getIntent().getDoubleArrayExtra(VIEWPORT);
            if (!valid(bounds)) return;
            JSONArray coordinates = new JSONArray();
            for (double number : bounds) {
                try {
                    coordinates.put(number);
                } catch (JSONException e) {
                    return;
                }
            }
            web.evaluateJavascript("window.fit3.focus(" + coordinates + "," + selected + ")", null);
        }
    }
}
