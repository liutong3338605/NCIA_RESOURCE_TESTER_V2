package com.raisecom.ncia.tester;

import nmsSession.NmsSession_IPOA;
import session.Session_I;

/** Callback object required by EmsSessionFactory.getEmsSession. */
public final class NmsSessionImpl extends NmsSession_IPOA {

    private final Out out;

    public NmsSessionImpl(Out out) {
        this.out = out;
    }

    @Override
    public void eventLossOccurred(String startTime, String notificationId) {
        out.line("eventLossOccurred: " + startTime + " / " + notificationId);
    }

    @Override
    public void eventLossCleared(String endTime) {
        out.line("eventLossCleared: " + endTime);
    }

    @Override
    public void alarmLossOccurred(String startTime, String notificationId) {
        out.line("alarmLossOccurred: " + startTime + " / " + notificationId);
    }

    @Override
    public Session_I associatedSession() {
        // Legacy NmsSession_Impl printed this on the server's liveness check.
        out.line("Session is alive !");
        return null;
    }

    @Override
    public void ping() {
        // heartbeat from server, keep silent to avoid flooding the log
    }

    @Override
    public void endSession() {
        out.line("endSession");
    }
}
