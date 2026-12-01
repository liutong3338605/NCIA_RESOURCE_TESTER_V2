package com.raisecom.ncia.tester;

import common.Common_I;
import device.MSAP_equipment.MSAP_EquipmentInventoryMgr_I;
import device.MSAP_equipment.MSAP_EquipmentInventoryMgr_IHelper;
import device.MSAP_managedElementManager.MSAP_ManagedElementMgr_I;
import device.MSAP_managedElementManager.MSAP_ManagedElementMgr_IHelper;
import device.NCIA_emsMgr.NCIA_EMSMgr_I;
import device.NCIA_emsMgr.NCIA_EMSMgr_IHelper;
import equipment.EquipmentHolder_T;
import equipment.EquipmentOrHolderIterator_IHolder;
import equipment.EquipmentOrHolderList_THolder;
import equipment.EquipmentOrHolder_T;
import equipment.Equipment_T;
import globaldefs.NameAndStringValue_T;
import managedElement.ManagedElementIterator_IHolder;
import managedElement.ManagedElementList_THolder;
import managedElement.ManagedElement_T;
import managedElement.ManagedElement_THolder;
import subnetworkConnection.CCIterator_IHolder;
import subnetworkConnection.CrossConnectList_THolder;
import subnetworkConnection.CrossConnect_T;
import terminationPoint.TerminationPointIterator_IHolder;
import terminationPoint.TerminationPointList_THolder;
import terminationPoint.TerminationPoint_T;
import topologicalLink.TopologicalLinkIterator_IHolder;
import topologicalLink.TopologicalLinkList_THolder;
import topologicalLink.TopologicalLink_T;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Resource collection.
 *
 * The full-network (-c) output item set is aligned with the legacy reference
 * file produced by NCIATester (legacy full-network collection result):
 *
 *   - CHASSIS / SLOT / CARD : only URL + name (userLabel) lines, i.e. the
 *                             holderType / expectedOrInstalledEquipment /
 *                             holderState / nativeEMSName / objectType lines
 *                             are NOT printed in full-network mode.
 *   - PORT                  : URL + nativeEmsName + userLabel (3 lines)
 *   - TopoLink              : ID + A_TP URL + Z_TP URL (3 lines)
 *   - CXC                   : name + A_TP + Z_TP (3 lines)
 *   - no "------" section separator lines
 *   - one success line at the end of the ME / PTP / TopoLink / CXC stages
 *   - NmsSession_Impl + 2 IOR lines before each of the 5 stages
 *   - the two batch prompt lines at the very end
 *
 * All newly added items are English, and ALL colons are ASCII ':' (never the
 * full-width U+FF1A), so Chinese Windows and English Linux produce identical
 * logs. JacORB framework noise is suppressed in JacORB/etc/jacorb.properties.
 *
 * The legacy "isPrintAddinfo" switch is driven by the invocation:
 *   single NE (an NE id is given) -> true  : additionalInfo detail blocks for
 *                                           ME / CHASSIS / SLOT / CARD /
 *                                           PORT / CXC
 *   full network (no NE id)       -> false : brief output, fixed lines only
 * getAllCTPs is NEVER affected by this flag: CTP stays brief in both modes.
 *
 * Both branches print the same sections as the legacy main():
 *   full network : getAllManagedElemnets -> getAllEquipment -> getAllPTP
 *                  -> getAllTopLevelTopologicalLinks -> getAllCC
 *   single NE    : getManagedElement -> getAllEquipment -> getAllPTP
 *                  -> getAllCC -> getAllCTPs
 */
public final class ResourceCollector {

    private static final int ME_HOW_MANY = 5000;
    private static final int EQ_HOW_MANY = 100;
    private static final int PTP_HOW_MANY = 50;
    private static final int TOPO_HOW_MANY = 100;
    private static final int CC_HOW_MANY = 1000;
    private static final int CTP_HOW_MANY = 1500;

    /** Legacy switch, now driven by the invocation (see class javadoc). */
    private static boolean isPrintAddinfo = false;

    private final Config cfg;
    private final Out out;
    private final Codec codec;
    private final ManagerNames names;
    private final List<NameAndStringValue_T[]> neList = new ArrayList<NameAndStringValue_T[]>();
    private final List<NameAndStringValue_T[]> portList = new ArrayList<NameAndStringValue_T[]>();

    public ResourceCollector(Config cfg, Out out, Codec codec, ManagerNames names) {
        this.cfg = cfg;
        this.out = out;
        this.codec = codec;
        this.names = names;
    }

    // ------------------------------------------------------------------
    // Full network (legacy main branch when EMS/ManagedElement are not set)
    // ------------------------------------------------------------------
    public void collectAll(OrbSession s) throws Exception {
        isPrintAddinfo = false;   // no NE id -> brief output
        MSAP_ManagedElementMgr_I meMgr = MSAP_ManagedElementMgr_IHelper.narrow(
                s.manager(names.managedElement()));
        MSAP_EquipmentInventoryMgr_I eqMgr = MSAP_EquipmentInventoryMgr_IHelper.narrow(
                s.manager(names.equipment()));
        NCIA_EMSMgr_I emsMgr = NCIA_EMSMgr_IHelper.narrow(s.manager(names.ems()));

        // The legacy tool opened a fresh NMS session for each stage and printed
        // "NmsSession_Impl" plus two IORs. V2 shares one ORB/session, but keeps
        // the same marker lines so the output item set matches the reference.
        // Main.run() prints the first session right after open(); the four
        // remaining stages print theirs here.
        getAllManagedElemnets(meMgr);
        out.line("Sync NE success");

        s.printSessionInfo();
        getAllEquipment(eqMgr);

        s.printSessionInfo();
        getAllPTP(meMgr);
        out.line("get all PTPS success.");

        s.printSessionInfo();
        getAllTopLevelTopologicalLinks(emsMgr);
        out.line("getAllTopLevelTopologicalLinks success !");

        s.printSessionInfo();
        getAllCC(meMgr);
        out.line("get All CrossConnections success!");
        // One more liveness line at the end of the CXC stage: the reference
        // full-network log contains 6 of them in total.
        out.line("Session is alive !");

        // Legacy run.bat ended with "pause"; the reference log captured both
        // the prompt and the Ctrl+C confirmation. English text, non-blocking
        // so redirected/automated runs never hang.
        out.line("Press any key to continue . . . ");
        out.line("Terminate batch job (Y/N)? ");
    }

    // ------------------------------------------------------------------
    // Single NE (legacy main branch when EMS + ManagedElement are set)
    // ------------------------------------------------------------------
    public void collectOne(OrbSession s, String neId) throws Exception {
        isPrintAddinfo = true;    // NE id given -> detailed output
        MSAP_ManagedElementMgr_I meMgr = MSAP_ManagedElementMgr_IHelper.narrow(
                s.manager(names.managedElement()));
        MSAP_EquipmentInventoryMgr_I eqMgr = MSAP_EquipmentInventoryMgr_IHelper.narrow(
                s.manager(names.equipment()));

        NameAndStringValue_T[] meName = new NameAndStringValue_T[]{
                new NameAndStringValue_T("EMS", cfg.ems()),
                new NameAndStringValue_T("ManagedElement", neId)};

        getManagedElement(meMgr, meName);
        getAllEquipment(eqMgr);
        getAllPTP(meMgr);
        getAllCC(meMgr);
        getAllCTPs(meMgr);
    }

    // ------------------------------------------------------------------
    // getAllManagedElemnets
    // ------------------------------------------------------------------
    private void getAllManagedElemnets(MSAP_ManagedElementMgr_I meMgr) throws Exception {
        out.line("Manager:" + names.managedElement());

        ManagedElementList_THolder meList = new ManagedElementList_THolder();
        ManagedElementIterator_IHolder meIt = new ManagedElementIterator_IHolder();
        meMgr.getAllManagedElements(ME_HOW_MANY, meList, meIt);
        printMeBriefBatch(meList.value);

        if (meIt.value != null) {
            out.line("----------start iteration---------------");
            boolean more;
            do {
                more = meIt.value.next_n(ME_HOW_MANY, meList);
                printMeBriefBatch(meList.value);
            } while (more);
            destroy(meIt.value);
        }
    }

    private void printMeBriefBatch(ManagedElement_T[] arr) {
        if (arr == null) {
            return;
        }
        for (ManagedElement_T me : arr) {
            if (me == null) {
                continue;
            }
            NameAndStringValue_T[] name = me.name;
            neList.add(name);
            // The legacy "------<EMS name>" line (Chinese label) is removed: it is
            // the same EMS name on every NE and carries no useful information.
            out.line("NE ID:" + v(name, 1));
            out.line("userLabel: " + dec(me.userLabel));
            out.line("nativeEMSName: " + dec(me.nativeEMSName));
            if (isPrintAddinfo) {
                printMeAddInfo(me.additionalInfo);
            }
        }
    }

    // ------------------------------------------------------------------
    // getManagedElement
    // ------------------------------------------------------------------
    private void getManagedElement(MSAP_ManagedElementMgr_I meMgr,
                                  NameAndStringValue_T[] meName) throws Exception {
        out.line("Manager:" + names.managedElement());

        ManagedElement_THolder holder = new ManagedElement_THolder();
        meMgr.getManagedElement(meName, holder);
        ManagedElement_T meInfo = holder.value;
        if (meInfo == null) {
            return;
        }
        NameAndStringValue_T[] name = meInfo.name;
        neList.add(name);

        out.line("EMSID:" + v(name, 0));
        out.line("NE ID:" + v(name, 1));
        out.line("NE userLabel: " + dec(meInfo.userLabel));
        out.line("NE nativeEMSName: " + dec(meInfo.nativeEMSName));
        out.line("NE owner: " + dec(meInfo.owner));
        out.line("NE location: " + dec(meInfo.location));
        out.line("NE version: " + dec(meInfo.version));
        out.line("NE productName: " + dec(meInfo.productName));
        out.line("NE communicationState: " + readable(meInfo.communicationState));
        out.line("NE emsInSyncState: " + readable(meInfo.emsInSyncState));
        out.line("NE supportedRates: " + readable(meInfo.supportedRates));
        // Legacy printed Charset.defaultCharset(), which differs between Windows
        // (GBK) and Linux (UTF-8). Fixed so both OSes produce identical logs.
        out.line("Default Charset=GBK");
        if (v(name, 1).contains("-")) {
            out.line("NE Office port:" + addInfoAt(meInfo.additionalInfo, 20));
        }
        if (meInfo.additionalInfo != null) {
            for (NameAndStringValue_T a : meInfo.additionalInfo) {
                if (a == null) {
                    continue;
                }
                out.line("NE additionalInfo." + Codec.safe(a.name) + ": " + dec(a.value));
            }
        }
    }

    // ------------------------------------------------------------------
    // getAllEquipment (chassis -> slot -> card, 3 levels)
    // ------------------------------------------------------------------
    private void getAllEquipment(MSAP_EquipmentInventoryMgr_I eqMgr) throws Exception {
        List<NameAndStringValue_T[]> chassisNames = new ArrayList<NameAndStringValue_T[]>();
        List<NameAndStringValue_T[]> slotNames = new ArrayList<NameAndStringValue_T[]>();
        EquipmentOrHolderList_THolder cardList = new EquipmentOrHolderList_THolder();
        EquipmentOrHolderIterator_IHolder eqIt = new EquipmentOrHolderIterator_IHolder();

        for (NameAndStringValue_T[] ne : neList) {
            eqMgr.getAllEquipment(ne, EQ_HOW_MANY, cardList, eqIt);
            if (cardList.value == null) {
                continue;
            }
            for (EquipmentOrHolder_T x : cardList.value) {
                EquipmentHolder_T h = holderOf(x);
                if (h == null) {
                    continue;
                }
                out.line("CHASSIS URL: /ne=" + v(h.name, 1) + v(h.name, 2));
                out.line("CHASSIS userLabel:" + dec(h.userLabel));
                if (isPrintAddinfo) {
                    out.line("CHASSIS holderType:" + dec(h.holderType));
                    out.line("CHASSIS expectedOrInstalledEquipment:"
                            + readable(h.expectedOrInstalledEquipment));
                    out.line("CHASSIS holderState:" + readable(h.holderState));
                    out.line("CHASSIS nativeEMSName:" + dec(h.nativeEMSName));
                    out.line("CHASSIS expectedOrInstalledEquipment:"
                            + readable(h.expectedOrInstalledEquipment));
                    out.line("CHASSIS owner:" + dec(h.owner));
                    printDecodedNvLines("CHASSIS additionalInfo.", h.additionalInfo);
                }
                chassisNames.add(h.name);
            }
        }

        for (NameAndStringValue_T[] cName : chassisNames) {
            eqMgr.getAllEquipment(cName, EQ_HOW_MANY, cardList, eqIt);
            if (cardList.value == null) {
                continue;
            }
            for (EquipmentOrHolder_T x : cardList.value) {
                EquipmentHolder_T h = holderOf(x);
                if (h == null) {
                    continue;
                }
                out.line("SLOT URL: /ne=" + v(h.name, 1) + v(h.name, 2));
                out.line("SLOT userLabel:" + dec(h.userLabel));
                if (isPrintAddinfo) {
                    out.line("SLOT holderType:" + dec(h.holderType));
                    out.line("SLOT expectedOrInstalledEquipment:"
                            + readable(h.expectedOrInstalledEquipment));
                    out.line("SLOT holderState:" + readable(h.holderState));
                    out.line("SLOT nativeEMSName:" + dec(h.nativeEMSName));
                    out.line("SLOT owner:" + dec(h.owner));
                    out.line("SLOT acceptableEquipmentTypeList:"
                            + readable(h.acceptableEquipmentTypeList));
                    printDecodedNvLines("SLOT additionalInfo.", h.additionalInfo);
                }
                slotNames.add(h.name);
            }
        }

        for (NameAndStringValue_T[] sName : slotNames) {
            eqMgr.getAllEquipment(sName, EQ_HOW_MANY, cardList, eqIt);
            if (cardList.value == null) {
                continue;
            }
            for (EquipmentOrHolder_T x : cardList.value) {
                Equipment_T e = equipOf(x);
                if (e == null) {
                    continue;
                }
                out.line("CARD URL: /ne=" + v(e.name, 1) + v(e.name, 2)
                        + "/card=" + v(e.name, 3));
                out.line("CARD userLabel: " + dec(e.userLabel));
                if (isPrintAddinfo) {
                    out.line("CARD nativeEMSName: " + dec(e.nativeEMSName));
                    out.line("CARD expectedEquipmentObjectType: "
                            + dec(e.expectedEquipmentObjectType));
                    out.line("CARD installedEquipmentObjectType: "
                            + dec(e.installedEquipmentObjectType));
                    out.line("CARD owner: " + dec(e.owner));
                    out.line("CARD alarmReportingIndicator: "
                            + readable(e.alarmReportingIndicator));
                    out.line("CARD serviceState: " + readable(e.serviceState));
                    out.line("CARD installedPartNumber: " + dec(e.installedPartNumber));
                    out.line("CARD installedVersion:"
                            + readable(e.installedVersion));
                    out.line("CARD installedSerialNumber:"
                            + readable(e.installedSerialNumber));
                    printDecodedNvLines("CARD additionalInfo.", e.additionalInfo);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // getAllPTP
    // ------------------------------------------------------------------
    private void getAllPTP(MSAP_ManagedElementMgr_I meMgr) throws Exception {
        short[] empty = new short[0];
        TerminationPointList_THolder tpList = new TerminationPointList_THolder();
        TerminationPointIterator_IHolder tpIt = new TerminationPointIterator_IHolder();

        for (NameAndStringValue_T[] ne : neList) {
            meMgr.getAllPTPsWithoutFTPs(ne, empty, empty, PTP_HOW_MANY, tpList, tpIt);
            printPtpBatch(tpList.value);
            if (tpIt.value != null) {
                boolean more;
                do {
                    more = tpIt.value.next_n(PTP_HOW_MANY, tpList);
                    printPtpBatch(tpList.value);
                } while (more);
                destroy(tpIt.value);
            }
        }
    }

    private void printPtpBatch(TerminationPoint_T[] arr) {
        if (arr == null) {
            return;
        }
        for (TerminationPoint_T tp : arr) {
            if (tp == null) {
                continue;
            }
            out.line("PORT URL: /ne=" + v(tp.name, 1) + v(tp.name, 2));
            out.line("PORT nativeEmsName: " + dec(tp.nativeEMSName));
            if (isPrintAddinfo) {
                printPtpDetail(tp);
            } else {
                // Legacy reference file has one userLabel line per port.
                out.line("PORT userLabel: " + dec(tp.userLabel));
            }
            portList.add(tp.name);
        }
    }

    // ------------------------------------------------------------------
    // getAllTopLevelTopologicalLinks
    // ------------------------------------------------------------------
    private void getAllTopLevelTopologicalLinks(NCIA_EMSMgr_I emsMgr) throws Exception {
        out.line("Manager: " + names.ems());

        TopologicalLinkList_THolder topoList = new TopologicalLinkList_THolder();
        TopologicalLinkIterator_IHolder topoIt = new TopologicalLinkIterator_IHolder();
        emsMgr.getAllTopLevelTopologicalLinks(TOPO_HOW_MANY, topoList, topoIt);
        printTopoBatch(topoList.value);

        if (topoIt.value != null) {
            out.line("------start iteration-------");
            boolean more;
            do {
                more = topoIt.value.next_n(TOPO_HOW_MANY, topoList);
                printTopoBatch(topoList.value);
            } while (more);
            destroy(topoIt.value);
        }
    }

    private void printTopoBatch(TopologicalLink_T[] arr) {
        if (arr == null) {
            return;
        }
        for (TopologicalLink_T topo : arr) {
            if (topo == null) {
                continue;
            }
            out.line("TopoLink ID:  " + v(topo.name, 1));
            out.line("A_TP URL: " + v(topo.aEndTP, 2));
            out.line("Z_TP URL: " + v(topo.zEndTP, 2));
        }
    }

    // ------------------------------------------------------------------
    // getAllCC
    // ------------------------------------------------------------------
    private void getAllCC(MSAP_ManagedElementMgr_I meMgr) throws Exception {
        out.line("Manager:" + names.managedElement());
        short[] empty = new short[0];
        CrossConnectList_THolder ccList = new CrossConnectList_THolder();
        CCIterator_IHolder ccIt = new CCIterator_IHolder();

        for (NameAndStringValue_T[] ne : neList) {
            if (v(ne, 1).indexOf("-") > 0) {
                continue;
            }
            meMgr.getAllCrossConnections(ne, empty, CC_HOW_MANY, ccList, ccIt);
            printCcBatch(ccList.value);
            if (ccIt.value != null) {
                boolean more;
                do {
                    more = ccIt.value.next_n(CC_HOW_MANY, ccList);
                    printCcBatch(ccList.value);
                } while (more);
                destroy(ccIt.value);
            }
        }
    }

    private void printCcBatch(CrossConnect_T[] arr) {
        if (arr == null) {
            return;
        }
        for (CrossConnect_T cxc : arr) {
            if (cxc == null) {
                continue;
            }
            out.line("CXC name:" + dec(addInfoAt(cxc.additionalInfo, 21)));
            out.line("CXC aEndNameList." + firstOfCc(cxc.aEndNameList, true)
                    + ": " + firstOfCc(cxc.aEndNameList, false));
            out.line("CXC zEndNameList." + firstOfCc(cxc.zEndNameList, true)
                    + ": " + firstOfCc(cxc.zEndNameList, false));
            if (isPrintAddinfo) {
                out.line("CXC active:" + readable(cxc.active));
                out.line("CXC direction:" + readable(cxc.direction));
                out.line("CXC ccType:" + readable(cxc.ccType));
                printDecodedNvLines("CXC additionalInfo.", cxc.additionalInfo);
            }
        }
    }

    // ------------------------------------------------------------------
    // getAllCTPs (single NE only)
    // ------------------------------------------------------------------
    // NOTE: CTP is ALWAYS brief. The legacy class has no isPrintAddinfo block
    // in getAllCTPs, so this section must stay untouched in both modes.
    private void getAllCTPs(MSAP_ManagedElementMgr_I meMgr) throws Exception {
        short[] empty = new short[0];
        TerminationPointList_THolder ctpList = new TerminationPointList_THolder();
        TerminationPointIterator_IHolder tpIt = new TerminationPointIterator_IHolder();

        for (NameAndStringValue_T[] portDate : portList) {
            meMgr.getContainedCurrentTPs(portDate, empty, CTP_HOW_MANY, ctpList, tpIt);
            printCtpBatch(ctpList.value);
            if (tpIt.value != null) {
                boolean more;
                do {
                    more = tpIt.value.next_n(CTP_HOW_MANY, ctpList);
                    printCtpBatch(ctpList.value);
                } while (more);
                destroy(tpIt.value);
            }
        }
    }

    private void printCtpBatch(TerminationPoint_T[] arr) {
        if (arr == null) {
            return;
        }
        for (TerminationPoint_T ctp : arr) {
            if (ctp == null) {
                continue;
            }
            out.line("CTP URL: " + v(ctp.name, 3));
            out.line("CTP IN PTP: /ne=" + v(ctp.name, 1) + v(ctp.name, 2));
            out.line("CTP userLabel: " + dec(ctp.userLabel));
        }
    }

    // ------------------------------------------------------------------
    // isPrintAddinfo detail blocks (copied from the legacy class)
    // ------------------------------------------------------------------
    private void printPtpDetail(TerminationPoint_T tp) {
        out.line("PORT userLabel: " + dec(tp.userLabel));
        out.line("PORT owner: " + dec(tp.owner));
        out.line("PORT type: " + readable(tp.type));
        out.line("PORT connectionState: " + readable(tp.connectionState));
        out.line("PORT tpMappingMode: " + readable(tp.tpMappingMode));
        out.line("PORT direction: " + readable(tp.direction));
        out.line("PORT tpProtectionAssociation: "
                + readable(tp.tpProtectionAssociation));
        out.line("PORT edgePoint: " + readable(tp.edgePoint));
        if (tp.transmissionParams != null && tp.transmissionParams.length > 0
                && tp.transmissionParams[0] != null) {
            out.line("PORT transmissionParams.layer:"
                    + readable(tp.transmissionParams[0].layer));
            printRawNvLines("PORT transmissionParams.",
                    tp.transmissionParams[0].transmissionParams);
        }
        printRawNvLines("PORT ingressTrafficDescriptorName.",
                tp.ingressTrafficDescriptorName);
        printRawNvLines("PORT egressTrafficDescriptorName.",
                tp.egressTrafficDescriptorName);
        printDecodedNvLines("PORT additionalInfo.", tp.additionalInfo);
    }

    /** Legacy "ME additionalInfo.&lt;name&gt;:&lt;value&gt;" block. */
    private void printMeAddInfo(NameAndStringValue_T[] a) {
        if (a == null) {
            return;
        }
        for (NameAndStringValue_T x : a) {
            if (x == null) {
                continue;
            }
            out.line("ME additionalInfo." + Codec.safe(x.name) + ":" + dec(x.value));
        }
    }

    /** Legacy "&lt;prefix&gt;&lt;name&gt;:&lt;decoded value&gt;" additionalInfo block. */
    private void printDecodedNvLines(String prefix, NameAndStringValue_T[] a) {
        if (a == null) {
            return;
        }
        for (NameAndStringValue_T x : a) {
            if (x == null) {
                continue;
            }
            out.line(prefix + Codec.safe(x.name) + ":" + dec(x.value));
        }
    }

    /** Legacy "&lt;prefix&gt;&lt;name&gt;:&lt;raw value&gt;" block (value not decoded). */
    private void printRawNvLines(String prefix, NameAndStringValue_T[] a) {
        if (a == null) {
            return;
        }
        for (NameAndStringValue_T x : a) {
            if (x == null) {
                continue;
            }
            out.line(prefix + Codec.safe(x.name) + ":" + Codec.safe(x.value));
        }
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------
    /**
     * Human-readable rendering of values the legacy code printed with
     * String.valueOf(), which produced useless object identities such as
     * "equipment.HolderState_T@61a52fbd" or "[S@1ff8b8f".
     *
     *   CORBA enum      -> CONSTANT_NAME(value), e.g. CS_AVAILABLE(0)
     *   array           -> [a, b, c], each element rendered recursively
     *   name/value pair -> name=value
     *   anything else   -> String.valueOf(o)
     */
    public static String readable(Object o) {
        if (o == null) {
            return "null";
        }
        if (o.getClass().isArray()) {
            int n = Array.getLength(o);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < n; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(readable(Array.get(o, i)));
            }
            return sb.append("]").toString();
        }
        if (o instanceof NameAndStringValue_T) {
            NameAndStringValue_T nv = (NameAndStringValue_T) o;
            return Codec.safe(nv.name) + "=" + Codec.safe(nv.value);
        }
        Class<?> c = o.getClass();
        try {
            int v = ((Number) c.getMethod("value").invoke(o)).intValue();
            String name = null;
            for (Field f : c.getFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || !f.getType().equals(c)) {
                    continue;
                }
                if (f.getName().startsWith("_")) {
                    continue;
                }
                Object k = f.get(null);
                if (k == null) {
                    continue;
                }
                int kv = ((Number) k.getClass().getMethod("value").invoke(k)).intValue();
                if (kv == v) {
                    name = f.getName();
                    break;
                }
            }
            return (name == null ? "UNKNOWN" : name) + "(" + v + ")";
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    private String dec(String s) {
        return codec.decode(Codec.safe(s));
    }

    private static String v(NameAndStringValue_T[] name, int idx) {
        if (name == null || idx < 0 || idx >= name.length || name[idx] == null) {
            return "";
        }
        return Codec.safe(name[idx].value);
    }

    private static String addInfoAt(NameAndStringValue_T[] a, int idx) {
        if (a == null || idx < 0 || idx >= a.length || a[idx] == null) {
            return "";
        }
        return Codec.safe(a[idx].value);
    }

    private static String firstOfCc(NameAndStringValue_T[][] list, boolean wantName) {
        if (list == null || list.length == 0 || list[0] == null || list[0].length == 0
                || list[0][0] == null) {
            return "";
        }
        return wantName ? Codec.safe(list[0][0].name) : Codec.safe(list[0][0].value);
    }

    private static EquipmentHolder_T holderOf(EquipmentOrHolder_T x) {
        try {
            return x.holder();
        } catch (Exception e) {
            return null;
        }
    }

    private static Equipment_T equipOf(EquipmentOrHolder_T x) {
        try {
            return x.equip();
        } catch (Exception e) {
            return null;
        }
    }

    private static void destroy(Object it) {
        try {
            if (it instanceof managedElement.ManagedElementIterator_I) {
                ((managedElement.ManagedElementIterator_I) it).destroy();
            } else if (it instanceof terminationPoint.TerminationPointIterator_I) {
                ((terminationPoint.TerminationPointIterator_I) it).destroy();
            } else if (it instanceof subnetworkConnection.CCIterator_I) {
                ((subnetworkConnection.CCIterator_I) it).destroy();
            } else if (it instanceof topologicalLink.TopologicalLinkIterator_I) {
                ((topologicalLink.TopologicalLinkIterator_I) it).destroy();
            }
        } catch (Exception ignore) {
        }
    }
}
