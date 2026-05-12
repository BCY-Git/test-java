package com.linxuan.supplierapi.config;

import com.linxuan.supplierapi.auth.AuthService;
import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.AuthContext;
import com.linxuan.supplierapi.common.RequireRoles;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (request.getMethod().equalsIgnoreCase("OPTIONS")) return true;
        var path = request.getRequestURI();
        if (path.endsWith("/auth/login") || path.endsWith("/health")) return true;
        if (!(handler instanceof HandlerMethod method)) return true;

        var auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) throw ApiException.unauthorized("未登录");
        var user = authService.userFromToken(auth.substring("Bearer ".length()));
        AuthContext.set(user);

        var roles = method.getMethodAnnotation(RequireRoles.class);
        if (roles == null) roles = method.getBeanType().getAnnotation(RequireRoles.class);
        if (roles != null && Arrays.stream(roles.value()).noneMatch(role -> role.equals(user.role()))) {
            throw ApiException.forbidden("权限不足");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }
}
