-- =========================
-- 1) Controle du statut hackathon
-- =========================

ALTER TABLE HACKATHON
ADD COLUMN IF NOT EXISTS statut VARCHAR(20) NOT NULL DEFAULT 'BROUILLON';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_statut_hackathon'
    ) THEN
        ALTER TABLE HACKATHON
        ADD CONSTRAINT chk_statut_hackathon
        CHECK (statut IN ('BROUILLON', 'OUVERT', 'CLOTURE'));
    END IF;
END;
$$;

-- =========================
-- 2) Une seule note par jury et par projet
-- =========================

CREATE UNIQUE INDEX IF NOT EXISTS uq_note_jury_projet
ON NOTE (id_jury, id_projet);

-- =========================
-- 3) Validation du role dans COMPTE
-- =========================

CREATE OR REPLACE FUNCTION fn_role_compte_valide(p_role VARCHAR)
RETURNS BOOLEAN
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT p_role IN ('ADMINISTRATEUR', 'ORGANISATEUR', 'PARTICIPANT', 'MENTOR', 'JURY');
$$;

CREATE OR REPLACE FUNCTION trg_compte_role_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.role IS NULL OR NOT fn_role_compte_valide(NEW.role) THEN
        RAISE EXCEPTION 'Role de compte invalide: %', NEW.role;
    END IF;

    IF NEW.role = 'ADMINISTRATEUR' AND NEW.role_admin IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'Un compte ADMINISTRATEUR doit avoir role_admin = true';
    END IF;

    IF NEW.role <> 'ADMINISTRATEUR' AND NEW.role_admin IS DISTINCT FROM FALSE THEN
        RAISE EXCEPTION 'Seul un compte ADMINISTRATEUR peut avoir role_admin = true';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_compte_role_check ON COMPTE;
CREATE TRIGGER before_compte_role_check
BEFORE INSERT OR UPDATE ON COMPTE
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_check();

-- =========================
-- 4) Cohérence entre COMPTE et les tables de profil
-- =========================

CREATE OR REPLACE FUNCTION trg_compte_role_lie_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_role_compte VARCHAR;
BEGIN
    SELECT c.role
    INTO v_role_compte
    FROM COMPTE c
    WHERE c.id_compte = NEW.id_compte;

    IF v_role_compte IS NULL THEN
        RAISE EXCEPTION 'Compte inexistant ou role non defini pour id_compte = %', NEW.id_compte;
    END IF;

    IF TG_TABLE_NAME = 'administrateur' AND v_role_compte <> 'ADMINISTRATEUR' THEN
        RAISE EXCEPTION 'Le compte lie doit avoir le role ADMINISTRATEUR';
    ELSIF TG_TABLE_NAME = 'organisateur' AND v_role_compte <> 'ORGANISATEUR' THEN
        RAISE EXCEPTION 'Le compte lie doit avoir le role ORGANISATEUR';
    ELSIF TG_TABLE_NAME = 'participant' AND v_role_compte <> 'PARTICIPANT' THEN
        RAISE EXCEPTION 'Le compte lie doit avoir le role PARTICIPANT';
    ELSIF TG_TABLE_NAME = 'mentor' AND v_role_compte <> 'MENTOR' THEN
        RAISE EXCEPTION 'Le compte lie doit avoir le role MENTOR';
    ELSIF TG_TABLE_NAME = 'jury' AND v_role_compte <> 'JURY' THEN
        RAISE EXCEPTION 'Le compte lie doit avoir le role JURY';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_administrateur_role_check ON ADMINISTRATEUR;
CREATE TRIGGER before_administrateur_role_check
BEFORE INSERT OR UPDATE ON ADMINISTRATEUR
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_lie_check();

DROP TRIGGER IF EXISTS before_organisateur_role_check ON ORGANISATEUR;
CREATE TRIGGER before_organisateur_role_check
BEFORE INSERT OR UPDATE ON ORGANISATEUR
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_lie_check();

DROP TRIGGER IF EXISTS before_participant_role_check ON PARTICIPANT;
CREATE TRIGGER before_participant_role_check
BEFORE INSERT OR UPDATE ON PARTICIPANT
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_lie_check();

DROP TRIGGER IF EXISTS before_mentor_role_check ON MENTOR;
CREATE TRIGGER before_mentor_role_check
BEFORE INSERT OR UPDATE ON MENTOR
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_lie_check();

DROP TRIGGER IF EXISTS before_jury_role_check ON JURY;
CREATE TRIGGER before_jury_role_check
BEFORE INSERT OR UPDATE ON JURY
FOR EACH ROW
EXECUTE FUNCTION trg_compte_role_lie_check();

-- =========================
-- 5) Email obligatoire pour MENTOR et JURY
-- =========================

CREATE OR REPLACE FUNCTION trg_role_email_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.email IS NULL OR length(trim(NEW.email)) = 0 THEN
        RAISE EXCEPTION 'Email obligatoire';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_mentor_email_check ON MENTOR;
CREATE TRIGGER before_mentor_email_check
BEFORE INSERT OR UPDATE ON MENTOR
FOR EACH ROW
EXECUTE FUNCTION trg_role_email_check();

DROP TRIGGER IF EXISTS before_jury_email_check ON JURY;
CREATE TRIGGER before_jury_email_check
BEFORE INSERT OR UPDATE ON JURY
FOR EACH ROW
EXECUTE FUNCTION trg_role_email_check();

-- =========================
-- 6) Verifier que l'organisateur a une autorisation valide
-- =========================

CREATE OR REPLACE FUNCTION trg_organisateur_autorisation_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_ok BOOLEAN;
BEGIN
    SELECT EXISTS (
        SELECT 1
        FROM AUTORISATION au
        JOIN ADMINISTRATEUR ad ON ad.id_admin = au.id_admin
        JOIN COMPTE c ON c.id_compte = ad.id_compte
        WHERE au.id_autorisation = NEW.id_autorisation
          AND c.role = 'ADMINISTRATEUR'
          AND CURRENT_DATE BETWEEN au.date_debut AND au.date_fin
    )
    INTO v_ok;

    IF NOT v_ok THEN
        RAISE EXCEPTION 'Autorisation invalide ou expirée pour cet organisateur';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_organisateur_autorisation_check ON ORGANISATEUR;
CREATE TRIGGER before_organisateur_autorisation_check
BEFORE INSERT OR UPDATE ON ORGANISATEUR
FOR EACH ROW
EXECUTE FUNCTION trg_organisateur_autorisation_check();

-- =========================
-- 7) Validation du hackathon
-- =========================

CREATE OR REPLACE FUNCTION trg_hackathon_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_ok BOOLEAN;
BEGIN
    IF NEW.date_fin <= NEW.date_debut THEN
        RAISE EXCEPTION 'La date de fin du hackathon doit etre apres la date de debut';
    END IF;

    IF NEW.statut NOT IN ('BROUILLON', 'OUVERT', 'CLOTURE') THEN
        RAISE EXCEPTION 'Statut de hackathon invalide: %', NEW.statut;
    END IF;

    SELECT EXISTS (
        SELECT 1
        FROM ORGANISATEUR o
        JOIN AUTORISATION au ON au.id_autorisation = o.id_autorisation
        WHERE o.id_organisateur = NEW.id_organisateur
          AND CURRENT_DATE BETWEEN au.date_debut AND au.date_fin
    )
    INTO v_ok;

    IF NOT v_ok THEN
        RAISE EXCEPTION 'L''organisateur ne dispose pas d''une autorisation valide';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_hackathon_check ON HACKATHON;
CREATE TRIGGER before_hackathon_check
BEFORE INSERT OR UPDATE ON HACKATHON
FOR EACH ROW
EXECUTE FUNCTION trg_hackathon_check();

-- =========================
-- 8) Le jury doit etre assigne au hackathon du projet
-- =========================

CREATE OR REPLACE FUNCTION trg_evaluer_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_ok BOOLEAN;
BEGIN
    SELECT EXISTS (
        SELECT 1
        FROM PROJET p
        JOIN EQUIPE e ON e.id_equipe = p.id_equipe
        JOIN ASSIGNER a ON a.id_hackathon = e.id_hackathon
        WHERE p.id_projet = NEW.id_projet
          AND a.id_jury = NEW.id_jury
    )
    INTO v_ok;

    IF NOT v_ok THEN
        RAISE EXCEPTION 'Le jury n''est pas autorise a evaluer ce projet';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_evaluer_check ON EVALUER;
CREATE TRIGGER before_evaluer_check
BEFORE INSERT OR UPDATE ON EVALUER
FOR EACH ROW
EXECUTE FUNCTION trg_evaluer_check();

-- =========================
-- 9) Controle de NOTE
-- =========================

CREATE OR REPLACE FUNCTION trg_note_check()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_ok BOOLEAN;
BEGIN
    IF NEW.note < 0 OR NEW.note > 20 THEN
        RAISE EXCEPTION 'La note doit etre comprise entre 0 et 20';
    END IF;

    SELECT EXISTS (
        SELECT 1
        FROM EVALUER e
        WHERE e.id_jury = NEW.id_jury
          AND e.id_projet = NEW.id_projet
    )
    INTO v_ok;

    IF NOT v_ok THEN
        RAISE EXCEPTION 'Impossible de noter un projet sans affectation EVALUER valide';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_note_check ON NOTE;
CREATE TRIGGER before_note_check
BEFORE INSERT OR UPDATE ON NOTE
FOR EACH ROW
EXECUTE FUNCTION trg_note_check();

-- =========================
-- 10) Procedure de saisie / mise a jour d'une note
-- =========================

CREATE OR REPLACE PROCEDURE sp_saisir_note(
    p_id_jury INT,
    p_id_projet INT,
    p_note INT
)
LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO NOTE(note, id_jury, id_projet)
    VALUES (p_note, p_id_jury, p_id_projet)
    ON CONFLICT (id_jury, id_projet)
    DO UPDATE SET note = EXCLUDED.note;
END;
$$;
