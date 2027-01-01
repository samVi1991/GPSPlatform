package com.gpsplatform.jt808.gateway.message;

import com.gpsplatform.jt808.protocol.JT808Header;
import com.gpsplatform.jt808.protocol.JT808Message;
import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.jt808.protocol.JT808ReplyFactory;
import com.gpsplatform.pubsub.JT808Producer;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 把需要处理的上行消息原样写入消息队列，并生成应答。TCP 与 UDP 共用。 */
public class JT808MessageHandler {

    private static final Logger log = LoggerFactory.getLogger(JT808MessageHandler.class);

    private final JT808Producer producer;
    private final JT808ReplyFactory replies;

    public JT808MessageHandler(JT808Producer producer, JT808ReplyFactory replies) {
        this.producer = producer;
        this.replies = replies;
    }

    /** @return 应答报文，不需要应答时为 null */
    public byte[] handle(JT808Message message) {
        JT808Header header = message.header();
        return switch (header.msgId()) {
            case JT808MsgId.TERMINAL_GENERAL_REPLY -> {
                publish(message);
                yield null;
            }
            case JT808MsgId.TERMINAL_REGISTER -> {
                publish(message);
                yield replies.registerReply(header);
            }
            case JT808MsgId.HEARTBEAT,
                    JT808MsgId.TERMINAL_LOGOUT,
                    JT808MsgId.TERMINAL_AUTH,
                    JT808MsgId.LOCATION_REPORT,
                    JT808MsgId.LOCATION_BATCH_UPLOAD,
                    JT808MsgId.UPLINK_PASS_THROUGH -> {
                publish(message);
                yield replies.generalReply(header);
            }
            // C# 版虽然写了 0x0705 和 0x0801 的处理方法，但没有注册到路由，实际同样不处理。
            default -> null;
        };
    }

    private void publish(JT808Message message) {
        JT808Header header = message.header();
        if (log.isDebugEnabled()) {
            log.debug("{} {}", header, HexFormat.of().withUpperCase().formatHex(message.original()));
        }
        producer.produce(JT808MsgId.toKey(header.msgId()), header.terminalPhoneNo(), message.original());
    }
}
