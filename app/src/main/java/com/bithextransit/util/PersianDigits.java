package com.bithextransit.util;

public final class PersianDigits {
    private PersianDigits() {}

    public static String toPersian(String s) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append((char)('۰' + (c - '0')));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String toPersian(int n) {
        return toPersian(String.valueOf(n));
    }
}
