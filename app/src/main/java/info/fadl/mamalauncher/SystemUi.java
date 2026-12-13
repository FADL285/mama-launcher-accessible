package info.fadl.mamalauncher;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/**
 * Platform behavior that changes with the target SDK, kept in one place.
 *
 * <p>Back: with {@code android:enableOnBackInvokedCallback="true"} (and by default
 * from target SDK 36), Android 13+ no longer calls {@code onBackPressed()} for the
 * system Back gesture or key. A screen that must change what Back does registers
 * an {@link OnBackInvokedCallback} instead; older Android keeps using
 * {@code onBackPressed()}, which the same screens still override.
 *
 * <p>Edge-to-edge: from target SDK 35, Android 15 draws every window behind the
 * status and navigation bars. The content root is padded by the bar insets so
 * large tiles and Back buttons never sit under a bar.
 */
final class SystemUi {
    /** Build.VERSION_CODES.TIRAMISU. */
    static final int BACK_CALLBACK_SDK = 33;
    /** Build.VERSION_CODES.VANILLA_ICE_CREAM (not in the compile SDK yet). */
    static final int EDGE_TO_EDGE_SDK = 35;

    private SystemUi() {}

    /** Registers (intercept=true) or removes the screen's own Back handling.
     *  Returns the token to pass back on the next call. */
    static Object interceptBack(Activity activity, Object token, boolean intercept, Runnable onBack) {
        if (Build.VERSION.SDK_INT < BACK_CALLBACK_SDK) return null;
        return Api33.interceptBack(activity, token, intercept, onBack);
    }

    /** Pads the content root by the system bar and cutout insets on Android 15+. */
    static void keepContentClearOfBars(Activity activity) {
        if (Build.VERSION.SDK_INT < EDGE_TO_EDGE_SDK) return;
        View content = activity.findViewById(android.R.id.content);
        if (content != null) Api30.padForBars(content);
    }

    @android.annotation.TargetApi(BACK_CALLBACK_SDK)
    private static final class Api33 {
        static Object interceptBack(Activity activity, Object token, boolean intercept, Runnable onBack) {
            OnBackInvokedDispatcher dispatcher = activity.getOnBackInvokedDispatcher();
            if (intercept) {
                if (token != null) return token;
                OnBackInvokedCallback callback = onBack::run;
                dispatcher.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
                return callback;
            }
            if (token != null) dispatcher.unregisterOnBackInvokedCallback((OnBackInvokedCallback) token);
            return null;
        }
    }

    @android.annotation.TargetApi(30)
    private static final class Api30 {
        static void padForBars(View content) {
            final int left = content.getPaddingLeft();
            final int top = content.getPaddingTop();
            final int right = content.getPaddingRight();
            final int bottom = content.getPaddingBottom();
            content.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
                return insets;
            });
            content.requestApplyInsets();
        }
    }
}
