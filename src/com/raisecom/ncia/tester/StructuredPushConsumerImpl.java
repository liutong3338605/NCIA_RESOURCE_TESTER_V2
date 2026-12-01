package com.raisecom.ncia.tester;

import org.omg.CosEventComm.Disconnected;
import org.omg.CosNotification.EventType;
import org.omg.CosNotification.StructuredEvent;
import org.omg.CosNotifyComm.InvalidEventType;
import org.omg.CosNotifyComm.StructuredPushConsumerPOA;

/**
 * Notification Service push consumer.
 *
 * Copied from NCIA_ALARM/.../StructuredPushConsumerImpl.java: the constructor
 * banner and the disconnect banner are printed, and every event is delegated
 * straight to AlarmDecoder.interpreteAlarm (no extra header lines).
 */
public final class StructuredPushConsumerImpl extends StructuredPushConsumerPOA {

    private final Out out;
    private final AlarmDecoder decoder;
    private final FilterCondition filter;
    private volatile long received;
    private volatile long printed;

    public StructuredPushConsumerImpl(Out out, AlarmDecoder decoder, FilterCondition filter) {
        this.out = out;
        this.decoder = decoder;
        this.filter = filter;
        out.line("in the function StructuredPushConsumerImpl .");
    }

    @Override
    public void push_structured_event(StructuredEvent event) throws Disconnected {
        received++;
        if (filter != null && !filter.accept(event)) {
            return;
        }
        printed++;
        decoder.interpreteAlarm(event);
    }

    @Override
    public void disconnect_structured_push_consumer() {
        out.line("in the function disconnect_structured_push_consumer .");
    }

    @Override
    public void offer_change(EventType[] added, EventType[] removed) throws InvalidEventType {
        out.line("in the function offer_change.");
    }

    public long received() {
        return received;
    }

    public long printed() {
        return printed;
    }
}
