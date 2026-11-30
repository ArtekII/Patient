package patient.service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import autumn.binding.BindingException;
import org.springframework.dao.DuplicateKeyException;
import patient.dao.PatientDao;
import patient.model.Patient;
import patient.security.Passwords;

public final class PatientService {
    private final PatientDao dao;
    public PatientService(PatientDao dao) { this.dao = dao; }
    public List<Patient> list() { return dao.findAll(); }
    public Patient get(Integer id) { return dao.findById(validId(id)); }
    public boolean delete(Integer id) { return dao.delete(validId(id)); }

    public Patient create(String nom, String prenom, String dateNaissance, String numero,
                          String email, String password) {
        validate(nom, prenom, numero, email);
        Date birth = birth(dateNaissance);
        if (password == null || password.length() < 12 || password.length() > 1024)
            throw new BindingException("Le mot de passe doit contenir entre 12 et 1 024 caractères.");
        try {
            return dao.create(nom.trim(), prenom.trim(), birth, numero, email.trim(), Passwords.hash(password));
        } catch (DuplicateKeyException e) { throw new BindingException("Cette adresse e-mail est déjà utilisée."); }
    }

    public Patient update(Integer id, String nom, String prenom, String dateNaissance,
                          String numero, String email) {
        int patientId = validId(id);
        validate(nom, prenom, numero, email);
        try {
            return dao.update(patientId, nom.trim(), prenom.trim(), birth(dateNaissance), numero, email.trim());
        } catch (DuplicateKeyException e) { throw new BindingException("Cette adresse e-mail est déjà utilisée."); }
    }

    private static int validId(Integer id) {
        if (id == null || id < 1) throw new BindingException("Un identifiant de patient strictement positif est requis.");
        return id;
    }
    private static void validate(String nom, String prenom, String numero, String email) {
        required(nom, "Le nom", 50); required(prenom, "Le prénom", 50); required(email, "L’adresse e-mail", 255);
        if (!email.trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new BindingException("Adresse e-mail invalide.");
        if (numero != null && numero.length() > 50) throw new BindingException("Le numéro de téléphone ne doit pas dépasser 50 caractères.");
    }
    private static void required(String value, String name, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max)
            throw new BindingException(name + " est obligatoire (maximum " + max + " caractères)");
    }
    private static Date birth(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            LocalDate date = LocalDate.parse(value);
            if (date.isAfter(LocalDate.now())) throw new BindingException("La date de naissance ne peut pas être dans le futur.");
            return Date.valueOf(date);
        } catch (DateTimeParseException e) { throw new BindingException("La date de naissance doit respecter le format AAAA-MM-JJ."); }
    }
}
