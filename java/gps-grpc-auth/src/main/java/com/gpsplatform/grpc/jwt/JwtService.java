package com.gpsplatform.grpc.jwt;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.gpsplatform.grpc.jwt.JwtException.Reason;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HS256 JWT 的生成、校验和刷新，行为与 C# 版使用的 JwtSecurityTokenHandler 5.2.4 一致，两边签发的 token 可以互认。
 *
 * <p>没有使用现成的 JWT 库，因为常见的库要求 HS256 密钥至少 32 字节，而现有配置的密钥是 16 字节。
 */
public class JwtService {

    /** @param type 映射后的名称，见 {@link ClaimTypes} */
    public record Claim(String type, JsonNode value) {

        public String text() {
            if (value.isTextual()) {
                return value.textValue();
            }
            return value.isDouble() ? formatDouble(value.doubleValue()) : value.toString();
        }
    }

    private static final int DEFAULT_INTERVAL_DAYS = 7;
    private static final long CLOCK_SKEW_SECONDS = 300;
    private static final int MIN_KEY_BYTES = 16;
    private static final String INTERVAL = "interval";
    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*");
    /** .NET 能表示的最大时间，9999-12-31T23:59:59Z */
    private static final Instant MAX_TIME = Instant.ofEpochSecond(253_402_300_799L);
    private static final Set<String> RENEWED_CLAIMS = Set.of("nbf", "exp", "aud");

    private final ObjectMapper mapper = new ObjectMapper();
    private final SecretKeySpec key;
    private final String issuer;
    private final String audience;

    public JwtService(String secretKey, String issuer, String audience) {
        byte[] bytes = secretKey.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("JWT 密钥至少需要 " + MIN_KEY_BYTES + " 字节");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
        this.issuer = issuer;
        this.audience = audience;
    }

    /**
     * @param intervalDays 有效天数，不大于 0 时取 7 天
     * @throws IllegalArgumentException claims 里已有 interval，或者有效期超出可表示的范围
     */
    public String generate(Map<String, String> claims, int intervalDays) {
        if (claims.containsKey(INTERVAL)) {
            throw new IllegalArgumentException("interval 是保留的 claim");
        }
        int days = intervalDays > 0 ? intervalDays : DEFAULT_INTERVAL_DAYS;
        ObjectNode payload = mapper.createObjectNode();
        claims.forEach(payload::put);
        payload.put(INTERVAL, Integer.toString(days));
        return sign(payload, days);
    }

    /** 校验 token，返回全部 claim；数组会展开成多个同名的 claim。 */
    public List<Claim> verify(String token) {
        if (!FORMAT.matcher(token).matches()) {
            throw new JwtException(Reason.INVALID, "不是三段式 JWT");
        }
        String[] parts = token.split("\\.", -1);
        JsonNode header = parse(parts[0]);
        JsonNode payload = parse(parts[1]);
        if (!"HS256".equals(header.path("alg").asText())
                || !MessageDigest.isEqual(hmac(parts[0] + "." + parts[1]), decodeSignature(parts[2]))) {
            throw new JwtException(Reason.INVALID_SIGNATURE, "签名错误");
        }
        validateLifetime(payload);
        boolean audienceMatches = false;
        for (JsonNode value : payload.path("aud").isArray() ? payload.get("aud") : List.of(payload.path("aud"))) {
            audienceMatches |= value.isTextual() && value.textValue().equals(audience);
        }
        if (!audienceMatches) {
            throw new JwtException(Reason.INVALID, "受众不符");
        }
        if (!payload.path("iss").isTextual() || !payload.get("iss").textValue().equals(issuer)) {
            throw new JwtException(Reason.INVALID, "颁发者不符");
        }
        return toClaims(payload);
    }

    /** 校验旧 token，保留其中的 claim 并重新计算有效期。有效天数取自 interval，没有时为 7 天。 */
    public String refresh(String token) {
        ObjectNode payload = mapper.createObjectNode();
        int days = DEFAULT_INTERVAL_DAYS;
        for (Claim claim : verify(token)) {
            if (RENEWED_CLAIMS.contains(claim.type())) {
                continue;
            }
            if (claim.type().equals(INTERVAL)) {
                days = parseInterval(claim.text());
            }
            if (!payload.has(claim.type())) {
                payload.set(claim.type(), claim.value().isNull() ? TextNode.valueOf("") : claim.value());
            }
        }
        try {
            return sign(payload, days);
        } catch (IllegalArgumentException e) {
            throw new JwtException(Reason.INVALID, e.getMessage(), e);
        }
    }

    private static int parseInterval(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            throw new JwtException(Reason.INVALID, "interval 不是整数: " + text, e);
        }
    }

    private String sign(ObjectNode payload, int days) {
        Instant now = Instant.now();
        Instant expires = now.plus(days, ChronoUnit.DAYS);
        if (days <= 0 || expires.isAfter(MAX_TIME)) {
            throw new IllegalArgumentException("有效天数超出范围: " + days);
        }
        // put 会保留已有字段的位置，所以 claims 里自带的同名字段只被覆盖值。
        payload.put("nbf", now.getEpochSecond());
        payload.put("exp", expires.getEpochSecond());
        payload.put("iss", issuer);
        JsonNode existing = payload.get("aud");
        if (existing == null) {
            payload.put("aud", audience);
        } else {
            ArrayNode audiences = mapper.createArrayNode();
            payload.set("aud", audiences.add(existing).add(audience));
        }
        String content = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8))
                + "." + encode(toBytes(payload));
        return content + "." + encode(hmac(content));
    }

    private static void validateLifetime(JsonNode payload) {
        Long expires = epochSeconds(payload, "exp");
        Long notBefore = epochSeconds(payload, "nbf");
        if (expires == null) {
            throw new JwtException(Reason.NO_EXPIRATION, "缺少 exp");
        }
        long now = Instant.now().getEpochSecond();
        if (notBefore != null && (notBefore > expires || notBefore > now + CLOCK_SKEW_SECONDS)) {
            throw new JwtException(Reason.INVALID, "尚未生效");
        }
        if (expires < now - CLOCK_SKEW_SECONDS) {
            throw new JwtException(Reason.INVALID, "已过期");
        }
    }

    private static Long epochSeconds(JsonNode payload, String name) {
        JsonNode value = payload.get(name);
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(value.asText()).longValue();
        } catch (NumberFormatException e) {
            throw new JwtException(Reason.INVALID, name + " 不是数字", e);
        }
    }

    private static List<Claim> toClaims(JsonNode payload) {
        List<Claim> claims = new ArrayList<>();
        payload.fields().forEachRemaining(field -> {
            String type = ClaimTypes.map(field.getKey());
            JsonNode value = field.getValue();
            if (value.isArray()) {
                value.forEach(item -> claims.add(new Claim(type, item)));
            } else {
                claims.add(new Claim(type, value.isNull() ? TextNode.valueOf("") : value));
            }
        });
        return claims;
    }

    private JsonNode parse(String part) {
        try {
            JsonNode json = mapper.readTree(Base64.getUrlDecoder().decode(part));
            if (json != null && json.isObject()) {
                return json;
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new JwtException(Reason.INVALID, "JWT 内容无法解析", e);
        }
        throw new JwtException(Reason.INVALID, "JWT 内容不是 JSON 对象");
    }

    private static byte[] decodeSignature(String part) {
        try {
            return Base64.getUrlDecoder().decode(part);
        } catch (IllegalArgumentException e) {
            throw new JwtException(Reason.INVALID_SIGNATURE, "签名不是 base64url", e);
        }
    }

    private byte[] hmac(String content) {
        try {
            Mac mac = Mac.getInstance(key.getAlgorithm());
            mac.init(key);
            return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] toBytes(JsonNode json) {
        try {
            return mapper.writeValueAsBytes(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    /** 按 .NET 的习惯写浮点数：1.5、1.0、1E+20、1.5E-07。 */
    static String formatDouble(double value) {
        BigDecimal decimal = new BigDecimal(Double.toString(value)).stripTrailingZeros();
        int exponent = decimal.precision() - decimal.scale() - 1;
        if (value != 0 && (exponent < -5 || exponent >= 15)) {
            String digits = decimal.unscaledValue().abs().toString();
            return (value < 0 ? "-" : "") + digits.charAt(0) + (digits.length() > 1 ? "." + digits.substring(1) : "")
                    + "E" + (exponent < 0 ? "-" : "+") + "%02d".formatted(Math.abs(exponent));
        }
        String plain = decimal.toPlainString();
        return plain.contains(".") ? plain : plain + ".0";
    }
}
