package com.gpsplatform.dispatcher;

/** 源包分发器：把终端原始报文转发给其他平台。实现不能阻塞调用线程。 */
@FunctionalInterface
public interface SourcePackageDispatcher {

    void send(byte[] data);
}
