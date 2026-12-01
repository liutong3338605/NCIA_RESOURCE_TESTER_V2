NCIA Northbound Tester V2 - 报文样例索引 / Sample Output Index
================================================================
生成时间 / Generated : 2026-12-01 09:43 ~ 09:57
目标 CORBA 服务      : 10.200.206.96:9315
                       （Windows 与 Linux 双端均连接此服务 / both platforms connect to this server）
配置文件             : config/config.properties
                       nameService=corbaloc::10.200.206.96:9315/StandardNS/NameServer-POA/_root
                       userName=administrator / passWord=ncia
                       EMS、ManagedElement 均注释；未指定 -d/-me 时走全量

运行环境 / Environment:
  Windows 10 Pro 21H2 (172.16.46.35) + 自带 jre/win  (JRE 8)
  Linux   CentOS 7    (10.200.206.96)  + 自带 jre/linux (JRE 8)

编码 / Encoding:
  下面 12 个文件统一为 UTF-8。测试时设置了
      JAVA_TOOL_OPTIONS=-Dncia.outputEncoding=UTF-8
  （见工程 README 第 4 节；程序默认 Windows=GBK / Linux=UTF-8，可按需去掉该变量）。
  每个文件只含 stdout；stderr 仅有 JVM 的 "Picked up JAVA_TOOL_OPTIONS" 提示，未混入报文。

--------------------------------------------------------------------
一、6 个测试项与复现命令 / Test items and commands
--------------------------------------------------------------------
编号  测试项                                      Windows                          Linux
01    Full-network resource collection          run.bat -c                      ./run.sh -c
02    Single-NE resource collection (neid 294)  run.bat -d 294                  ./run.sh -d 294
03    Real-time alarm receiving                 alarmReceive.bat --duration 30  ./alarmReceive.sh --duration 30
04    Alarm sync: all active alarms, EMS-wide   run.bat -s 0                    ./run.sh -s 0
05    Alarm sync: unacknowledged active alarms  run.bat -s 1                    ./run.sh -s 1
06    同步单个网元的活动告警 (neid 294)           run.bat -s 0 -me 294            ./run.sh -s 0 -me 294

--------------------------------------------------------------------
二、文件清单 / Files (12 stdout captures, nothing trimmed)
--------------------------------------------------------------------
文件                                          行数    事件数  RC  说明
win_01_full_network_resource.txt               13351   -       0   全网简略资源
linux_01_full_network_resource.txt             13351   -       0   同上（Linux）
win_02_single_ne_resource_294.txt              98900   -       0   网元 294 详细资源
linux_02_single_ne_resource_294.txt            98899   -       0   同上（Linux）
win_03_realtime_alarm_receive.txt                618   13      0   30 秒实时接收
linux_03_realtime_alarm_receive.txt               170    5      0   同上（Linux）
win_04_alarm_sync_all_active.txt                7931  152      0   EMS 全部活动告警
linux_04_alarm_sync_all_active.txt               8035  154      0   同上（Linux）
win_05_alarm_sync_unack_active.txt               8035  154      0   EMS 未确认活动告警
linux_05_alarm_sync_unack_active.txt              7931  152      0   同上（Linux）
win_06_alarm_sync_single_ne_294.txt               795   15      0   网元 294 活动告警
linux_06_alarm_sync_single_ne_294.txt              795   15      0   同上（Linux）

--------------------------------------------------------------------
三、校验结论 / Verification
--------------------------------------------------------------------
[OK] 12 次运行 exit code 全部为 0。
[OK] 12 个文件中 Exception / NORTHBOUND ERROR / 全角冒号 U+FF1A /
     [jacorb 框架噪声 出现次数均为 0。
[OK] 分节标题核对，确认各命令调用了正确的北向接口：
     01 -> NmsSession_Impl x5 / IOR: x10 / Session is alive ! x6 /
           4 条阶段成功提示 / 2 条批处理提示
     02 -> 详细 additionalInfo 块（CHASSIS/SLOT/CARD/PORT/CXC），CTP 恒简略
     03 -> "in the function StructuredPushConsumerImpl ." + 真实推送事件
           （Windows 13 个 / Linux 5 个，含 NT_HEARTBEAT）
     04 -> getAllEMSAndMEActiveAlarms started / end
     05 -> getAllEMSAndMEUnacknowledgedActiveAlarms started / end
     06 -> getAllActiveAlarms with neid:294started / finished
[OK] 资源输出标签全英文、冒号全半角 ":"；告警事件头中文固定行是照搬
     NCIA_ALARM/src/com/raisecom/ncia/nms/demo/AlarmReceiver.java 的基准格式，
     按设计保留中文。

--------------------------------------------------------------------
四、双端不逐行相同的原因 / Why the two platforms are not byte-identical
--------------------------------------------------------------------
全部为运行时数据差异，格式层面完全一致：
1) 首行是 user.dir：Windows 为 G:\WorkSpace_NCIA\NCIA_RESOURCE_TESTER_V2，
   Linux 为 /tmp/ncia-tester-v2。
2) IOR 行：每次会话的 CORBA 主机/端口/对象 key 不同（01 差 10 行，02/06 差 4 行）。
3) "Session is alive !" 是服务端心跳回调，时机随机；02 中 Windows 比 Linux 多 1 行
   （98900 vs 98899），因此总行数差 1。
4) 03 实时告警：30 秒窗口内收到的推送事件不同，属预期行为。
5) 04/05 告警同步：现场活动/未确认告警在 Windows(约 09:46) 与 Linux(约 09:53)
   两次测试之间动态变化（事件数 152/154 与 154/152 互换）。两端调用的接口、
   分节标题与打印格式完全一致，差异只是服务端实时数据。
6) 06 单网元告警同步：两端均为 15 个事件 / 795 行，一致。

--------------------------------------------------------------------
五、使用说明 / Notes
--------------------------------------------------------------------
* 每个文件都是原始 stdout 重定向结果，未裁剪、未改写。
* 复现时在工程根目录执行上表命令；换服务器用
  -Dncia.nameService=corbaloc::<host>:<port>/StandardNS/NameServer-POA/_root
  覆盖即可，不必修改配置文件。
* 03 若需更长观察窗口，把 --duration 30 改成 --duration 60 等；直接运行
  alarmReceive.bat / alarmReceive.sh（不带 --duration）则持续到 Ctrl+C。
* 资源输出：-c 为简略，-d / -me 为详细，CTP 两种模式都只打印简略信息。
