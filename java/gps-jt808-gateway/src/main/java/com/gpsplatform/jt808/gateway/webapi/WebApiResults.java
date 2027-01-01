package com.gpsplatform.jt808.gateway.webapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.gpsplatform.jt808.gateway.message.TransmitAddressFilter;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.JT808Session;
import java.time.format.DateTimeFormatter;

/** WebApi 的请求和响应结构，字段名与顺序同 C# 版。 */
final class WebApiResults {

    private WebApiResults() {}

    @JsonPropertyOrder({"Message", "Code", "Data"})
    record Result(@JsonProperty("Message") String message, @JsonProperty("Code") int code,
            @JsonProperty("Data") Object data) {

        static Result ok(Object data) {
            return new Result(null, 200, data);
        }

        static Result failed(String message) {
            return new Result(message, 200, false);
        }
    }

    @JsonPropertyOrder({"LastActiveTime", "StartTime", "TerminalPhoneNo", "RemoteAddressIP"})
    record SessionInfo(@JsonProperty("LastActiveTime") String lastActiveTime,
            @JsonProperty("StartTime") String startTime,
            @JsonProperty("TerminalPhoneNo") String terminalPhoneNo,
            @JsonProperty("RemoteAddressIP") String remoteAddress) {

        /** 与 .NET 的往返格式一致，秒后固定 7 位小数。 */
        private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSxxx");

        static SessionInfo of(JT808Session session) {
            return new SessionInfo(TIME.format(session.lastActiveTime()), TIME.format(session.startTime()),
                    session.terminalPhoneNo(), TransmitAddressFilter.format(session.remoteAddress()));
        }
    }

    @JsonPropertyOrder({"MsgSuccessCount", "MsgFailCount"})
    record Counter(@JsonProperty("MsgSuccessCount") long success, @JsonProperty("MsgFailCount") long fail) {

        static Counter of(GatewayMetrics metrics) {
            return new Counter(metrics.successCount(), metrics.failCount());
        }
    }

    /** 单位为 KB。 */
    @JsonPropertyOrder({"TotalReceiveSize", "TotalSendSize"})
    record Traffic(@JsonProperty("TotalReceiveSize") double received, @JsonProperty("TotalSendSize") double sent) {

        static Traffic of(GatewayMetrics metrics) {
            return new Traffic(metrics.receivedBytes() / 1024.0, metrics.sentBytes() / 1024.0);
        }
    }

    record SendRequest(@JsonProperty("TerminalPhoneNo") String terminalPhoneNo, @JsonProperty("Data") byte[] data) {}

    record Address(@JsonProperty("Host") String host, @JsonProperty("Port") int port) {

        String key() {
            return host.indexOf(':') >= 0 && !host.startsWith("[") ? "[" + host + "]:" + port : host + ":" + port;
        }
    }
}
