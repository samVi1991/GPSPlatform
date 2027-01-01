package com.gpsplatform.grpc.jwt;

/** token 校验不通过。 */
public class JwtException extends RuntimeException {

    public enum Reason {
        INVALID_SIGNATURE,
        NO_EXPIRATION,
        /** 格式错误、已过期、未生效，或者颁发者、受众不符 */
        INVALID
    }

    private final Reason reason;

    public JwtException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public JwtException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
