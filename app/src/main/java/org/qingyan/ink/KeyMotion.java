// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

/** Visual and tactile timing only. Never used by touch or gesture recognition. */
final class KeyMotion {
    static final int IDLE_MS=600;
    static final int SHRINK=0, STILL=1, EXPAND=2;
    static boolean rapid(long previousDown,long now) {
        return previousDown>0 && now>=previousDown && now-previousDown<120;
    }
    static float scale(int style,boolean rapid,boolean nine) {
        if(style==EXPAND) return rapid ? 1.022f : 1.05f;
        // Wider nine-key caps need less scaling for similar edge travel.
        if(style==SHRINK) return 1f-(rapid ? .005f : .012f)*(nine ? .6f : 1f);
        return 1f;
    }
    static float pickRate(float best,float candidate) {
        return candidate>=89 && candidate<=120.5f && candidate>best ? candidate : best;
    }
}
