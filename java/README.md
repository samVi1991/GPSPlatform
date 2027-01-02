# GPSPlatform Java 版

`src/` 下 C# 工程的 Java 移植，使用 Java 21、Maven、Spring Boot 3.4 和 Netty 4.1。
报文应答、Kafka/RabbitMQ 消息、JWT 和 SignalR 协议与 C# 版兼容，两种语言的服务可以混合部署，逐个替换。

## 构建

```bash
cd java
mvn clean verify
```

测试不需要 Kafka 或 RabbitMQ。

## 工程对照

| C# 工程 | Java 模块 |
| --- | --- |
| JT808.Protocol（NuGet 包）中用到的部分 | `gps-jt808-protocol` |
| GPS.PubSub.Abstractions | `gps-pubsub-abstractions` |
| GPS.JT808PubSubToKafka | `gps-pubsub-kafka` |
| GPS.JT808PubSubToRabbitMQ | `gps-pubsub-rabbitmq` |
| GPS.Dispatcher.Abstractions、GPS.JT808SourcePackageDispatcher、GPS.JT808DeviceMonitoringDispatcher | `gps-dispatcher` |
| GPS.JT808.Gateway（含 JT808.DotNetty 的 TCP、UDP、WebApi） | `gps-jt808-gateway` |
| GPS.JT808NettyServer（旧网关） | `gps-jt808-netty-server` |
| JT808.MsgId0x0200Server、JT808.MsgId0x0200Services | `gps-location-service` |
| GPS.JT808SampleDeviceMonitoring | `gps-device-monitoring` |
| JT808.WebSocketServer | `gps-websocket-server` |
| GPS.GrpcProtocol、GPS.GrpcServiceBase、GPS.IdentityServer4GrpcServer | `gps-grpc-auth` |
| GPS.CoordinatesTransformation | `gps-coordinates` |
| GPS.Tools | `gps-tools` |
| GPS.PubSubs.Tests 中的示例程序 | `gps-samples` |

没有移植的内容：

- `GPS.Gateway.JT808SuperSocketServer`：根目录 README 提到了它，但仓库里没有代码。
- 鉴权服务的数据库实体和 DbContext：C# 里没有注册，写库代码也全部被注释掉了。

## 运行

可执行 jar 在各模块的 `target/` 下。

| 服务 | jar | 默认端口 |
| --- | --- | --- |
| 网关 | `gps-jt808-gateway-1.0.0-SNAPSHOT.jar` | TCP 12808、UDP 12818、WebApi 12828 |
| 旧网关 | `gps-jt808-netty-server-1.0.0-SNAPSHOT.jar` | TCP 6566 |
| 0x0200 服务 | `gps-location-service-1.0.0-SNAPSHOT-exec.jar` | 无 |
| 设备监控 | `gps-device-monitoring-1.0.0-SNAPSHOT.jar` | 无 |
| WebSocket 推送 | `gps-websocket-server-1.0.0-SNAPSHOT.jar` | 5000，演示页 `/alarm.html`、`/index_vue.html` |
| 鉴权 | `gps-grpc-auth-1.0.0-SNAPSHOT.jar` | 15500 |
| 消息队列示例 | `gps-samples-1.0.0-SNAPSHOT.jar` 加参数 `kafka`、`rabbit-producer` 或 `rabbit-consumer` | 无 |

默认配置取自 C# 的生产配置，地址是原作者的内网 IP，部署时需要覆盖。网关和旧网关的开发配置用
`--spring.profiles.active=development` 启用。常用环境变量：

| 环境变量 | 说明 |
| --- | --- |
| `GPS_KAFKA_BOOTSTRAP_SERVERS` | Kafka 地址 |
| `GPS_RABBITMQ_CONNECTION_STRING` | RabbitMQ 连接串（仅示例程序），格式同 EasyNetQ，如 `host=127.0.0.1;username=guest;password=guest` |
| `GPS_DISPATCHER_REMOTE_SERVERS` | 源包转发地址，多个以逗号隔开 |
| `GPS_JWT_SECRET_KEY` | JWT 密钥。默认值 `1111111111111111` 是公开的示例，**上线前必须更换** |
| `GPS_WEBSOCKET_ALLOWED_ORIGINS` | 允许跨域访问 WebSocket 服务的来源，默认全部 |
| `LOG_DIR` | 日志目录，默认 `./logs` |
| `LOG_LEVEL` | 两个网关的日志级别，默认 INFO；DEBUG 会记录每个报文，与 C# 版默认行为相同 |

例如：

```bash
GPS_KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092 \
GPS_DISPATCHER_REMOTE_SERVERS=127.0.0.1:9004 \
java -jar gps-jt808-gateway/target/gps-jt808-gateway-1.0.0-SNAPSHOT.jar
```

两个配置文件修改后不用重启，路径相对于启动目录：

- `config/remote-servers.json`：网关和旧网关的转发地址，格式 `{"RemoteServerOptions": {"RemoteServers": ["host:port"]}}`。
- `config/LogMonitioringOptions.json`：设备监控的点名设置，样例在 `gps-device-monitoring/config/`。

各服务目录下的 `.conf` 是 supervisor 配置。

## 与 C# 版的差异

### 修正的问题

- **Kafka 主题**：`jt808` 创建时就是 8 个分区。
- **源包转发**：目标首次连接失败也会重试，间隔逐步加长，最长 5 分钟；C# 版首次失败后不再连接。
- **分包消息**：能正确解析消息头；C# 版会解析失败。网关只按单个分包处理，不合并。
- **UDP 会话**：终端地址变化后更新会话；通过 WebApi 移除会话时只移除该终端，C# 版会关闭整个 UDP 监听。
- **WebSocket 推送**：消费 `UnificationPushToWebSocket`；C# 版误写成 `jt808`，会把原始报文推给浏览器。
- **WebSocket 鉴权**：`access_token` 为空时直接拒绝；C# 版返回 401 但仍继续处理请求。日志只记录 token 的前 8 位。
- **WebSocket 跨域**：返回请求方的 Origin；C# 版同时返回 `*` 和允许凭据，浏览器会拒绝。
- **演示页面**：C# 版缺少 SignalR 脚本和 `access_token`，也没有启用静态文件，无法使用。
- **旧网关空闲断开**：配置能生效；C# 版读错了配置节点，实际没有超时。
- **里程计算**：`GeoService` 的 C# 版把起点经度当成纬度使用，结果没有意义。
- **JWT**：日期样式的字符串 claim 原样返回；C# 版会多套一层引号。

### 有意保留的行为

- 网关不应答也不转存 0x0705 和 0x0801。C# 版写了处理方法，但没有注册。
- 网关不会向 `DeviceMonitoring` 主题写消息。C# 版也只提供了 `IDeviceMonitoringDispatcher`，没有任何地方调用，所以设备监控服务要等接入后才有数据。
- 0x0200 服务只记录日志，没有入库。
- WebSocket 服务只检查 `access_token` 是否为空，不校验内容。
- 同一终端重新建立 TCP 连接时不替换旧会话，要等旧连接断开。
- 旧网关的 `ip-white-list-disabled` 为 `true` 时才检查白名单，含义与名称相反。
- 刷新或校验失败（包括过期）时，鉴权服务统一返回 `Error`。

### 其他差异

- SignalR 只支持 WebSocket 传输，不支持 SSE 和长轮询。
- 网关的 `forwarding-remote-address` 修改后需要重启，也可以用 WebApi 增删。旧网关的白名单同样需要重启。
- WebApi 返回 500 时，`Message` 是异常描述，不是整个异常对象。
- RabbitMQ 和 Kafka 生产者都在单独的线程上发送。服务不可用时消息在内存里排队，最多 10 万条，超过后丢弃并记录日志。

## 与 C# 版对比

`parity/` 下的脚本对运行中的服务执行固定操作并记录结果，`parity/baseline/` 是 C# 版的记录。

```bash
# 网关：需要本机 Kafka 和空主题，网关刚启动，转发地址为 127.0.0.1:18849；等待是为了让网关连上转发地址
pip install confluent-kafka grpcio-tools
python3 parity/gateway_parity.py --forward-wait 20 --out /tmp/gateway.json
python3 parity/compare.py parity/baseline/gateway-csharp.json /tmp/gateway.json

# 鉴权：先由 proto 生成 Python 代码
python3 -m grpc_tools.protoc -Igps-grpc-auth/src/main/proto --python_out=/tmp --grpc_python_out=/tmp \
    IdentityServer4Service.proto ResultReply.proto
PYTHONPATH=/tmp python3 parity/auth_parity.py 15500 /tmp/auth.json
python3 parity/compare.py parity/baseline/auth-csharp.json /tmp/auth.json

# WebSocket：需要 npm install ws
node parity/signalr_parity.mjs http://127.0.0.1:5000 > /tmp/signalr.json
python3 parity/compare.py parity/baseline/signalr-csharp.json /tmp/signalr.json
```

坐标转换用 C# 版生成的 20 万组结果逐一核对，完全相同，其中 400 组保留在单元测试里。

以下 C# 工程在当前代码下无法编译（引用的接口已被删除），没有运行记录可以对比：

- `GPS.JT808NettyServer`、`JT808.MsgId0x0200Server`、`GPS.JT808SampleDeviceMonitoring`：按源码移植。
- `GPS.JT808PubSubToRabbitMQ`：用一个调用相同 EasyNetQ 3.3.0 接口、消息类型同名的 C# 程序核对，双向收发一致。
