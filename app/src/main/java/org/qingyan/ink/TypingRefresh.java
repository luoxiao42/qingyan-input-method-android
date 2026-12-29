// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

/** IME-thread only. One window preference per typing burst, never a frame pump. */
final class TypingRefresh implements Runnable {
    private final QingyanService ime;
    private final Handler ui;
    private Window owner;
    private boolean tried;
    private float requested;
    private long until;

    TypingRefresh(QingyanService ime, Handler ui) {
        this.ime=ime;
        this.ui=ui;
    }

    void touch() {
        // No display queries or timer rescheduling on the fast path.
        if(until==0) ui.post(this);
        until=SystemClock.uptimeMillis()+KeyMotion.IDLE_MS;
    }

    @Override public void run() {
        long left=until-SystemClock.uptimeMillis();
        if(left<=0) { stop(); return; }
        if(!tried || owner!=null) {
            PowerManager power=ime.getSystemService(PowerManager.class);
            if(power==null || power.isPowerSaveMode()) {
                if(owner!=null) { stop(); return; }
            } else if(!tried) request();
            tried=true;
        }
        ui.postDelayed(this,left);
    }

    private void request() {
        Window window=ime.getWindow()==null ? null : ime.getWindow().getWindow();
        if(window==null || window.peekDecorView()==null) return;
        Display display=window.peekDecorView().getDisplay();
        WindowManager.LayoutParams params=window.getAttributes();
        if(display==null || params.preferredDisplayModeId!=0 || params.preferredRefreshRate!=0) {
            return;
        }
        Display.Mode current=display.getMode();
        float rate=0;
        for(Display.Mode mode:display.getSupportedModes()) {
            if(mode.getPhysicalWidth()==current.getPhysicalWidth() &&
               mode.getPhysicalHeight()==current.getPhysicalHeight())
                rate=KeyMotion.pickRate(rate,mode.getRefreshRate());
        }
        // Never lower a faster display or touch the window on 60 Hz panels.
        if(rate==0 || display.getRefreshRate()>rate+1) return;
        owner=window;
        requested=rate;
        params.preferredRefreshRate=rate;
        window.setAttributes(params);
    }

    void stop() {
        if(until==0) return;
        until=0;
        tried=false;
        ui.removeCallbacks(this);
        if(owner!=null) {
            Window window=owner;
            owner=null;
            WindowManager.LayoutParams params=window.getAttributes();
            if(params.preferredRefreshRate==requested) {
                params.preferredRefreshRate=0;
                window.setAttributes(params);
            }
        }
    }
}
