package com.sampleflow.controller;

import com.sampleflow.common.ApiResult;
import com.sampleflow.config.WxProperties;
import com.sampleflow.security.SecurityUtil;
import com.sampleflow.service.MiniAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 微信小程序接口
 *
 * <p>login / bind / ping 允许匿名访问（登录前必然没有令牌），
 * profile / unbind 需要携带业务 JWT。</p>
 */
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniController {

    private final MiniAuthService miniAuthService;
    private final WxProperties wxProperties;

    /**
     * 配置探针：只暴露「是否已配置」，不返回任何凭据内容，便于排查部署问题。
     */
    @GetMapping("/ping")
    public ApiResult<Map<String, Object>> ping() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enabled", wxProperties.isEnabled());
        data.put("appidConfigured", wxProperties.getAppid() != null && !wxProperties.getAppid().isBlank());
        data.put("secretConfigured", wxProperties.getSecret() != null && !wxProperties.getSecret().isBlank());
        return ApiResult.ok(data);
    }

    /**
     * 微信登录：code 换 openid，返回是否已绑定系统账号。
     */
    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return ApiResult.ok(miniAuthService.login(body.get("code")));
    }

    /**
     * 绑定系统账号：校验账号密码后签发业务令牌。
     */
    @PostMapping("/bind")
    public ApiResult<Map<String, Object>> bind(@RequestBody Map<String, String> body) {
        return ApiResult.ok(miniAuthService.bind(
                body.get("bindTicket"), body.get("username"), body.get("password")));
    }

    /**
     * 当前登录身份。
     */
    @GetMapping("/profile")
    public ApiResult<Map<String, Object>> profile() {
        return ApiResult.ok(miniAuthService.profile(SecurityUtil.currentUserId()));
    }

    /**
     * 解除微信绑定。
     */
    @PostMapping("/unbind")
    public ApiResult<Void> unbind() {
        miniAuthService.unbind(SecurityUtil.currentUserId());
        return ApiResult.ok();
    }
}
