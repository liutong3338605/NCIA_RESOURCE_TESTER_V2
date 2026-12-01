package com.raisecom.ncia.tester;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;

/**
 * Fixed-charset stdout writer.
 *
 * The legacy tools print one fixed zh/en mixed format; there is no i18n switch.
 * Using an explicit charset (instead of the platform default) is what keeps the
 * text identical and readable on Chinese Windows and English Linux, and keeps
 * "run.bat -c > 1.txt" free of mojibake.
 */
public final class Out {

    private final PrintStream out;

    public Out(Config cfg) {
        String enc = cfg.get("outputEncoding", "AUTO");
        if (enc == null || enc.length() == 0 || "AUTO".equalsIgnoreCase(enc)) {
            boolean win = System.getProperty("os.name", "").toLowerCase().indexOf("win") >= 0;
            enc = win ? "GBK" : "UTF-8";
        }
        PrintStream ps;
        try {
            ps = new PrintStream(new FileOutputStream(FileDescriptor.out), true, enc);
        } catch (UnsupportedEncodingException e) {
            ps = System.out;
        }
        this.out = ps;
    }

    public void line(String s) {
        out.println(s);
    }

    public void print(String s) {
        out.print(s);
    }

    public void flush() {
        out.flush();
    }

    public PrintStream stream() {
        return out;
    }
}
