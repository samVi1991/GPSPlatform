package com.gpsplatform.grpc.proto;

import static io.grpc.MethodDescriptor.generateFullMethodName;

/**
 */
@javax.annotation.Generated(
    value = "by gRPC proto compiler (version 1.68.1)",
    comments = "Source: IdentityServer4Service.proto")
@io.grpc.stub.annotations.GrpcGenerated
public final class IdentityServer4ServiceGrpcGrpc {

  private IdentityServer4ServiceGrpcGrpc() {}

  public static final java.lang.String SERVICE_NAME = "GPS.IdentityServer4GrpcServiceBase.IdentityServer4ServiceGrpc";

  // Static method descriptors that strictly reflect the proto.
  private static volatile io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.GenerateTokenRequest,
      com.gpsplatform.grpc.proto.GenerateTokenReply> getGenerateTokenMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "GenerateToken",
      requestType = com.gpsplatform.grpc.proto.GenerateTokenRequest.class,
      responseType = com.gpsplatform.grpc.proto.GenerateTokenReply.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.GenerateTokenRequest,
      com.gpsplatform.grpc.proto.GenerateTokenReply> getGenerateTokenMethod() {
    io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.GenerateTokenRequest, com.gpsplatform.grpc.proto.GenerateTokenReply> getGenerateTokenMethod;
    if ((getGenerateTokenMethod = IdentityServer4ServiceGrpcGrpc.getGenerateTokenMethod) == null) {
      synchronized (IdentityServer4ServiceGrpcGrpc.class) {
        if ((getGenerateTokenMethod = IdentityServer4ServiceGrpcGrpc.getGenerateTokenMethod) == null) {
          IdentityServer4ServiceGrpcGrpc.getGenerateTokenMethod = getGenerateTokenMethod =
              io.grpc.MethodDescriptor.<com.gpsplatform.grpc.proto.GenerateTokenRequest, com.gpsplatform.grpc.proto.GenerateTokenReply>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "GenerateToken"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.GenerateTokenRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.GenerateTokenReply.getDefaultInstance()))
              .setSchemaDescriptor(new IdentityServer4ServiceGrpcMethodDescriptorSupplier("GenerateToken"))
              .build();
        }
      }
    }
    return getGenerateTokenMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.VerifyTokenRequest,
      com.gpsplatform.grpc.proto.VerifyTokenReply> getVerifyTokenMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "VerifyToken",
      requestType = com.gpsplatform.grpc.proto.VerifyTokenRequest.class,
      responseType = com.gpsplatform.grpc.proto.VerifyTokenReply.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.VerifyTokenRequest,
      com.gpsplatform.grpc.proto.VerifyTokenReply> getVerifyTokenMethod() {
    io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.VerifyTokenRequest, com.gpsplatform.grpc.proto.VerifyTokenReply> getVerifyTokenMethod;
    if ((getVerifyTokenMethod = IdentityServer4ServiceGrpcGrpc.getVerifyTokenMethod) == null) {
      synchronized (IdentityServer4ServiceGrpcGrpc.class) {
        if ((getVerifyTokenMethod = IdentityServer4ServiceGrpcGrpc.getVerifyTokenMethod) == null) {
          IdentityServer4ServiceGrpcGrpc.getVerifyTokenMethod = getVerifyTokenMethod =
              io.grpc.MethodDescriptor.<com.gpsplatform.grpc.proto.VerifyTokenRequest, com.gpsplatform.grpc.proto.VerifyTokenReply>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "VerifyToken"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.VerifyTokenRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.VerifyTokenReply.getDefaultInstance()))
              .setSchemaDescriptor(new IdentityServer4ServiceGrpcMethodDescriptorSupplier("VerifyToken"))
              .build();
        }
      }
    }
    return getVerifyTokenMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.RefreshTokenRequest,
      com.gpsplatform.grpc.proto.RefreshTokenReply> getRefreshTokenMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "RefreshToken",
      requestType = com.gpsplatform.grpc.proto.RefreshTokenRequest.class,
      responseType = com.gpsplatform.grpc.proto.RefreshTokenReply.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.RefreshTokenRequest,
      com.gpsplatform.grpc.proto.RefreshTokenReply> getRefreshTokenMethod() {
    io.grpc.MethodDescriptor<com.gpsplatform.grpc.proto.RefreshTokenRequest, com.gpsplatform.grpc.proto.RefreshTokenReply> getRefreshTokenMethod;
    if ((getRefreshTokenMethod = IdentityServer4ServiceGrpcGrpc.getRefreshTokenMethod) == null) {
      synchronized (IdentityServer4ServiceGrpcGrpc.class) {
        if ((getRefreshTokenMethod = IdentityServer4ServiceGrpcGrpc.getRefreshTokenMethod) == null) {
          IdentityServer4ServiceGrpcGrpc.getRefreshTokenMethod = getRefreshTokenMethod =
              io.grpc.MethodDescriptor.<com.gpsplatform.grpc.proto.RefreshTokenRequest, com.gpsplatform.grpc.proto.RefreshTokenReply>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "RefreshToken"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.RefreshTokenRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.gpsplatform.grpc.proto.RefreshTokenReply.getDefaultInstance()))
              .setSchemaDescriptor(new IdentityServer4ServiceGrpcMethodDescriptorSupplier("RefreshToken"))
              .build();
        }
      }
    }
    return getRefreshTokenMethod;
  }

  /**
   * Creates a new async stub that supports all call types for the service
   */
  public static IdentityServer4ServiceGrpcStub newStub(io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcStub>() {
        @java.lang.Override
        public IdentityServer4ServiceGrpcStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new IdentityServer4ServiceGrpcStub(channel, callOptions);
        }
      };
    return IdentityServer4ServiceGrpcStub.newStub(factory, channel);
  }

  /**
   * Creates a new blocking-style stub that supports unary and streaming output calls on the service
   */
  public static IdentityServer4ServiceGrpcBlockingStub newBlockingStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcBlockingStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcBlockingStub>() {
        @java.lang.Override
        public IdentityServer4ServiceGrpcBlockingStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new IdentityServer4ServiceGrpcBlockingStub(channel, callOptions);
        }
      };
    return IdentityServer4ServiceGrpcBlockingStub.newStub(factory, channel);
  }

  /**
   * Creates a new ListenableFuture-style stub that supports unary calls on the service
   */
  public static IdentityServer4ServiceGrpcFutureStub newFutureStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcFutureStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<IdentityServer4ServiceGrpcFutureStub>() {
        @java.lang.Override
        public IdentityServer4ServiceGrpcFutureStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new IdentityServer4ServiceGrpcFutureStub(channel, callOptions);
        }
      };
    return IdentityServer4ServiceGrpcFutureStub.newStub(factory, channel);
  }

  /**
   */
  public interface AsyncService {

    /**
     */
    default void generateToken(com.gpsplatform.grpc.proto.GenerateTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.GenerateTokenReply> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getGenerateTokenMethod(), responseObserver);
    }

    /**
     */
    default void verifyToken(com.gpsplatform.grpc.proto.VerifyTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.VerifyTokenReply> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getVerifyTokenMethod(), responseObserver);
    }

    /**
     */
    default void refreshToken(com.gpsplatform.grpc.proto.RefreshTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.RefreshTokenReply> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getRefreshTokenMethod(), responseObserver);
    }
  }

  /**
   * Base class for the server implementation of the service IdentityServer4ServiceGrpc.
   */
  public static abstract class IdentityServer4ServiceGrpcImplBase
      implements io.grpc.BindableService, AsyncService {

    @java.lang.Override public final io.grpc.ServerServiceDefinition bindService() {
      return IdentityServer4ServiceGrpcGrpc.bindService(this);
    }
  }

  /**
   * A stub to allow clients to do asynchronous rpc calls to service IdentityServer4ServiceGrpc.
   */
  public static final class IdentityServer4ServiceGrpcStub
      extends io.grpc.stub.AbstractAsyncStub<IdentityServer4ServiceGrpcStub> {
    private IdentityServer4ServiceGrpcStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected IdentityServer4ServiceGrpcStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new IdentityServer4ServiceGrpcStub(channel, callOptions);
    }

    /**
     */
    public void generateToken(com.gpsplatform.grpc.proto.GenerateTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.GenerateTokenReply> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getGenerateTokenMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void verifyToken(com.gpsplatform.grpc.proto.VerifyTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.VerifyTokenReply> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getVerifyTokenMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void refreshToken(com.gpsplatform.grpc.proto.RefreshTokenRequest request,
        io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.RefreshTokenReply> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getRefreshTokenMethod(), getCallOptions()), request, responseObserver);
    }
  }

  /**
   * A stub to allow clients to do synchronous rpc calls to service IdentityServer4ServiceGrpc.
   */
  public static final class IdentityServer4ServiceGrpcBlockingStub
      extends io.grpc.stub.AbstractBlockingStub<IdentityServer4ServiceGrpcBlockingStub> {
    private IdentityServer4ServiceGrpcBlockingStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected IdentityServer4ServiceGrpcBlockingStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new IdentityServer4ServiceGrpcBlockingStub(channel, callOptions);
    }

    /**
     */
    public com.gpsplatform.grpc.proto.GenerateTokenReply generateToken(com.gpsplatform.grpc.proto.GenerateTokenRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getGenerateTokenMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.gpsplatform.grpc.proto.VerifyTokenReply verifyToken(com.gpsplatform.grpc.proto.VerifyTokenRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getVerifyTokenMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.gpsplatform.grpc.proto.RefreshTokenReply refreshToken(com.gpsplatform.grpc.proto.RefreshTokenRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getRefreshTokenMethod(), getCallOptions(), request);
    }
  }

  /**
   * A stub to allow clients to do ListenableFuture-style rpc calls to service IdentityServer4ServiceGrpc.
   */
  public static final class IdentityServer4ServiceGrpcFutureStub
      extends io.grpc.stub.AbstractFutureStub<IdentityServer4ServiceGrpcFutureStub> {
    private IdentityServer4ServiceGrpcFutureStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected IdentityServer4ServiceGrpcFutureStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new IdentityServer4ServiceGrpcFutureStub(channel, callOptions);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.gpsplatform.grpc.proto.GenerateTokenReply> generateToken(
        com.gpsplatform.grpc.proto.GenerateTokenRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getGenerateTokenMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.gpsplatform.grpc.proto.VerifyTokenReply> verifyToken(
        com.gpsplatform.grpc.proto.VerifyTokenRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getVerifyTokenMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.gpsplatform.grpc.proto.RefreshTokenReply> refreshToken(
        com.gpsplatform.grpc.proto.RefreshTokenRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getRefreshTokenMethod(), getCallOptions()), request);
    }
  }

  private static final int METHODID_GENERATE_TOKEN = 0;
  private static final int METHODID_VERIFY_TOKEN = 1;
  private static final int METHODID_REFRESH_TOKEN = 2;

  private static final class MethodHandlers<Req, Resp> implements
      io.grpc.stub.ServerCalls.UnaryMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ServerStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ClientStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.BidiStreamingMethod<Req, Resp> {
    private final AsyncService serviceImpl;
    private final int methodId;

    MethodHandlers(AsyncService serviceImpl, int methodId) {
      this.serviceImpl = serviceImpl;
      this.methodId = methodId;
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public void invoke(Req request, io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        case METHODID_GENERATE_TOKEN:
          serviceImpl.generateToken((com.gpsplatform.grpc.proto.GenerateTokenRequest) request,
              (io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.GenerateTokenReply>) responseObserver);
          break;
        case METHODID_VERIFY_TOKEN:
          serviceImpl.verifyToken((com.gpsplatform.grpc.proto.VerifyTokenRequest) request,
              (io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.VerifyTokenReply>) responseObserver);
          break;
        case METHODID_REFRESH_TOKEN:
          serviceImpl.refreshToken((com.gpsplatform.grpc.proto.RefreshTokenRequest) request,
              (io.grpc.stub.StreamObserver<com.gpsplatform.grpc.proto.RefreshTokenReply>) responseObserver);
          break;
        default:
          throw new AssertionError();
      }
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public io.grpc.stub.StreamObserver<Req> invoke(
        io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        default:
          throw new AssertionError();
      }
    }
  }

  public static final io.grpc.ServerServiceDefinition bindService(AsyncService service) {
    return io.grpc.ServerServiceDefinition.builder(getServiceDescriptor())
        .addMethod(
          getGenerateTokenMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.gpsplatform.grpc.proto.GenerateTokenRequest,
              com.gpsplatform.grpc.proto.GenerateTokenReply>(
                service, METHODID_GENERATE_TOKEN)))
        .addMethod(
          getVerifyTokenMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.gpsplatform.grpc.proto.VerifyTokenRequest,
              com.gpsplatform.grpc.proto.VerifyTokenReply>(
                service, METHODID_VERIFY_TOKEN)))
        .addMethod(
          getRefreshTokenMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.gpsplatform.grpc.proto.RefreshTokenRequest,
              com.gpsplatform.grpc.proto.RefreshTokenReply>(
                service, METHODID_REFRESH_TOKEN)))
        .build();
  }

  private static abstract class IdentityServer4ServiceGrpcBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoFileDescriptorSupplier, io.grpc.protobuf.ProtoServiceDescriptorSupplier {
    IdentityServer4ServiceGrpcBaseDescriptorSupplier() {}

    @java.lang.Override
    public com.google.protobuf.Descriptors.FileDescriptor getFileDescriptor() {
      return com.gpsplatform.grpc.proto.IdentityServer4Service.getDescriptor();
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.ServiceDescriptor getServiceDescriptor() {
      return getFileDescriptor().findServiceByName("IdentityServer4ServiceGrpc");
    }
  }

  private static final class IdentityServer4ServiceGrpcFileDescriptorSupplier
      extends IdentityServer4ServiceGrpcBaseDescriptorSupplier {
    IdentityServer4ServiceGrpcFileDescriptorSupplier() {}
  }

  private static final class IdentityServer4ServiceGrpcMethodDescriptorSupplier
      extends IdentityServer4ServiceGrpcBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoMethodDescriptorSupplier {
    private final java.lang.String methodName;

    IdentityServer4ServiceGrpcMethodDescriptorSupplier(java.lang.String methodName) {
      this.methodName = methodName;
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.MethodDescriptor getMethodDescriptor() {
      return getServiceDescriptor().findMethodByName(methodName);
    }
  }

  private static volatile io.grpc.ServiceDescriptor serviceDescriptor;

  public static io.grpc.ServiceDescriptor getServiceDescriptor() {
    io.grpc.ServiceDescriptor result = serviceDescriptor;
    if (result == null) {
      synchronized (IdentityServer4ServiceGrpcGrpc.class) {
        result = serviceDescriptor;
        if (result == null) {
          serviceDescriptor = result = io.grpc.ServiceDescriptor.newBuilder(SERVICE_NAME)
              .setSchemaDescriptor(new IdentityServer4ServiceGrpcFileDescriptorSupplier())
              .addMethod(getGenerateTokenMethod())
              .addMethod(getVerifyTokenMethod())
              .addMethod(getRefreshTokenMethod())
              .build();
        }
      }
    }
    return result;
  }
}
