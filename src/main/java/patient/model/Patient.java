package patient.model;

/** Public patient data; never includes credentials or a client-controlled role. */
public record Patient(int id, String nom, String prenom, String dateNaissance,
                      String numero, String email) {}
