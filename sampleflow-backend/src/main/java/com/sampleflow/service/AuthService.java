package com.sampleflow.service;

import com.sampleflow.common.BusinessException;
import com.sampleflow.security.JwtUtil;
import com.sampleflow.security.LoginUser;
import com.sampleflow.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 认证服务
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UserDetailsServiceImpl userDetailsService;

    public Map<String, Object> login(String username, String password) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
            LoginUser user = (LoginUser) auth.getPrincipal();
            String token = jwtUtil.generateToken(user.getUserId(), user.getUsername(), user.getRoles());

            Map<String, Object> result = new HashMap<>();
            result.put("token", token);
            Map<String, Object> info = new HashMap<>();
            info.put("userId", user.getUserId());
            info.put("username", user.getUsername());
            info.put("realName", user.getRealName());
            info.put("roles", user.getRoles());
            result.put("user", info);
            return result;
        } catch (Exception e) {
            throw new BusinessException(401, "用户名或密码错误");
        }
    }

    public Map<String, Object> info(Long userId) {
        LoginUser loginUser = (LoginUser) org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();
        Map<String, Object> info = new HashMap<>();
        info.put("userId", loginUser.getUserId());
        info.put("username", loginUser.getUsername());
        info.put("realName", loginUser.getRealName());
        info.put("roles", loginUser.getRoles());
        return info;
    }
}
