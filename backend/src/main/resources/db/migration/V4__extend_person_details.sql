ALTER TABLE person
    ADD COLUMN person_maiden_name TEXT,
    ADD COLUMN person_gender VARCHAR(6),
    ADD COLUMN person_birthday_approx BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN person_death_date DATE,
    ADD COLUMN person_death_date_approx BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN person_death_place TEXT,
    ADD COLUMN person_notes TEXT,
    ADD CONSTRAINT ck_person_gender CHECK (person_gender IN ('MALE', 'FEMALE')),
    ADD CONSTRAINT ck_person_dates CHECK (person_death_date >= person_birthday);
