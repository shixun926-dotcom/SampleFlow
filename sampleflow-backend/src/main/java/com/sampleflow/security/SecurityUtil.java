package com.sampleflow.security;

import com.sampleflow.common.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

/**
 * 当前登录用户上下文
 */
public class SecurityUtil {

    public static LoginUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        throw new BusinessException(401, "未登录");
    }

    public static Long currentUserId() {
        return currentUser().getUserId();
    }

    public static List<String> currentRoles() {
        return currentUser().getRoles();
    }

    public static boolean hasRole(String roleCode) {
        return currentRoles().contains(roleCode);
    }
}
