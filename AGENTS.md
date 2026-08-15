# AGENTS.md

## Cursor Cloud specific instructions

GPS 车辆监控平台 — a JT808 (GPS/GNSS device protocol) vehicle-monitoring platform written in
C# on **.NET Core** (targets `netstandard2.0`, `netcoreapp2.1`, `netcoreapp2.2`). There is no
top-level solution; source lives under `src/` with three solutions: `GPS.Gateway.sln`,
`GPS.Grpc.sln`, `GPS.WebSocket.sln`.

### Toolchain (already installed in the VM snapshot)
- .NET Core SDKs **2.1.818** and **2.2.402** live in `~/.dotnet` and are on `PATH` via `~/.bashrc`
  (`DOTNET_ROOT=~/.dotnet`). Non-login shells may not source `~/.bashrc`; if `dotnet` is not found,
  run `export PATH="$HOME/.dotnet:$PATH"` or call `~/.dotnet/dotnet` directly.
- .NET Core 2.x does not run on Ubuntu 24.04 out of the box. Two system libs were installed to make
  it work: `libssl1.1` (NuGet/TLS) and `libicu66` (globalization). With `libicu66` present, no
  `DOTNET_SYSTEM_GLOBALIZATION_INVARIANT` flag is needed. If a future base image lacks these and
  `dotnet` FailFasts with "Couldn't find a valid ICU package" or "No usable version of libssl",
  either reinstall those libs or set `DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1` as a fallback.

### Repo state — several projects do NOT build (pre-existing, not an env problem)
The repo is in an incomplete / mid-refactor state. Do not assume a clean `dotnet build src/*.sln`.
- `GPS.Gateway.sln` contains an **unresolved git merge conflict** (`<<<<<<<`/`=======`/`>>>>>>>`) — it will not parse.
- `JT808.WebSocketServer`, `JT808.MsgId0x0200Server`, `GPS.JT808SampleDeviceMonitoring`,
  `GPS.JT808PubSubToRabbitMQ.Consumer` reference types that are **not defined anywhere**
  (`IConsumerFactory`, `ConsumerFactory`, `PubSubConstants`) → compile error CS0246.
- `GPS.JT808NettyServer` fails restore with **NU1605** package-downgrade errors.
Build individual known-good projects rather than whole solutions.

### Known-good build / test / run targets
- Tests: `dotnet test src/GPS.CoordinatesTransformation/GPS.CoordinatesTransformation.Test`
- gRPC auth server (self-contained, no external deps): build `src/GPS.IdentityServer4/GPS.IdentityServer4GrpcServer`,
  then run the built dll with a required env arg: `dotnet GPS.IdentityServer4GrpcServer.dll ASPNETCORE_ENVIRONMENT=Development` (listens on `0.0.0.0:15500`).
  Its client tests (`src/GPS.IdentityServer4/GPS.IdentityServer4GrpcClient`) do a real gRPC round-trip against it.
- `GPS.JT808.Gateway` builds. It needs a positional arg like `Environment=Development` and is run from
  its build output dir (it loads `Configs/nlog.unix.config` and `appsettings.*.json` relative to the binary).
  Caveat: on this VM the DotNetty **UDP libuv bind fails** at startup and crashes the process, so it does
  not currently run end-to-end here.

### External services
Full device→Kafka→WebSocket pipeline needs **Kafka / Zookeeper** (and optionally **RabbitMQ**), which
are NOT installed. Apps that publish/consume (gateways, WebSocket server) will log connection errors to
the hard-coded broker IPs in `appsettings*.json`. The gRPC auth server and the CoordinatesTransformation
tests are fully self-contained and need no external services.
