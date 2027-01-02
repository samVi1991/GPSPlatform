package com.gpsplatform.jt808.protocol;

/** 报文不符合 JT/T 808 格式。 */
public class JT808Exception extends RuntimeException {

    public JT808Exception(String message) {
        super(message);
    }
}
