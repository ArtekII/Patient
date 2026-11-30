package patient.service;

import patient.dao.AccountDao;
import patient.dao.AccountDao.Account;
import patient.security.Passwords;

public final class AuthService {
    private final AccountDao dao;
    // Unknown accounts still perform password verification.
    private static final String DUMMY = Passwords.hash("unused-dummy-password");
    public AuthService(AccountDao dao) { this.dao = dao; }
    public Account authenticate(String email, String password) {
        if (email == null || email.isBlank() || email.length() > 255
                || password == null || password.isEmpty() || password.length() > 1024) return null;
        Account account = dao.findByEmail(email.trim());
        boolean valid = Passwords.verify(password, account == null ? DUMMY : account.passwordHash());
        return valid ? account : null;
    }
}
