package patient.security;

import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import autumn.mapping.MySession;

public final class Csrf {
    private static final String KEY = "patient.csrf";
    private Csrf() {}
    public static String issue(MySession session) {
        Object existing = session.getAttribute(KEY);
        if (existing instanceof String token) return token;
        return renew(session);
    }
    public static String renew(MySession session) {
        String token = UUID.randomUUID().toString();
        session.setAttribute(KEY, token);
        return token;
    }
    public static boolean valid(MySession session, String supplied) {
        Object expected = session.getAttribute(KEY);
        return supplied != null && expected instanceof String token
            && MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }
}
