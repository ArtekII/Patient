package patient.dao;

import org.springframework.jdbc.core.JdbcTemplate;

public final class AccountDao {
    public record Account(int id, String role, String passwordHash) {}
    private final JdbcTemplate jdbc;
    public AccountDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Account findByEmail(String email) {
        return jdbc.query("SELECT id, role, mot_de_passe_hash FROM utilisateur WHERE email = ?",
            (rs, row) -> new Account(rs.getInt("id"), rs.getString("role"), rs.getString("mot_de_passe_hash")),
            email).stream().findFirst().orElse(null);
    }
}
