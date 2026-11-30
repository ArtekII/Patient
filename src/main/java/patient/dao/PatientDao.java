package patient.dao;

import java.sql.Date;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import patient.model.Patient;

/** Spring JDBC persistence for patient accounts in the existing utilisateur table. */
public final class PatientDao {
    private final JdbcTemplate jdbc;
    private static final String COLUMNS = "id, nom, prenom, date_naissance, numero, email";
    private static final RowMapper<Patient> MAPPER = (rs, row) -> new Patient(
        rs.getInt("id"), rs.getString("nom"), rs.getString("prenom"),
        rs.getString("date_naissance"), rs.getString("numero"), rs.getString("email"));

    public PatientDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Patient> findAll() {
        return jdbc.query("SELECT " + COLUMNS + " FROM utilisateur WHERE role = 'PATIENT' ORDER BY id", MAPPER);
    }

    public Patient findById(int id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM utilisateur WHERE id = ? AND role = 'PATIENT'",
            MAPPER, id).stream().findFirst().orElse(null);
    }

    public Patient create(String nom, String prenom, Date birth, String numero, String email, String hash) {
        return jdbc.queryForObject("INSERT INTO utilisateur (nom, prenom, date_naissance, numero, email, mot_de_passe_hash, role) "
            + "VALUES (?, ?, ?, ?, ?, ?, 'PATIENT') RETURNING " + COLUMNS,
            MAPPER, nom, prenom, birth, numero, email, hash);
    }

    public Patient update(int id, String nom, String prenom, Date birth, String numero, String email) {
        return jdbc.query("UPDATE utilisateur SET nom = ?, prenom = ?, date_naissance = ?, numero = ?, email = ?, "
            + "updated_at = NOW() WHERE id = ? AND role = 'PATIENT' RETURNING " + COLUMNS,
            MAPPER, nom, prenom, birth, numero, email, id).stream().findFirst().orElse(null);
    }

    public boolean delete(int id) {
        return jdbc.update("DELETE FROM utilisateur WHERE id = ? AND role = 'PATIENT'", id) == 1;
    }
}
