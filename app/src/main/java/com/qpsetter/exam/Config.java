package com.qpsetter.exam;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Settings received from the college during setup, and the hashing used to prove "this is the QPSetter Exam app". */
public final class Config {
    private Config() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("qpx", Context.MODE_PRIVATE);
    }

    static boolean ready(Context c) {
        SharedPreferences p = prefs(c);
        return p.getString("base", null) != null && p.getString("key", null) != null;
    }

    static String get(Context c, String k) {
        return prefs(c).getString(k, "");
    }

    /** Every portal request carries sha256(full URL + college app key) — the same scheme Safe Exam Browser uses. */
    static String sign(Context c, String url) {
        return sha256Hex(url + get(c, "key"));
    }

    /** Only pages of the college portal may be opened. */
    static boolean allowed(Context c, String url) {
        String base = get(c, "base");
        return url != null && base.length() > 0 && url.startsWith(base);
    }

    static String sha256Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "";
        }
    }

    /** Same as PHP hash_pbkdf2('sha256', password, salt, 20000, 64). */
    static String pbkdf2Hex(String password, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(StandardCharsets.UTF_8), 20000, 256);
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return hex(f.generateSecret(spec).getEncoded());
        } catch (Exception e) {
            return "";
        }
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }
}
