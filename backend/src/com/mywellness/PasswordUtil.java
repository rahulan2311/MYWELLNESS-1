package com.mywellness;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

public class PasswordUtil {
    private static final SecureRandom RAND = new SecureRandom();

    public static String hash(String password){
        byte[] salt = new byte[16];
        RAND.nextBytes(salt);
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        String hash = sha256(saltB64 + ":" + password);
        return saltB64 + ":" + hash;
    }

    public static boolean verify(String password, String stored){
        if(stored == null || !stored.contains(":")) return false;
        String[] parts = stored.split(":",2);
        String saltB64 = parts[0];
        String expected = parts.length>1 ? parts[1] : "";
        String actual = sha256(saltB64 + ":" + password);
        return constantTimeEquals(expected, actual);
    }

    private static String sha256(String s){
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] out = md.digest(s.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(out);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean constantTimeEquals(String a, String b){
        if(a == null || b == null) return false;
        if(a.length() != b.length()) return false;
        int r = 0;
        for(int i=0;i<a.length();i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }
}
