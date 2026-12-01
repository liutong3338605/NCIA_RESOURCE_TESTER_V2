NCIA Northbound Tester V2
=========================

Runs on Windows and Linux, for nview and rcview. One tool for:
  - full-network resource collection
  - single-NE resource collection (full detail)
  - real-time alarm receiving
  - alarm synchronisation

Output text is FIXED and identical on Chinese Windows and English Linux
(no i18n, no language switch). It matches the legacy tools:
  * resources -> NCIA_RESOURCE_TESTER/src/com/test/notify/ResourceTester.java
  * alarms    -> NCIA_ALARM/src/com/raisecom/ncia/nms/demo/AlarmReceiver.java
CORBA strings are decoded explicitly (stringEncoding below), so the output
never depends on the OS default charset. Output bytes are written with an
explicit charset (outputEncoding below) so "run.bat -c > 1.txt" never mojibakes.

Full-network (-c) output item set is aligned with the legacy reference log
"全量数据采集结果.txt" produced by NCIATester:

  Removed (V2 used to print these; the reference does not):
    - CHASSIS / SLOT / CARD : holderType, expectedOrInstalledEquipment,
      holderState, nativeEMSName and equipment-object-type lines
    - TopoLink : userLabel and nativeEMSName lines
    - all "------" section separator lines
    - JacORB framework noise (version banner, INFO logs, oid hex dump and
      "object is activated"). Disabled in JacORB/etc/jacorb.properties.

  Added, all in English:
    - PORT userLabel : one line per port (3 lines per port in total)
    - NmsSession_Impl plus two IOR lines before each of the 5 stages
    - "Session is alive !" : 6 times (legacy liveness / heartbeat line)
    - 4 stage-end success lines: Sync NE success / get all PTPS success. /
      getAllTopLevelTopologicalLinks success ! /
      get All CrossConnections success!
    - 2 batch prompt lines: Press any key to continue . . . /
      Terminate batch job (Y/N)?  (printed as text, never blocking)

  ALL colons in every output line are ASCII ':' (never full-width U+FF1A).
  All tool-generated labels are English (Manager:, NE additionalInfo.<name>:,
  PORT userLabel:, ...). The alarm event headers deliberately keep the fixed
  Chinese text copied from NCIA_ALARM/.../AlarmReceiver.java.

  Two earlier clean-ups are kept:
    - CORBA enums and arrays are rendered as readable values (e.g.
      "CS_AVAILABLE(0)", "[1, 2]", "name=value") instead of useless object
      identities such as "equipment.HolderState_T@61a52fbd" or "[S@1ff8b8f".
      Applies to both full-network and single-NE collection.
    - single-NE (-d) keeps the detailed additionalInfo blocks; CTP stays brief.
      The extra CHASSIS/SLOT/CARD fields removed from -c are still printed
      in -d, where the legacy isPrintAddinfo detail blocks apply.

--------------------------------------------------------------------
1. Quick start (same as the legacy configuration guide)
--------------------------------------------------------------------
Edit config/config.properties:
    nameService      = NameService address
    userName         = northbound user
    passWord         = northbound password
    EMS              = EMS name (required for single-NE collection)
    ManagedElement   = NE id (required for single-NE collection)

Windows (CMD, from the directory containing run.bat):
    run.bat -c > 1.txt
Linux:
    chmod +x run.sh alarmReceive.sh
    ./run.sh -c > 1.txt

Open 1.txt to read the log.

--------------------------------------------------------------------
2. Commands
--------------------------------------------------------------------
  run.bat -c                       Full-network resource collection
  run.bat -d 294                   Single-NE resource collection
  run.bat -d                       Same, NE id taken from ManagedElement
  alarmReceive.bat                 Real-time alarm receiving (Ctrl+C to stop)
  alarmReceive.bat --duration 60   Receive for 60 seconds
  run.bat -s 0                     Alarm sync: all active alarms, EMS-wide
  run.bat -s 1                     Alarm sync: unacknowledged active alarms
  run.bat -status 0 -me 294        Legacy spelling, same as -s 0 -me 294
  run.bat -h                       Show help

On Linux replace run.bat with ./run.sh and alarmReceive.bat with
./alarmReceive.sh. With no arguments: single-NE detail when both EMS and
ManagedElement are set in config.properties, otherwise full-network
collection (legacy behaviour).

Resource verbosity (legacy isPrintAddinfo switch, now automatic):
  -d / -me <neId>, or ManagedElement set in config.properties
        -> detailed output. After the fixed lines, the additionalInfo blocks
           for managed elements, CHASSIS, SLOT, CARD, PORT and CXC are printed
           (same labels and order as ResourceTester.java).
  -c (full network, no NE id)
        -> brief output. Fixed lines only, no additionalInfo blocks.
  CTP (getAllCTPs) is ALWAYS brief, in both modes: the legacy class has no
  isPrintAddinfo block for CTP and this tool keeps it that way.
This replaces the hard-coded switch in the legacy class:
  //private static boolean isPrintAddinfo=true;
  private static boolean isPrintAddinfo=false;

--------------------------------------------------------------------
3. Two bundled JREs
--------------------------------------------------------------------
  jre/win/    Windows JRE 8 (x64)
  jre/linux/  Linux JRE 8 (x64)
run.bat uses jre/win/bin/java.exe, run.sh uses jre/linux/bin/java. Both fall
back to the system java only when the bundled JRE is missing. No JDK/JRE
installation is needed on site. A JDK 8 is required only to rebuild with
build.bat. Java 8 is mandatory (JacORB/CORBA and the bundled IDL stubs).

--------------------------------------------------------------------
4. Encoding
--------------------------------------------------------------------
  stringEncoding   AUTO (default, probes GBK then UTF-8) / GBK / UTF-8 / RAW
  outputEncoding   AUTO (default: GBK on Windows, UTF-8 on Linux) / GBK / UTF-8
Both can be overridden with -Dncia.stringEncoding=... and
-Dncia.outputEncoding=... (for example via JAVA_TOOL_OPTIONS).

--------------------------------------------------------------------
5. Legacy compatibility
--------------------------------------------------------------------
  config.properties 5 keys unchanged
  run.bat -c > 1.txt unchanged (and -c is now forwarded correctly)
  EMS + ManagedElement rule unchanged
  -status 0/1 [-me neId] unchanged
  filterCondition.properties format unchanged
  Legacy main classes com.test.notify.ResourceTester / AlarmReceiver /
  AlarmSync / TestNotifyChannel are kept as forwarding entry points.
  Client logic is identical for nview and rcview; manager names can be
  overridden with mgr.* keys in config.properties.

  Note: the legacy single-NE alarm sync also queried historical alarms via
  getAllHistoryAlarms. This tool keeps only the active-alarm query, but the
  printed event format is identical.

--------------------------------------------------------------------
6. Directory layout
--------------------------------------------------------------------
  run.bat / run.sh             platform launchers
  alarmReceive.bat / .sh       dedicated alarm-receive launchers
  config/                      configuration
  lib/                         jars (including ncia-tester.jar)
  jre/win, jre/linux           bundled JREs
  JacORB/etc/                  JacORB config
  src/                         source (UTF-8)
  build.bat                    rebuild script (JDK 8 required)

--------------------------------------------------------------------
7. Troubleshooting
--------------------------------------------------------------------
If a northbound call is rejected, the tool prints the server's own
explanation to stdout before the stack trace, for example:
    NORTHBOUND ERROR: errorReason=read db data error
    NORTHBOUND ERROR: exceptionType=EXCPT_INTERNAL_ERROR(1)
"read db data error" is a SERVER-side database problem: the ORB, the name
service and the EMS session were all established successfully, but the NMS
could not read its resource database. Check the NMS database service and
data synchronisation, or point nameService at a healthy server. It is not a
client-side defect.

To test against a different server without editing config.properties, pass
the JVM property -Dncia.nameService=corbaloc::<host>:<port>/StandardNS/
NameServer-POA/_root (it overrides the value in the config file).

With no arguments the tool runs single-NE detail only when BOTH EMS and
ManagedElement are set in config.properties; otherwise it runs full-network
collection. Use -d <neId> explicitly for a single NE.
