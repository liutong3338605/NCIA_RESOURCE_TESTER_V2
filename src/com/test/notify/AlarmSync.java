package com.test.notify;

import com.raisecom.ncia.tester.Main;

/** Legacy main-class shim for alarm synchronisation (-status 0|1 [-me neId]). */
public final class AlarmSync {
    private AlarmSync() {
    }

    public static void main(String[] args) {
        if (args == null || args.length == 0) {
            Main.main(new String[]{"-s", "0"});
        } else {
            Main.main(args);
        }
    }
}
