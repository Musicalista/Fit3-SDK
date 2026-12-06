package fit3.unificado;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

final class Fit3Style {
    static final int PANEL = 0xff202421;
    static final int PURPLE = 0xff5953f0;
    static final int MUTED = 0xffbfc3bf;
    static final int AMBER = 0xffffa600;
    static final int RED = 0xffff777f;

    private static final int APPS_CARD = -14935490;
    private static final int APPS_ACCENT = -12895246;
    private static final int APPS_DANGER = -3657680;

    private final Typeface pixel;
    private final Set<View> themed = Collections.newSetFromMap(new WeakHashMap<>());

    Fit3Style(Typeface pixel) {
        this.pixel = pixel;
    }

    void apply(View view) {
        if (themed.add(view)) styleView(view);
        if (view instanceof TextView && !(view instanceof Button) && !(view instanceof EditText)) {
            TextView text = (TextView) view;
            int original = text.getCurrentTextColor();
            int color = textColor(original);
            if (color != original) text.setTextColor(color);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) apply(group.getChildAt(i));
        }
    }

    private void styleView(View view) {
        Context context = view.getContext();
        Drawable background = view.getBackground();
        if (view instanceof Button) {
            Button button = (Button) view;
            int foreground = button.getTextColors().getDefaultColor();
            int fill = foreground == Color.WHITE || foreground == -15852501 ? PURPLE : PANEL;
            button.setTypeface(pixel);
            button.setTextSize(13);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setSingleLine(false);
            button.setTextColor(new ColorStateList(
                    new int[][] {new int[] {-android.R.attr.state_enabled}, new int[0]},
                    new int[] {0xff9b9e9b, Color.WHITE}));
            RippleDrawable control = tap(context, fill, 16);
            GradientDrawable shape = (GradientDrawable) control.getDrawable(0);
            shape.setColor(new ColorStateList(
                    new int[][] {new int[] {-android.R.attr.state_enabled}, new int[0]},
                    new int[] {PANEL, fill}));
            setBackground(view, control);
        } else if (view instanceof EditText) {
            EditText input = (EditText) view;
            input.setTextColor(Color.WHITE);
            input.setHintTextColor(MUTED);
            setBackground(view, surface(context, PANEL, 16));
        } else if (view instanceof TextView) {
            TextView text = (TextView) view;
            float headingSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20,
                    context.getResources().getDisplayMetrics());
            if (text.getTextSize() >= headingSize) {
                text.setTypeface(pixel);
            }
            if (background instanceof GradientDrawable) {
                ColorStateList colors = ((GradientDrawable) background).getColor();
                int original = colors != null ? colors.getDefaultColor() : Color.TRANSPARENT;
                int fill = original == APPS_ACCENT ? PURPLE : original == APPS_DANGER ? 0xffa22f39 : PANEL;
                if (text.isClickable()) {
                    text.setTypeface(pixel);
                    text.setTextSize(13);
                    setBackground(view, tap(context, fill, 16));
                } else {
                    setBackground(view, surface(context, fill, 16));
                }
            }
        } else if (view instanceof ViewGroup && background instanceof GradientDrawable) {
            ColorStateList colors = ((GradientDrawable) background).getColor();
            if (colors != null && colors.getDefaultColor() == APPS_CARD) {
                setBackground(view, surface(context, PANEL, 16));
            }
        } else if (view instanceof ProgressBar) {
            ((ProgressBar) view).setProgressTintList(ColorStateList.valueOf(PURPLE));
            ((ProgressBar) view).setIndeterminateTintList(ColorStateList.valueOf(PURPLE));
        } else if (background instanceof ColorDrawable) {
            int color = ((ColorDrawable) background).getColor();
            if (color == -1511708 || color == -1775381 || color == -15852501) {
                view.setBackgroundColor(Color.BLACK);
            } else if (color == -14998741) {
                view.setBackgroundColor(PANEL);
            }
        }
        switch (view.getClass().getName()) {
            case "io.github.musicalista.fit3mapas.Ui$Contours":
                view.setVisibility(View.INVISIBLE);
                break;
            case "io.github.musicalista.fit3mapas.Ui$Step":
                view.setWillNotDraw(true);
                view.setPadding(0, view.getPaddingTop(), 0, view.getPaddingBottom());
                break;
            case "io.github.musicalista.fit3flash.Ui$Step":
                ((ViewGroup) view).getChildAt(0).setVisibility(View.GONE);
                View body = ((ViewGroup) view).getChildAt(1);
                android.widget.LinearLayout.LayoutParams params =
                        (android.widget.LinearLayout.LayoutParams) body.getLayoutParams();
                params.leftMargin = 0;
                body.setLayoutParams(params);
                break;
            default:
                break;
        }
    }

    private int textColor(int color) {
        switch (color) {
            case -14800862: // Maps ink
            case -14998741: // Flash ink
            case -1642761: // Cast ink
                return Color.WHITE;
            case -9536654:
            case -10786958:
            case -7494984:
            case -4668984:
            case -5719872: // Apps muted
                return MUTED;
            case -13668699: // Maps accent
                return 0xffb2afff;
            case -5036514:
            case APPS_DANGER:
                return RED;
            case -870651:
                return AMBER;
            case -14452662:
            case -12660882: // Apps success
                return 0xff8ce4aa;
            default:
                return color;
        }
    }

    private static void setBackground(View view, Drawable drawable) {
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        view.setBackground(drawable);
        view.setPadding(left, top, right, bottom);
    }

    static int dp(Context context, int size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable surface(Context context, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radius));
        return shape;
    }

    static RippleDrawable tap(Context context, int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x45ffffff),
                surface(context, color, radius), null);
    }
}
