package com.adastra.dyson.client;

import com.adastra.dyson.world.DysonRingData;

/** Client-side copy of the Dyson ring progress, used by the solar station and overworld sky renderers. */
public final class ClientDysonRingState {
    private static volatile int[] frames = new int[DysonRingData.STAGES];
    private static volatile int[] sails = new int[DysonRingData.STAGES];
    private static volatile int completeMask;
    private static volatile boolean synced;

    private ClientDysonRingState() {
    }

    public static void update(int[] newFrames, int[] newSails, int mask) {
        int[] f = new int[DysonRingData.STAGES];
        int[] s = new int[DysonRingData.STAGES];
        for (int i = 0; i < DysonRingData.STAGES; i++) {
            f[i] = i < newFrames.length ? newFrames[i] : 0;
            s[i] = i < newSails.length ? newSails[i] : 0;
        }
        frames = f;
        sails = s;
        completeMask = mask;
        synced = true;
    }

    public static void clear() {
        frames = new int[DysonRingData.STAGES];
        sails = new int[DysonRingData.STAGES];
        completeMask = 0;
        synced = false;
    }

    public static boolean synced() {
        return synced;
    }

    public static int frames(int ring) {
        return frames[ring];
    }

    public static int sails(int ring) {
        return sails[ring];
    }

    public static boolean complete(int ring) {
        return (completeMask & (1 << ring)) != 0;
    }

    public static boolean anyProgress() {
        if (!synced) {
            return false;
        }
        for (int i = 0; i < DysonRingData.STAGES; i++) {
            if (frames[i] > 0 || sails[i] > 0 || complete(i)) {
                return true;
            }
        }
        return false;
    }
}
