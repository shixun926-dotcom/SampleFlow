package com.sampleflow.controller;

import com.sampleflow.common.ApiResult;
import com.sampleflow.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证接口
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return ApiResult.ok(authService.login(body.get("username"), body.get("password")));
    }

    @GetMapping("/info")
    public ApiResult<Map<String, Object>> info() {
        return ApiResult.ok(authService.info(null));
    }
}
