package com.sampleflow.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

/**
 * JWT 令牌工具
 */
@Component
public class JwtUtil {

    @Value("${sampleflow.jwt.secret}")
    private String secret;

    @Value("${sampleflow.jwt.expiration}")
    private long expiration;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String username, List<String> roles) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiration))
                .signWith(key())
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key()).build()
                .parseSignedClaims(token).getPayload();
    }

    public Long getUserId(String token) {
        return Long.valueOf(parse(token).getSubject());
    }

    /**
     * 生成小程序账号绑定票据。
     *
     * <p>openid 已通过 code2Session 验证，但尚未绑定系统账号，此时不能直接下发业务令牌，
     * 否则任何拿到 openid 的客户端都能绕过账号密码登录。票据只用于「绑定」这一步，
     * 有效期短（默认 5 分钟），且带 typ 声明防止与业务令牌混用。</p>
     *
     * @param openid    微信用户标识
     * @param ttlMillis 有效期（毫秒）
     */
    public String generateBindTicket(String openid, long ttlMillis) {
        Date now = new Date();
        return Jwts.builder()
                .subject(openid)
                .claim("typ", "wx_bind")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis))
                .signWith(key())
                .compact();
    }

    /**
     * 解析绑定票据并取出 openid。
     *
     * @throws com.sampleflow.common.BusinessException 票据过期、签名无效或类型不符
     */
    public String parseBindTicket(String ticket) {
        try {
            Claims claims = parse(ticket);
            if (!"wx_bind".equals(claims.get("typ", String.class))) {
                throw new com.sampleflow.common.BusinessException(400, "绑定票据无效");
            }
            return claims.getSubject();
        } catch (com.sampleflow.common.BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new com.sampleflow.common.BusinessException(400, "绑定票据已失效，请重新登录");
        }
    }
}
