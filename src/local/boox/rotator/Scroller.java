package local.boox.rotator;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Path;
import android.graphics.Point;
import android.view.WindowManager;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Scrolls the app in front the way Onyx's navigation ball does (com.onyx.floatingbutton DefaultScrollProvider on
 * Android 11): a 60 ms flick down the middle of the screen over 15% of the height below the status bar, centred
 * on the middle of that area. Needs canPerformGestures (set in key_service.xml by build.sh). dispatchGesture is
 * API 24, and the build compiles against API 23, so it is called through reflection.
 */
final class Scroller {
    private static final int DISTANCE_PERCENT = 15, DURATION_MS = 60;

    /** down = show what is further down (the finger moves up). */
    static void scroll(AccessibilityService s, boolean down) {
        try {
            Point size = new Point();
            ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(size);
            int sb = 0, id = Resources.getSystem().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) sb = Resources.getSystem().getDimensionPixelSize(id);
            int h = size.y - sb, d = DISTANCE_PERCENT;
            int low = sb + h * ((100 - d) / 2 + d) / 100 - 5;   // same arithmetic as Onyx's FloatButtonUtils
            int high = sb + h * (100 - d) / 2 / 100 + 5;
            float x = size.x / 2f;
            Path p = new Path();
            p.moveTo(x, down ? low : high);
            p.lineTo(x, down ? high : low);

            Class<?> strokeC = Class.forName("android.accessibilityservice.GestureDescription$StrokeDescription");
            Constructor<?> strokeNew = strokeC.getConstructor(Path.class, long.class, long.class);
            Class<?> builderC = Class.forName("android.accessibilityservice.GestureDescription$Builder");
            Object b = builderC.newInstance();
            builderC.getMethod("addStroke", strokeC).invoke(b, strokeNew.newInstance(p, 0L, (long) DURATION_MS));
            Object gesture = builderC.getMethod("build").invoke(b);
            Method dispatch = AccessibilityService.class.getMethod("dispatchGesture",
                    Class.forName("android.accessibilityservice.GestureDescription"),
                    Class.forName("android.accessibilityservice.AccessibilityService$GestureResultCallback"),
                    android.os.Handler.class);
            dispatch.invoke(s, gesture, null, null);
        } catch (Exception e) {
            android.util.Log.w("Reverie", "scroll gesture failed", e);
        }
    }
}
