package com.test.notify;

import com.raisecom.ncia.tester.Main;

/** Legacy main-class shim used by the old "alarm test tool" run.bat. */
public final class TestNotifyChannel {
    private TestNotifyChannel() {
    }

    public static void main(String[] args) {
        Main.main(join(new String[]{"-a"}, args));
    }

    private static String[] join(String[] a, String[] b) {
        if (b == null || b.length == 0) {
            return a;
        }
        String[] r = new String[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }
}
