package com.raisecom.ncia.tester;

import globaldefs.NameAndStringValue_T;
import globaldefs.NameAndStringValue_THelper;
import globaldefs.NamingAttributes_THelper;
import notifications.AcknowledgeIndication_THelper;
import notifications.NVList_THelper;
import notifications.NameAndAnyValue_T;
import notifications.ObjectTypeQualifier_THelper;
import notifications.PerceivedSeverity_THelper;
import org.omg.CORBA.Any;
import org.omg.CORBA.TCKind;
import org.omg.CosNotification.EventHeader;
import org.omg.CosNotification.FixedEventHeader;
import org.omg.CosNotification.Property;
import org.omg.CosNotification.StructuredEvent;

/**
 * Alarm event decoder.
 *
 * Format is copied verbatim from
 * NCIA_ALARM/src/com/raisecom/ncia/nms/demo/AlarmReceiver.java
 * (interpreteAlarm + getAnyValue). Both real-time receiving and alarm sync
 * use this one format, so output is identical on Chinese and English OSes.
 * CORBA strings go through Codec instead of Utility.decoding(), so the text
 * never depends on the platform default charset.
 */
public final class AlarmDecoder {

    private final Out out;
    private final Codec codec;

    public AlarmDecoder(Out out, Codec codec) {
        this.out = out;
        this.codec = codec;
    }

    public void interpreteAlarm(StructuredEvent alarm) {
        if (alarm == null) {
            return;
        }
        String notifyId = "";
        try {
            notifyId = alarm.filterable_data[0].value.extract_string();
        } catch (Exception ignore) {
        }

        out.line("接收到新的事件" + notifyId + ",开始解析<<");
        out.line("\t事件头部信息:");

        EventHeader header = alarm.header;
        out.line("\t固定头部信息:");
        FixedEventHeader fixedHeader = header == null ? null : header.fixed_header;
        out.line("\t\t事件域\t\t事件类型\t事件名称");
        if (fixedHeader != null && fixedHeader.event_type != null) {
            out.line("\t\t" + Codec.safe(fixedHeader.event_type.domain_name)
                    + "\t" + Codec.safe(fixedHeader.event_type.type_name)
                    + "\t" + Codec.safe(fixedHeader.event_name));
        } else {
            out.line("\t\t\t\t");
        }

        out.line("\t可变头部信息:");
        out.line("\t\t属性名\t\t属性值");
        Property[] props = header == null ? null : header.variable_header;
        if (props != null) {
            for (int i = 0; i < props.length; i++) {
                out.line("\t\t" + Codec.safe(props[i].name) + "\t");
                getAnyValue(props[i].value);
            }
        }

        out.line("\t事件的主要内容:");
        out.line("\t\t属性名\t\t属性值");
        Property[] propList = alarm.filterable_data;
        if (propList != null) {
            for (int i = 0; i < propList.length; i++) {
                out.print("\t\t" + Codec.safe(propList[i].name) + "   \t");
                getAnyValue(propList[i].value);
            }
        }

        out.line(">>解析事件" + notifyId + "完毕");
        out.line("");
        out.flush();
    }

    /** Same switch as AlarmReceiver.getAnyValue(), including the "VAlue" typo. */
    public void getAnyValue(Any a) {
        if (a == null) {
            out.line("");
            return;
        }
        try {
            int kind = a.type().kind().value();
            String typeName;
            switch (kind) {
                case TCKind._tk_char:
                    out.line(String.valueOf(a.extract_char()));
                    break;
                case TCKind._tk_long:
                    out.line(String.valueOf(a.extract_long()));
                    break;
                case TCKind._tk_longlong:
                    out.line(String.valueOf(a.extract_longlong()));
                    break;
                case TCKind._tk_short:
                    out.line(String.valueOf(a.extract_short()));
                    break;
                case TCKind._tk_double:
                    out.line(String.valueOf(a.extract_double()));
                    break;
                case TCKind._tk_float:
                    out.line(String.valueOf(a.extract_float()));
                    break;
                case TCKind._tk_string:
                    out.line(codec.decode(a.extract_string()));
                    break;
                case TCKind._tk_wstring:
                    out.line(codec.decode(a.extract_wstring()));
                    break;
                case TCKind._tk_boolean:
                    out.line(String.valueOf(a.extract_boolean()));
                    break;
                case TCKind._tk_alias:
                    typeName = a.type().name();
                    if ("ObjectTypeQualifier_T".equals(typeName)) {
                        out.line(String.valueOf(ObjectTypeQualifier_THelper.extract(a)));
                    } else if ("NamingAttributes_T".equals(typeName)) {
                        NameAndStringValue_T[] tmp = NamingAttributes_THelper.extract(a);
                        if (tmp.length > 0) {
                            out.line("Name=" + Codec.safe(tmp[0].name) + ",Value="
                                    + codec.decode(Codec.safe(tmp[0].value)));
                            for (int i = 1; i < tmp.length; i++) {
                                out.line("\t\t\t\t" + "Name=" + Codec.safe(tmp[i].name)
                                        + ",Value=" + Codec.safe(tmp[i].value));
                            }
                        }
                    } else if ("NVList_T".equals(typeName)) {
                        NameAndAnyValue_T[] tmp = NVList_THelper.extract(a);
                        if (tmp.length > 0) {
                            out.print("Name=" + Codec.safe(tmp[0].name) + ",Value=");
                            getAnyValue(tmp[0].value);
                            for (int i = 1; i < tmp.length; i++) {
                                out.print("\t\t\t\t" + "Name=" + Codec.safe(tmp[i].name) + ",Value=");
                                getAnyValue(tmp[i].value);
                            }
                        }
                    }
                    break;
                case TCKind._tk_enum:
                case TCKind._tk_struct:
                case TCKind._tk_union:
                    typeName = a.type().name();
                    if ("NameAndStringValue_T".equals(typeName)) {
                        NameAndStringValue_T tmp = NameAndStringValue_THelper.extract(a);
                        out.line("Name=" + Codec.safe(tmp.name) + ",VAlue=" + Codec.safe(tmp.value));
                    } else if ("PerceivedSeverity_T".equals(typeName)) {
                        out.line(String.valueOf(PerceivedSeverity_THelper.extract(a).value()));
                    } else if ("AcknowledgeIndication_T".equals(typeName)) {
                        out.line(String.valueOf(AcknowledgeIndication_THelper.extract(a).value()));
                    }
                    break;
                default:
                    out.line(a.type().toString());
                    break;
            }
        } catch (Exception e) {
            e.printStackTrace(System.err);
        }
    }
}
