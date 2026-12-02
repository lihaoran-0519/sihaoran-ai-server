package cn.sihaoran.ai.entity;

public final class UserRole {

    public static final String USER = "USER";
    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    private UserRole() {
    }

    public static boolean isSuperAdmin(String role) {
        return SUPER_ADMIN.equals(role);
    }
}
