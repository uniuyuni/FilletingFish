package com.respoi.app;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import java.util.function.Consumer;

class InboxWindowActivity extends Activity {
    private final Consumer<Boolean> blurListener = this::updateWindowBackground;
    private boolean opaqueWindowBackground;

    @Override
    protected void onStart() {
        super.onStart();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            WindowManager windowManager = getWindowManager();
            updateWindowBackground(windowManager.isCrossWindowBlurEnabled());
            windowManager.addCrossWindowBlurEnabledListener(getMainExecutor(), blurListener);
        }
    }

    @Override
    protected void onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getWindowManager().removeCrossWindowBlurEnabledListener(blurListener);
        }
        super.onStop();
    }

    String backgroundBlurStatus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "Android 12 以降で利用可能";
        return getWindowManager().isCrossWindowBlurEnabled()
                ? "システムで有効" : "システムで無効（単色背景）";
    }

    void setOpaqueWindowBackground(boolean opaque) {
        if (opaqueWindowBackground == opaque) return;
        opaqueWindowBackground = opaque;
        updateWindowBackground(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && getWindowManager().isCrossWindowBlurEnabled());
    }

    private void updateWindowBackground(boolean blurEnabled) {
        Window window = getWindow();
        int surface = getColor(R.color.inbox_window_surface);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !blurEnabled || opaqueWindowBackground) {
            window.setBackgroundDrawable(new ColorDrawable(surface));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            }
            return;
        }

        ColorDrawable tint = new ColorDrawable(surface);
        tint.setAlpha(13);
        window.setBackgroundDrawable(tint);
        WindowManager.LayoutParams attributes = window.getAttributes();
        attributes.setBlurBehindRadius(Math.round(28 * getResources().getDisplayMetrics().density));
        window.setAttributes(attributes);
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
    }
}
