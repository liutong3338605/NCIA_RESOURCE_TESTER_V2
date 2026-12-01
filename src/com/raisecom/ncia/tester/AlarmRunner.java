package com.raisecom.ncia.tester;

import common.Common_I;
import emsMgr.EMSMgr_I;
import emsMgr.EMSMgr_IHelper;
import globaldefs.NameAndStringValue_T;
import managedElementManager.ManagedElementMgr_I;
import managedElementManager.ManagedElementMgr_IHelper;
import notifications.EventIterator_IHolder;
import notifications.EventList_THolder;
import notifications.PerceivedSeverity_T;
import org.omg.CORBA.IntHolder;
import org.omg.CosNotification.StructuredEvent;
import org.omg.CosNotifyChannelAdmin.ClientType;
import org.omg.CosNotifyChannelAdmin.ConsumerAdmin;
import org.omg.CosNotifyChannelAdmin.EventChannel;
import org.omg.CosNotifyChannelAdmin.ProxySupplier;
import org.omg.CosNotifyChannelAdmin.StructuredProxyPushSupplier;
import org.omg.CosNotifyChannelAdmin.StructuredProxyPushSupplierHelper;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Alarm receiving (push) and alarm synchronisation (pull).
 *
 * Format copied from NCIA_ALARM/.../AlarmReceiver.java and AlarmSync.java:
 * every event is printed by AlarmDecoder.interpreteAlarm; sync wraps the list
 * in the legacy start/end separator lines. No extra summary lines are added.
 */
public final class AlarmRunner {

    private final Config cfg;
    private final Out out;
    private final Codec codec;
    private final ManagerNames names;
    private final AlarmDecoder decoder;
    private final int howMany;
    private final AtomicBoolean running = new AtomicBoolean(true);

    public AlarmRunner(Config cfg, Out out, Codec codec, ManagerNames names) {
        this.cfg = cfg;
        this.out = out;
        this.codec = codec;
        this.names = names;
        this.decoder = new AlarmDecoder(out, codec);
        this.howMany = cfg.getInt("howMany", 2000);
    }

    /** Register a structured push consumer and wait for alarms. */
    public void receive(OrbSession s, long durationSeconds) throws Exception {
        EventChannel channel = s.eventChannel();
        ConsumerAdmin admin = channel.default_consumer_admin();
        ProxySupplier ps = admin.obtain_notification_push_supplier(
                ClientType.STRUCTURED_EVENT, new IntHolder());
        StructuredProxyPushSupplier supplier = StructuredProxyPushSupplierHelper.narrow(ps);

        FilterCondition filter = FilterCondition.load();
        StructuredPushConsumerImpl consumer =
                new StructuredPushConsumerImpl(out, decoder, filter);
        supplier.connect_structured_push_consumer(consumer._this(s.orb()));

        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                running.set(false);
            }
        }));

        long deadline = durationSeconds > 0
                ? System.currentTimeMillis() + durationSeconds * 1000L
                : Long.MAX_VALUE;
        while (running.get() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                running.set(false);
            }
        }
        try {
            supplier.disconnect_structured_push_supplier();
        } catch (Exception ignore) {
        }
        out.flush();
    }

    /**
     * Pull active alarms.
     * status 0 = all active alarms, 1 = unacknowledged active alarms (legacy -status).
     * neId empty = EMS-wide; otherwise single managed element.
     */
    public void sync(OrbSession s, int status, String neId) throws Exception {
        String[] excludeProbCause = new String[0];
        PerceivedSeverity_T[] excludeSeverity = new PerceivedSeverity_T[0];
        EventList_THolder list = new EventList_THolder();
        EventIterator_IHolder it = new EventIterator_IHolder();

        if (neId != null && neId.length() > 0) {
            out.line("Manager:ManagedElement");
            NameAndStringValue_T[] meName = new NameAndStringValue_T[]{
                    new NameAndStringValue_T("EMS", cfg.ems()),
                    new NameAndStringValue_T("ManagedElement", neId)};
            Common_I c = s.manager(cfg.get("mgr.alarmNe", "ManagedElement"));
            ManagedElementMgr_I mgr = ManagedElementMgr_IHelper.narrow(c);
            if (status == 1) {
                mgr.getAllUnacknowledgedActiveAlarms(meName, excludeProbCause,
                        excludeSeverity, howMany, list, it);
                printEvents(list, it);
            } else {
                out.line("----------------------------getAllActiveAlarms with neid:" + neId
                        + "started-----------------");
                mgr.getAllActiveAlarms(meName, excludeProbCause,
                        excludeSeverity, howMany, list, it);
                printEvents(list, it);
                out.line("----------------------------getAllActiveAlarms finished --------------");
            }
        } else {
            out.line("Manager:" + names.emsAlarm());
            Common_I c = s.manager(names.emsAlarm());
            EMSMgr_I ems = EMSMgr_IHelper.narrow(c);
            if (status == 1) {
                out.line("----------------------------getAllEMSAndMEUnacknowledgedActiveAlarms started---------------------");
                ems.getAllEMSAndMEUnacknowledgedActiveAlarms(excludeProbCause,
                        excludeSeverity, howMany, list, it);
                printEvents(list, it);
                out.line("----------------------------getAllEMSAndMEUnacknowledgedActiveAlarms end---------------------");
            } else {
                out.line("----------------------------getAllEMSAndMEActiveAlarms started---------------------");
                ems.getAllEMSAndMEActiveAlarms(excludeProbCause,
                        excludeSeverity, howMany, list, it);
                printEvents(list, it);
                out.line("----------------------------getAllEMSAndMEActiveAlarms end---------------------");
            }
        }
        out.flush();
    }

    private void printEvents(EventList_THolder list, EventIterator_IHolder it) throws Exception {
        if (list.value != null) {
            for (StructuredEvent e : list.value) {
                decoder.interpreteAlarm(e);
            }
        }
        if (it.value != null) {
            boolean more;
            do {
                more = it.value.next_n(howMany, list);
                if (list.value != null) {
                    for (StructuredEvent e : list.value) {
                        decoder.interpreteAlarm(e);
                    }
                }
            } while (more);
            try {
                it.value.destroy();
            } catch (Exception ignore) {
            }
        }
    }
}
