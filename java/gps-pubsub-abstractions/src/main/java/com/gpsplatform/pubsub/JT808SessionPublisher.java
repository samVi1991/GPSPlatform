package com.gpsplatform.pubsub;

/** 发布终端上下线通知。实现不能阻塞调用线程。 */
@FunctionalInterface
public interface JT808SessionPublisher {

    void publish(String topicName, String value);
}
