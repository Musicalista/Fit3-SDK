package fit3.unificado;

import android.app.Activity;
import android.app.Application;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

public final class Fit3Application extends Application implements Application.ActivityLifecycleCallbacks {
    private Typeface pixel;

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    Typeface pixel() {
        if (pixel == null) pixel = Typeface.createFromAsset(getAssets(), "Silkscreen-Regular.ttf");
        return pixel;
    }

    @Override public void onActivityStarted(Activity activity) {
        int screen = Fit3Navigation.screen(activity);
        if (screen < 0) return;

        FrameLayout content = activity.findViewById(android.R.id.content);
        if (content.getChildCount() != 1 || content.getChildAt(0) instanceof ModuleLayout) return;

        styleSystemBars(activity.getWindow());

        View module = content.getChildAt(0);
        content.removeViewAt(0);
        ModuleLayout layout = new ModuleLayout(activity);
        layout.addView(module, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout navigation = Fit3Navigation.bar(activity, screen, pixel());
        layout.addView(navigation);
        content.addView(layout, new FrameLayout.LayoutParams(-1, -1));
        layout.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                navigation.setVisibility(insets.isVisible(android.view.WindowInsets.Type.ime())
                        ? View.GONE : View.VISIBLE);
            }
            return insets;
        });

        Fit3Style style = new Fit3Style(pixel());
        style.apply(module);
        layout.getViewTreeObserver().addOnPreDrawListener(() -> {
            style.apply(module);
            return true;
        });
    }

    @SuppressWarnings("deprecation")
    private void styleSystemBars(Window window) {
        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            View decor = window.getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                    & ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}

    private static final class ModuleLayout extends LinearLayout {
        ModuleLayout(Activity activity) {
            super(activity);
            setOrientation(VERTICAL);
            setBackgroundColor(Color.BLACK);
        }
    }
}
