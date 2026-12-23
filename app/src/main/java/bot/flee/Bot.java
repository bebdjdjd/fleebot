package bot.flee;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;

public class Bot extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::look;
    private int w, h;

    @Override protected void onServiceConnected() { handler.postDelayed(tick, 1000); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy(); }

    private void again(int ms) { handler.postDelayed(tick, ms); }

    private void look() {
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult r) {
                Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
                r.getHardwareBuffer().close();
                act(bmp);
                bmp.recycle();
            }
            @Override public void onFailure(int code) { again(500); }
        });
    }

    private static boolean orange(int c) {
        return Color.red(c) > 220 && Color.green(c) > 100 && Color.green(c) < 160 && Color.blue(c) < 80;
    }

    private static boolean yellow(int c) {
        return Color.red(c) > 220 && Color.green(c) > 220 && Color.blue(c) < 110;
    }

    /** Finds the FIGHT/ACT/ITEM/MERCY row, then picks Flee (or Spare if Flee is missing). */
    private void act(Bitmap b) {
        w = b.getWidth();
        h = b.getHeight();
        if (w < h) { again(1000); return; }          // game is landscape

        int top = (int) (h * 0.89), bottom = (int) (h * 0.99);
        int left = w, right = 0;
        for (int y = top; y < bottom; y += 3)
            for (int x = 0; x < w; x += 3) {
                int c = b.getPixel(x, y);
                if (orange(c) || yellow(c)) { left = Math.min(left, x); right = Math.max(right, x); }
            }
        // The row spans 578 of the game's 480 pixel height.
        float expected = h * 578f / 480f;
        if (Math.abs((right - left) - expected) > expected * 0.08f) { again(500); return; }

        int[] oranges = new int[4], yellows = new int[4];
        for (int y = top; y < bottom; y += 3)
            for (int x = left; x <= right; x += 3) {
                int i = Math.min(3, (x - left) * 4 / (right - left + 1));
                int c = b.getPixel(x, y);
                if (orange(c)) oranges[i]++;
                if (yellow(c)) yellows[i]++;
            }
        for (int i = 0; i < 4; i++)
            if (oranges[i] + yellows[i] < 20) { again(500); return; }

        int selected = -1;
        for (int i = 0; i < 4; i++) if (yellows[i] > oranges[i]) selected = i;

        if (selected == 3) {                          // MERCY
            pressZ();
            handler.postDelayed(this::down, 400);
            handler.postDelayed(this::pressZ, 800);
            again(1600);
        } else if (selected >= 0) {
            right();
            again(500);
        } else {                                      // dialogue or enemy turn
            pressZ();
            again(700);
        }
    }

    // Positions measured on a 2340x1080 screenshot.
    private float sx(float x) { return x * w / 2340f; }
    private float sy(float y) { return y * h / 1080f; }

    private void gesture(float x1, float y1, float x2, float y2, int ms) {
        Path p = new Path();
        p.moveTo(sx(x1), sy(y1));
        if (x1 != x2 || y1 != y2) p.lineTo(sx(x2), sy(y2));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null);
    }

    private void pressZ() { gesture(1655, 878, 1655, 878, 80); }
    private void right() { gesture(498, 782, 660, 782, 150); }
    private void down()  { gesture(498, 782, 498, 945, 150); }
}
