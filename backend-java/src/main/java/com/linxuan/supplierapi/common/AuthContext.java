package com.linxuan.supplierapi.common;

public final class AuthContext {
    private static final ThreadLocal<UserPrincipal> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(UserPrincipal user) {
        CURRENT.set(user);
    }

    public static UserPrincipal current() {
        var user = CURRENT.get();
        if (user == null) throw ApiException.unauthorized("未登录");
        return user;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
