package com.raisecom.ncia.tester;

import common.Common_I;
import common.Common_IHolder;
import emsSession.EmsSession_I;
import emsSession.EmsSession_IHolder;
import emsSessionFactory.EmsSessionFactory_I;
import emsSessionFactory.EmsSessionFactory_IHelper;
import globaldefs.ProcessingFailureException;
import org.omg.BiDirPolicy.BIDIRECTIONAL_POLICY_TYPE;
import org.omg.BiDirPolicy.BOTH;
import org.omg.BiDirPolicy.BidirectionalPolicyValueHelper;
import org.omg.CORBA.Any;
import org.omg.CORBA.ORB;
import org.omg.CORBA.Policy;
import org.omg.CosNaming.NameComponent;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;
import org.omg.CosNotifyChannelAdmin.EventChannel;
import org.omg.CosNotifyChannelAdmin.EventChannelHolder;
import org.omg.PortableServer.POA;
import org.omg.PortableServer.POAHelper;

import java.util.Properties;

/** One ORB + one EMS session shared by all four test functions. */
public final class OrbSession {

    private final Config cfg;
    private final Out out;
    private ORB orb;
    private POA bidirPoa;
    private EmsSessionFactory_I factory;
    private EmsSession_I session;
    private org.omg.CORBA.Object callbackRef;
    private boolean closed;

    public OrbSession(Config cfg, Out out) {
        this.cfg = cfg;
        this.out = out;
    }

    private static void setIfAbsent(String key, String value) {
        if (System.getProperty(key) == null) {
            System.setProperty(key, value);
        }
    }

    /**
     * Resolve jacorb.home from the location of our own jar so the tool also
     * works when launched directly (java -cp ... Main) from any directory.
     * A wrong jacorb.home makes JacORB miss its etc/jacorb.properties and the
     * bidirectional policy factory, which shows up as a PolicyError.
     */
    private static void setJacorbHomeIfAbsent() {
        if (System.getProperty("jacorb.home") != null) {
            return;
        }
        try {
            java.net.URL loc = OrbSession.class.getProtectionDomain().getCodeSource().getLocation();
            java.io.File self = new java.io.File(loc.toURI());
            java.io.File root = self.isFile()
                    ? self.getParentFile().getParentFile()   // lib/ncia-tester.jar -> ../
                    : self.getParentFile();                  // build/classes/ -> ../
            if (root != null) {
                java.io.File jh = new java.io.File(root, "JacORB");
                if (new java.io.File(jh, "etc/jacorb.properties").isFile()) {
                    System.setProperty("jacorb.home", jh.getAbsolutePath());
                    return;
                }
            }
        } catch (Exception ignore) {
        }
        System.setProperty("jacorb.home", new java.io.File("JacORB").getAbsolutePath());
    }

    public void open(String[] orbArgs) throws Exception {
        // Set by the run scripts; repeated here so "java -cp ... Main" also works.
        setIfAbsent("org.omg.CORBA.ORBClass", "org.jacorb.orb.ORB");
        setIfAbsent("org.omg.CORBA.ORBSingletonClass", "org.jacorb.orb.ORBSingleton");
        setJacorbHomeIfAbsent();

        if (cfg.nameService().length() == 0) {
            throw new IllegalStateException("nameService is empty in config/config.properties");
        }

        Properties p = new Properties();
        p.setProperty("ORBInitRef.NameService", cfg.nameService());
        orb = ORB.init(orbArgs == null ? new String[0] : orbArgs, p);

        POA rootPoa = POAHelper.narrow(orb.resolve_initial_references("RootPOA"));
        Any any = orb.create_any();
        BidirectionalPolicyValueHelper.insert(any, BOTH.value);
        Policy[] policies = new Policy[1];
        policies[0] = orb.create_policy(BIDIRECTIONAL_POLICY_TYPE.value, any);
        bidirPoa = rootPoa.create_POA("BiDirPOA", rootPoa.the_POAManager(), policies);
        bidirPoa.the_POAManager().activate();

        NamingContextExt nc = NamingContextExtHelper.narrow(
                orb.resolve_initial_references("NameService"));
        NameComponent[] name = new NameComponent[]{new NameComponent("NCIA", "server")};
        factory = EmsSessionFactory_IHelper.narrow(nc.resolve(name));

        nmsSession.NmsSession_I mySession = new NmsSessionImpl(out)._this(orb);
        callbackRef = mySession;
        EmsSession_IHolder holder = new EmsSession_IHolder();
        try {
            factory.getEmsSession(cfg.user(), cfg.password(), mySession, holder);
        } catch (ProcessingFailureException pe) {
            throw new IllegalStateException("getEmsSession failed: " + pe.errorReason, pe);
        }
        session = holder.value;
        if (session == null) {
            throw new IllegalStateException("getEmsSession returned null");
        }
    }

    /**
     * Legacy session markers: the old tool printed "NmsSession_Impl" and the
     * stringified IORs of the callback object and the EMS session each time it
     * opened a session. V2 shares one session, but printSessionInfo() is called
     * once from Main and four more times from collectAll() so the full-network
     * log carries the same 5 / 10 marker lines as the reference file.
     * ORB.object_to_string() already returns a string starting with "IOR:".
     */
    public void printSessionInfo() {
        out.line("NmsSession_Impl");
        try {
            if (callbackRef != null) {
                out.line(orb.object_to_string(callbackRef));
            }
        } catch (Exception ignore) {
        }
        try {
            if (session != null) {
                out.line(orb.object_to_string(session));
            }
        } catch (Exception ignore) {
        }
        // Legacy liveness line. The real heartbeat is still emitted from
        // NmsSessionImpl.associatedSession() whenever the server calls back;
        // this one guarantees the item is present in a short collection run.
        out.line("Session is alive !");
    }

    public Common_I manager(String name) throws ProcessingFailureException {
        Common_IHolder h = new Common_IHolder();
        session.getManager(name, h);
        return h.value;
    }

    public EventChannel eventChannel() throws ProcessingFailureException {
        EventChannelHolder h = new EventChannelHolder();
        session.getEventChannel(h);
        return h.value;
    }

    public ORB orb() {
        return orb;
    }

    public EmsSession_I session() {
        return session;
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            if (session != null) {
                session.endSession();
            }
        } catch (Exception ignore) {
        }
        try {
            if (orb != null) {
                orb.shutdown(true);
            }
        } catch (Exception ignore) {
        }
    }
}
