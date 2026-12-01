package com.test.notify;

import com.raisecom.ncia.tester.Main;

/**
 * Legacy main-class shim. Old deployment guides start
 * "java ... com.test.notify.ResourceTester" - keep it working, but route
 * everything to the unified V2 entry point.
 */
public final class ResourceTester {
    private ResourceTester() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }
}
