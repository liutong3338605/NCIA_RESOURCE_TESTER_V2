package com.raisecom.ncia.tester;

import java.util.ArrayList;
import java.util.List;

/**
 * Single entry point for all four tests.
 *
 * Output format is fixed (legacy zh/en mix) on both Chinese and English OSes.
 * Legacy compatibility:
 *   run.bat -c > 1.txt            -> full-network collection
 *   no arguments                  -> auto: single-NE detail when EMS+ManagedElement
 *                                    are configured, otherwise full-network
 *   -status 0|1 [-me neId]        -> alarm synchronisation
 *   java ... com.test.notify.ResourceTester / AlarmReceiver / AlarmSync
 *                                  -> forwarded by the com.test.notify shims
 */
public final class Main {

    private static final String AUTO = "AUTO";
    private static final String COLLECT_ALL = "COLLECT_ALL";
    private static final String DETAIL = "DETAIL";
    private static final String ALARM_RECEIVE = "ALARM_RECEIVE";
    private static final String ALARM_SYNC = "ALARM_SYNC";

    private Main() {
    }

    public static void main(String[] args) {
        int code;
        try {
            code = run(args);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            code = 2;
        }
        System.exit(code);
    }

    public static int run(String[] args) {
        Options o = Options.parse(args);
        Config cfg = Config.load();
        if (o.howMany > 0) {
            cfg.put("howMany", String.valueOf(o.howMany));
        }
        if (o.nmsType != null) {
            cfg.put("nmsType", o.nmsType);
        }

        Out out = new Out(cfg);
        if (o.help) {
            printUsage(out);
            return 0;
        }

        // Legacy first line: ResourceTester.main prints the working directory.
        out.line(System.getProperty("user.dir"));

        String action = resolveAction(o, cfg);
        OrbSession s = new OrbSession(cfg, out);
        try {
            s.open(o.orbArgs.toArray(new String[o.orbArgs.size()]));
            // Legacy session markers (NmsSession_Impl + two IORs). collectAll
            // prints four more, one before each remaining stage.
            s.printSessionInfo();
            Codec codec = new Codec(cfg.stringEncoding());
            ManagerNames names = new ManagerNames(cfg);

            if (DETAIL.equals(action)) {
                String neId = o.neId.length() > 0 ? o.neId : cfg.managedElement();
                if (neId.length() == 0) {
                    System.err.println("No NE id: set ManagedElement in config.properties or use -d <neId>");
                    return 1;
                }
                new ResourceCollector(cfg, out, codec, names).collectOne(s, neId);
            } else if (ALARM_RECEIVE.equals(action)) {
                new AlarmRunner(cfg, out, codec, names).receive(s, o.duration);
            } else if (ALARM_SYNC.equals(action)) {
                new AlarmRunner(cfg, out, codec, names).sync(s, o.status, o.neId);
            } else {
                new ResourceCollector(cfg, out, codec, names).collectAll(s);
            }
            out.flush();
            return 0;
        } catch (Exception e) {
            // ProcessingFailureException carries the northbound server's own
            // explanation in errorReason/exceptionType. The legacy tools
            // printed it; without it a failed collection only shows a stack
            // trace and gives the engineer nothing actionable.
            if (e instanceof globaldefs.ProcessingFailureException) {
                globaldefs.ProcessingFailureException pe =
                        (globaldefs.ProcessingFailureException) e;
                String reason;
                try {
                    reason = new Codec(cfg.stringEncoding()).decode(Codec.safe(pe.errorReason));
                } catch (Exception ignore) {
                    reason = Codec.safe(pe.errorReason);
                }
                out.line("NORTHBOUND ERROR: errorReason=" + reason);
                out.line("NORTHBOUND ERROR: exceptionType="
                        + ResourceCollector.readable(pe.exceptionType));
                out.flush();
            }
            e.printStackTrace(System.err);
            return 1;
        } finally {
            s.close();
        }
    }

    private static void printUsage(Out out) {
        out.line("Usage: run.bat [options]    (Linux: ./run.sh [options])");
        out.line("");
        out.line("  -c, --collect            Full-network resource collection (legacy format)");
        out.line("  -d, --detail [neId]      Single-NE resource collection (legacy format)");
        out.line("  -a, --alarm-receive      Real-time alarm receiving (long running, Ctrl+C to stop)");
        out.line("  -s, --alarm-sync <0|1>   Alarm sync, 0=all active, 1=unacknowledged active");
        out.line("  -status <0|1>            Same as above, legacy alias");
        out.line("  -me <neId>               Target NE (with -d / -s)");
        out.line("  -m, --mode <type>        Label NMS type nview|rcview (client logic is identical)");
        out.line("      --duration <sec>     Alarm receive duration; default = run until stopped");
        out.line("      --how-many <n>       Iterator batch size");
        out.line("  -h, --help               Show this help");
        out.line("");
        out.line("With no arguments: single-NE detail when both EMS and ManagedElement are set");
        out.line("in config.properties, otherwise full-network collection (legacy behaviour).");
        out.line("");
        out.line("Config file: config/config.properties");
        out.line("  Legacy 5 keys: nameService / userName / passWord / EMS / ManagedElement");
        out.line("  Optional: nmsType / stringEncoding / outputEncoding / howMany / mgr.*");
        out.line("Alarm filter: config/filterCondition.properties (legacy format)");
        out.flush();
    }

    private static String resolveAction(Options o, Config cfg) {
        if (!AUTO.equals(o.action)) {
            return o.action;
        }
        // Same rule as the legacy ResourceTester.main
        if (cfg.has("EMS") && cfg.has("ManagedElement")) {
            return DETAIL;
        }
        return COLLECT_ALL;
    }

    private static final class Options {
        String action = AUTO;
        String neId = "";
        int status = 0;
        long duration = -1;
        String nmsType = null;
        int howMany = -1;
        boolean help = false;
        final List<String> orbArgs = new ArrayList<String>();

        static Options parse(String[] args) {
            Options o = new Options();
            if (args == null) {
                return o;
            }
            for (int i = 0; i < args.length; i++) {
                String a = args[i];
                if ("-h".equals(a) || "--help".equals(a) || "-?".equals(a)) {
                    o.help = true;
                } else if ("-c".equals(a) || "--collect".equals(a) || "-all".equals(a)) {
                    o.action = COLLECT_ALL;
                } else if ("-d".equals(a) || "--detail".equals(a) || "-one".equals(a)) {
                    o.action = DETAIL;
                    if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                        o.neId = args[++i];
                    }
                } else if ("-a".equals(a) || "--alarm-receive".equals(a) || "--receive".equals(a)) {
                    o.action = ALARM_RECEIVE;
                } else if ("-s".equals(a) || "--alarm-sync".equals(a) || "-status".equals(a)) {
                    o.action = ALARM_SYNC;
                    if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                        o.status = toInt(args[++i], 0);
                    }
                } else if ("-me".equals(a)) {
                    if (i + 1 < args.length) {
                        o.neId = args[++i];
                    }
                } else if ("-m".equals(a) || "--mode".equals(a)) {
                    if (i + 1 < args.length) {
                        o.nmsType = args[++i];
                    }
                } else if ("-l".equals(a) || "--lang".equals(a)) {
                    // i18n removed; kept only so old command lines still work.
                    if (i + 1 < args.length) {
                        i++;
                    }
                } else if ("--duration".equals(a)) {
                    if (i + 1 < args.length) {
                        o.duration = toLong(args[++i], -1);
                    }
                } else if ("--how-many".equals(a)) {
                    if (i + 1 < args.length) {
                        o.howMany = toInt(args[++i], 2000);
                    }
                } else {
                    // pass through to ORB.init (e.g. -ORBInitRef ...)
                    o.orbArgs.add(a);
                }
            }
            return o;
        }

        private static int toInt(String s, int def) {
            try {
                return Integer.parseInt(s.trim());
            } catch (Exception e) {
                return def;
            }
        }

        private static long toLong(String s, long def) {
            try {
                return Long.parseLong(s.trim());
            } catch (Exception e) {
                return def;
            }
        }
    }
}
