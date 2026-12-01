package com.raisecom.ncia.tester;

import org.omg.CosNotification.Property;
import org.omg.CosNotification.StructuredEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/**
 * Loads the legacy filterCondition.properties format:
 * MaxIP / MinIP / MaxSeverity / MinSeverity / NETypeID.n / AlarmID.n.m
 * Filtering is deliberately permissive: if a field cannot be found or parsed,
 * the event is accepted (never silently dropped because of a name mismatch).
 */
public final class FilterCondition {

    private final Properties p = new Properties();
    private final Set<String> netTypes = new HashSet<String>();
    private final Set<String> alarmIds = new HashSet<String>();
    private final long minIp;
    private final long maxIp;
    private final int minSev;
    private final int maxSev;
    private final boolean active;
    private String source = "none";

    private FilterCondition() {
        InputStream in = null;
        try {
            in = FilterCondition.class.getClassLoader()
                    .getResourceAsStream("config/filterCondition.properties");
            if (in != null) {
                source = "classpath:config/filterCondition.properties";
            }
            if (in == null) {
                File f = new File("config/filterCondition.properties");
                if (f.isFile()) {
                    in = new FileInputStream(f);
                    source = f.getPath();
                }
            }
            if (in != null) {
                p.load(new InputStreamReader(in, "UTF-8"));
            }
        } catch (Exception ignore) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignore) {
                }
            }
        }
        for (String k : p.stringPropertyNames()) {
            String v = p.getProperty(k, "").trim();
            if (v.length() == 0) {
                continue;
            }
            if (k.startsWith("NETypeID")) {
                netTypes.add(v);
            } else if (k.startsWith("AlarmID")) {
                alarmIds.add(v);
            }
        }
        this.minIp = ipToLong(p.getProperty("MinIP", "0.0.0.0"));
        this.maxIp = ipToLong(p.getProperty("MaxIP", "255.255.255.255"));
        this.minSev = parseInt(p.getProperty("MinSeverity", "0"), 0);
        this.maxSev = parseInt(p.getProperty("MaxSeverity", "5"), 5);
        this.active = p.stringPropertyNames().size() > 0;
    }

    public static FilterCondition load() {
        return new FilterCondition();
    }

    public boolean isActive() {
        return active;
    }

    public String source() {
        return source;
    }

    public boolean accept(StructuredEvent e) {
        if (!active || e == null) {
            return true;
        }
        String severity = find(e, "severity");
        if (severity != null) {
            int s = severityToInt(severity);
            if (s >= 0 && (s < minSev || s > maxSev)) {
                return false;
            }
        }
        String ip = find(e, "ip");
        if (ip != null) {
            long v = ipToLong(ip);
            if (v >= 0 && (v < minIp || v > maxIp)) {
                return false;
            }
        }
        if (!netTypes.isEmpty()) {
            String t = find(e, "netype");
            if (t != null && !netTypes.contains(t)) {
                return false;
            }
        }
        if (!alarmIds.isEmpty()) {
            String a = find(e, "alarmid");
            if (a != null && !alarmIds.contains(a)) {
                return false;
            }
        }
        return true;
    }

    private static String find(StructuredEvent e, String hint) {
        String s = scan(e.filterable_data, hint);
        if (s == null && e.header != null) {
            s = scan(e.header.variable_header, hint);
        }
        return s;
    }

    private static String scan(Property[] props, String hint) {
        if (props == null) {
            return null;
        }
        for (Property p : props) {
            if (p.name == null) {
                continue;
            }
            String n = p.name.toLowerCase();
            if (hint.equals("ip")) {
                if (!(n.contains("ip") || n.contains("address"))) {
                    continue;
                }
            } else if (!n.contains(hint)) {
                continue;
            }
            try {
                org.omg.CORBA.Any a = p.value;
                if (a.type().kind().value() == org.omg.CORBA.TCKind._tk_string) {
                    return a.extract_string();
                }
                if (a.type().kind().value() == org.omg.CORBA.TCKind._tk_wstring) {
                    return a.extract_wstring();
                }
                if (a.type().kind().value() == org.omg.CORBA.TCKind._tk_short) {
                    return String.valueOf(a.extract_short());
                }
                if (a.type().kind().value() == org.omg.CORBA.TCKind._tk_long) {
                    return String.valueOf(a.extract_long());
                }
            } catch (Exception ignore) {
            }
        }
        return null;
    }

    private static int severityToInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            String v = s.trim().toLowerCase();
            if (v.contains("critical")) return 5;
            if (v.contains("major")) return 4;
            if (v.contains("minor")) return 3;
            if (v.contains("warning")) return 2;
            if (v.contains("indeterminate")) return 1;
            if (v.contains("cleared")) return 0;
            return -1;
        }
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static long ipToLong(String s) {
        try {
            String[] a = s.trim().split("\\.");
            if (a.length != 4) {
                return -1;
            }
            long r = 0;
            for (String x : a) {
                int v = Integer.parseInt(x);
                if (v < 0 || v > 255) {
                    return -1;
                }
                r = (r << 8) | v;
            }
            return r;
        } catch (Exception e) {
            return -1;
        }
    }
}
