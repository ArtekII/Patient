package patient.security;

import java.util.Base64;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Passwords {
    private Passwords() {}
    public static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 600000, 256);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return "pbkdf2-sha256$600000$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(key);
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Cannot hash password", e);
        } finally { spec.clearPassword(); }
    }

    public static boolean verify(String password, String encoded) {
        if (password == null || password.length() > 1024 || encoded == null) return false;
        PBEKeySpec spec = null;
        try {
            String[] parts = encoded.split("\\$", -1);
            if (parts.length != 4 || !parts[0].equals("pbkdf2-sha256")) return false;
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 100000 || iterations > 2000000) return false;
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (salt.length != 16 || expected.length != 32) return false;
            spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
            byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) { return false;
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Cannot verify password", e);
        } finally { if (spec != null) spec.clearPassword(); }
    }

    /** Generate an administrator hash without exposing the password in shell history. */
    public static void main(String[] args) {
        java.io.Console console = System.console();
        if (console == null) throw new IllegalStateException("Run from an interactive terminal");
        char[] password = console.readPassword("Password (at least 12 characters): ");
        try {
            if (password == null || password.length < 12 || password.length > 1024)
                throw new IllegalArgumentException("Password must contain 12 to 1024 characters");
            System.out.println(hash(new String(password)));
        } finally { if (password != null) java.util.Arrays.fill(password, '\0'); }
    }
}
