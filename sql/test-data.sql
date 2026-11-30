-- Donnees fictives pour le developpement local, a charger apres init.sql.
-- Administrateur : admin@example.com / AdminTest123!
-- Patients : adresses ci-dessous / PatientTest123!
-- Chaque compte utilise un sel distinct et un hash PBKDF2-SHA256 compatible avec Passwords.
-- Relancer ce fichier conserve les comptes deja presents (aucun mot de passe ecrase).

BEGIN;

INSERT INTO utilisateur
    (nom, prenom, date_naissance, numero, email, mot_de_passe_hash, role)
VALUES
    ('Admin', 'Demo', NULL, '0340000000', 'admin@example.com', 'pbkdf2-sha256$600000$DM7pQSY767hD4kzW+ltUUw==$XL7taFV32gkA1umO3ftoR3zRdU2rWdPNbnqTKS+9NIU=', 'ADMIN'),
    ('Rakoto', 'Aina', '1995-04-12', '0341112233', 'aina.rakoto@example.com', 'pbkdf2-sha256$600000$d+lJmlF8nBliKHZ65bJvEw==$KPUM13I3mOVeR1kMfwJr7Gx3Y5GcG2LPQyYxv2mMK8U=', 'PATIENT'),
    ('Rabe', 'Hery', '1988-09-23', '0322223344', 'hery.rabe@example.com', 'pbkdf2-sha256$600000$RZH/T83nvQOuvYj1ibcxEQ==$HfmySwN3g7I2k1JsfUN7skBlyb5MiWbEqCAliB2MzbQ=', 'PATIENT'),
    ('Andria', 'Mialy', '2001-02-05', NULL, 'mialy.andria@example.com', 'pbkdf2-sha256$600000$TmILqbPvJ1KB73ln+jpAug==$DRFwtBnO2hRK6lqgam7G5fIGOp4uIfRotobpiQgVXY0=', 'PATIENT'),
    ('Rasoa', 'Tiana', NULL, '0334445566', 'tiana.rasoa@example.com', 'pbkdf2-sha256$600000$0x2HJR9AX5iSDbsN+iIMlw==$6Dr2BXio5Qa3UyP22/dR2kFwGPuRE2RY44YKw6RupRo=', 'PATIENT'),
    ('Randria', 'Faly', '1976-11-18', '0345556677', 'faly.randria@example.com', 'pbkdf2-sha256$600000$XaXhx4QaN3NWLudumzFnGw==$SAs/x1gA0RGmEsNYQaUG1+16HKfgKo07GPwFpRIWPe4=', 'PATIENT')
ON CONFLICT (email) DO NOTHING;

COMMIT;
