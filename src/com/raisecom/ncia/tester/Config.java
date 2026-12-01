package com.raisecom.ncia.tester;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Configuration loader. Keeps 100% compatibility with the legacy 5 keys:
 * nameService / userName / passWord / EMS / ManagedElement.
 * All new keys are optional and have defaults.
 */
public final class Config {

    private final Properties props = new Properties();
    private final Map<String, String> overrides = new HashMap<String, String>();
    private String source = "defaults";

    private Config() {
    }

    public static Config load() {
        Config c = new Config();
        InputStream in = null;
        try {
            String ext = System.getProperty("ncia.config");
            if (ext != null && ext.length() > 0 && new File(ext).isFile()) {
                in = new FileInputStream(ext);
                c.source = ext;
            }
            if (in == null) {
                in = Config.class.getClassLoader().getResourceAsStream("config/config.properties");
                if (in != null) {
                    c.source = "classpath:config/config.properties";
                }
            }
            if (in == null) {
                File f = new File("config/config.properties");
                if (f.isFile()) {
                    in = new FileInputStream(f);
                    c.source = f.getPath();
                }
            }
            if (in != null) {
                c.props.load(new InputStreamReader(in, "UTF-8"));
            }
        } catch (Exception e) {
            System.err.println("[WARN] config load failed: " + e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignore) {
                }
            }
        }
        return c;
    }

    /** Command-line override wins over system property, which wins over the file. */
    public void put(String k, String v) {
        if (v != null) {
            overrides.put(k, v);
        }
    }

    public String get(String k, String def) {
        String v = overrides.get(k);
        if (v == null) {
            v = System.getProperty("ncia." + k);
        }
        if (v == null) {
            v = System.getProperty(k);
        }
        if (v == null) {
            v = props.getProperty(k);
        }
        if (v == null) {
            v = def;
        }
        return v == null ? null : v.trim();
    }

    public int getInt(String k, int def) {
        try {
            return Integer.parseInt(get(k, String.valueOf(def)));
        } catch (Exception e) {
            return def;
        }
    }

    public boolean has(String k) {
        String v = get(k, null);
        return v != null && v.length() > 0;
    }

    public String source() {
        return source;
    }

    // ---------------- legacy keys ----------------
    public String nameService() {
        return get("nameService", "");
    }

    public String user() {
        return get("userName", "administrator");
    }

    public String password() {
        return get("passWord", "ncia");
    }

    public String ems() {
        return get("EMS", "Raisecom/NNM");
    }

    public String managedElement() {
        return get("ManagedElement", "");
    }

    public String ptp() {
        return get("PTP", "");
    }

    public String nmsType() {
        return get("nmsType", "auto");
    }

    public String stringEncoding() {
        return get("stringEncoding", "AUTO");
    }
}
