package com.gpsplatform.jt808.gateway.webapi;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.gpsplatform.jt808.gateway.message.TransmitAddressFilter;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.JT808Session;
import com.gpsplatform.jt808.gateway.session.TcpSessionManager;
import com.gpsplatform.jt808.gateway.session.UdpSessionManager;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.Address;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.Counter;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.Result;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.SendRequest;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.SessionInfo;
import com.gpsplatform.jt808.gateway.webapi.WebApiResults.Traffic;
import io.netty.buffer.Unpooled;
import io.netty.channel.socket.DatagramPacket;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/** 网关的管理接口。按完整 URI 匹配，不区分请求方法。 */
@Component
public class WebApiRoutes {

    private static final Logger log = LoggerFactory.getLogger(WebApiRoutes.class);
    private static final String PREFIX = "/jt808api";

    @FunctionalInterface
    private interface Route {
        Object handle(String body) throws Exception;
    }

    private final ObjectMapper mapper = JsonMapper.builder()
            .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();
    private final Map<String, Route> routes = new HashMap<>();

    private final TcpSessionManager tcpSessions;
    private final UdpSessionManager udpSessions;
    private final GatewayMetrics tcpMetrics;
    private final GatewayMetrics udpMetrics;
    private final TransmitAddressFilter transmitFilter;

    public WebApiRoutes(TcpSessionManager tcpSessions, UdpSessionManager udpSessions,
            @Qualifier("tcpMetrics") GatewayMetrics tcpMetrics, @Qualifier("udpMetrics") GatewayMetrics udpMetrics,
            TransmitAddressFilter transmitFilter) {
        this.tcpSessions = tcpSessions;
        this.udpSessions = udpSessions;
        this.tcpMetrics = tcpMetrics;
        this.udpMetrics = udpMetrics;
        this.transmitFilter = transmitFilter;

        get("/SystemCollect/Get", SystemInfo::collect);
        get("/Tcp/GetAtomicCounter", () -> Result.ok(Counter.of(tcpMetrics)));
        get("/Tcp/Traffic/Get", () -> Traffic.of(tcpMetrics));
        get("/Tcp/Session/GetAll", () -> Result.ok(describe(tcpSessions.getAll())));
        post("/Tcp/Session/RemoveByTerminalPhoneNo", this::removeTcpSession);
        post("/Tcp/UnificationSend", body -> sendTcp(mapper.readValue(body, SendRequest.class)));
        get("/Tcp/Transmit/GetAll", () -> Result.ok(transmitFilter.getAll()));
        post("/Tcp/Transmit/Add", body -> Result.ok(transmitFilter.add(readAddress(body))));
        post("/Tcp/Transmit/Remove", body -> removeTransmitAddress(readAddress(body)));
        get("/Udp/GetAtomicCounter", () -> Result.ok(Counter.of(udpMetrics)));
        get("/Udp/Traffic/Get", () -> Traffic.of(udpMetrics));
        get("/Udp/Session/GetAll", () -> Result.ok(describe(udpSessions.getAll())));
        post("/Udp/Session/RemoveByTerminalPhoneNo", this::removeUdpSession);
        post("/Udp/UnificationSend", body -> sendUdp(mapper.readValue(body, SendRequest.class)));
    }

    /** @return UTF-8 编码的 JSON */
    public byte[] handle(String uri, String body) {
        Route route = routes.get(uri);
        if (route == null) {
            return toJson(new Result("没有该服务", 404, "没有该服务"));
        }
        try {
            return toJson(route.handle(body));
        } catch (Exception e) {
            log.error("处理 {} 失败", uri, e);
            return toJson(new Result(e.toString(), 500, e.getMessage()));
        }
    }

    private void get(String path, Supplier<Object> supplier) {
        routes.put(PREFIX + path, body -> supplier.get());
    }

    private void post(String path, Route route) {
        routes.put(PREFIX + path, body ->
                body.isEmpty() ? new Result("内容为空", 201, "Content Empty") : route.handle(body));
    }

    private Result sendTcp(SendRequest request) {
        JT808Session session = tcpSessions.get(request.terminalPhoneNo());
        if (session == null) {
            return Result.failed("offline");
        }
        if (tcpSessions.isShared(session.channel())) {
            return Result.failed("not support transmit data send.");
        }
        tcpMetrics.sent(request.data().length);
        session.channel().writeAndFlush(Unpooled.wrappedBuffer(request.data()));
        return Result.ok(true);
    }

    private Result sendUdp(SendRequest request) {
        JT808Session session = udpSessions.get(request.terminalPhoneNo());
        if (session == null) {
            return Result.failed("offline");
        }
        udpMetrics.sent(request.data().length);
        session.channel().writeAndFlush(
                new DatagramPacket(Unpooled.wrappedBuffer(request.data()), session.remoteAddress()));
        return Result.ok(true);
    }

    private Result removeTcpSession(String terminalPhoneNo) {
        JT808Session session = tcpSessions.remove(terminalPhoneNo);
        if (session != null) {
            session.channel().close();
        }
        return Result.ok(true);
    }

    /** C# 版在这里会关闭所有终端共用的 UDP 监听通道，之后网关不再接收 UDP 数据；这里只移除会话。 */
    private Result removeUdpSession(String terminalPhoneNo) {
        udpSessions.remove(terminalPhoneNo);
        return Result.ok(true);
    }

    private Result removeTransmitAddress(String address) {
        return transmitFilter.isConfigured(address)
                ? Result.failed("不能删除服务器配置的地址")
                : Result.ok(transmitFilter.remove(address));
    }

    private String readAddress(String body) throws JsonProcessingException {
        return mapper.readValue(body, Address.class).key();
    }

    private static List<SessionInfo> describe(Collection<JT808Session> sessions) {
        return sessions.stream().map(SessionInfo::of).toList();
    }

    private byte[] toJson(Object value) {
        try {
            return mapper.writeValueAsBytes(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
