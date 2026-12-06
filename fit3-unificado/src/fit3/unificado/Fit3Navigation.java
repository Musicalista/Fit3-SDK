package fit3.unificado;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import io.github.musicalista.fit3mapas.MapScreen;

final class Fit3Navigation {
    private static final String[] SCREENS = {
        MapScreen.class.getName(),
        "io.github.musicalista.fit3cast.MainActivity",
        "io.github.musicalista.fit3flash.MainActivity",
        "org.fit3.manager.MainActivity"
    };
    private static final String[] LABELS = {"MAPAS", "CAST", "FLASH", "APPS"};
    private static final String[] DESCRIPTIONS = {
        "Mapas offline", "Diagnóstico Bluetooth", "Atualização de firmware", "Aplicativos do relógio"
    };

    static int screen(Activity activity) {
        String name = activity.getClass().getName();
        for (int i = 0; i < SCREENS.length; i++) {
            if (SCREENS[i].equals(name)) return i;
        }
        return -1;
    }

    static LinearLayout bar(Activity activity, int current, Typeface pixel) {
        LinearLayout bar = new LinearLayout(activity);
        bar.setBackgroundColor(android.graphics.Color.BLACK);
        int gap = Fit3Style.dp(activity, 3);
        bar.setPadding(0, gap * 2, 0, gap);
        for (int index = 0; index < LABELS.length; index++) {
            final int target = index;
            boolean selected = target == current;
            Button tab = new Button(activity);
            tab.setText(LABELS[target]);
            tab.setAllCaps(false);
            tab.setTypeface(pixel);
            tab.setTextSize(13);
            tab.setTextColor(android.graphics.Color.WHITE);
            tab.setContentDescription(DESCRIPTIONS[target]);
            tab.setSelected(selected);
            tab.setPadding(0, 0, 0, 0);
            tab.setMinWidth(0);
            tab.setMinimumWidth(0);
            tab.setBackground(Fit3Style.tap(activity, selected ? Fit3Style.PURPLE : Fit3Style.PANEL, 16));
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, Fit3Style.dp(activity, 48), 1);
            cell.setMargins(gap, 0, gap, 0);
            bar.addView(tab, cell);
            if (!selected) {
                tab.setOnClickListener(view -> activity.startActivity(new Intent()
                        .setClassName(activity, SCREENS[target])
                        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)));
            }
        }
        return bar;
    }

    private Fit3Navigation() {}
}
