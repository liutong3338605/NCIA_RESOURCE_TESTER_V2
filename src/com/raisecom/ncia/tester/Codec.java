package com.raisecom.ncia.tester;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Explicit conversion of CORBA strings. The legacy tool used
 * new String(s.getBytes("iso8859-1")) which silently depended on the
 * platform default charset and broke on Linux / English Windows.
 * This class never uses the platform default charset.
 */
public final class Codec {

    public static final String AUTO = "AUTO";

    private final String mode;

    public Codec(String mode) {
        this.mode = (mode == null || mode.length() == 0) ? AUTO : mode.toUpperCase();
    }

    public String mode() {
        return mode;
    }

    public String decode(String s) {
        if (s == null || s.length() == 0) {
            return "";
        }
        boolean highByte = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c > 0xFF) {
                return s; // already proper Unicode, do not touch
            }
            if (c > 0x7F) {
                highByte = true;
            }
        }
        if (!highByte || "RAW".equals(mode) || "NONE".equals(mode)) {
            return s;
        }

        byte[] b = s.getBytes(StandardCharsets.ISO_8859_1);
        if ("GBK".equals(mode) || "GB18030".equals(mode)) {
            return new String(b, Charset.forName("GBK"));
        }
        if ("UTF8".equals(mode) || "UTF-8".equals(mode)) {
            return new String(b, StandardCharsets.UTF_8);
        }

        // AUTO: pick the encoding that decodes without malformed input
        String gbk = tryDecode(b, "GBK");
        if (gbk != null) {
            return gbk;
        }
        String utf8 = tryDecode(b, "UTF-8");
        if (utf8 != null) {
            return utf8;
        }
        return new String(b, Charset.forName("GBK"));
    }

    private static String tryDecode(byte[] b, String charsetName) {
        try {
            CharsetDecoder d = Charset.forName(charsetName).newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            CharBuffer cb = d.decode(ByteBuffer.wrap(b));
            String r = cb.toString();
            if (r.indexOf('\uFFFD') >= 0) {
                return null;
            }
            return r;
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    public static String safe(String s) {
        return s == null ? "" : s;
    }
}
