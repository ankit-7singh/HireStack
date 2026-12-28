package com.hirestack.util;

public final class PhoneValidator {
    private PhoneValidator() {
    }

    public static boolean valid(String countryCode, String phone) {
        if (phone == null)
            return false;
        String p = phone.replaceAll("\\s+", "");
        if ("+91".equals(countryCode) || "91".equals(countryCode))
            return p.matches("[6-9]\\d{9}");
        return p.matches("\\d{7,15}");
    }
}
