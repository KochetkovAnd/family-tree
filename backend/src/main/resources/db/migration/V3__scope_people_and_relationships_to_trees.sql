-- V1 and V2 do not assign existing people to a tree. If there are any,
-- a data migration with an explicit person-to-tree mapping is required.
LOCK TABLE person IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM person) THEN
        RAISE EXCEPTION 'Cannot add person.tree_id: existing people require an explicit tree assignment';
    END IF;
END;
$$;

ALTER TABLE person
    ADD COLUMN tree_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_person_tree FOREIGN KEY (tree_id) REFERENCES family_tree (family_tree_id),
    ADD CONSTRAINT uk_person_tree_person UNIQUE (tree_id, person_id);

CREATE SEQUENCE relationship_id_seq;

CREATE TABLE relationship (
    relationship_id         BIGINT       NOT NULL DEFAULT nextval('relationship_id_seq') PRIMARY KEY,
    relationship_created_at TIMESTAMP    NOT NULL DEFAULT now(),
    relationship_created_by VARCHAR(255) NOT NULL,
    relationship_updated_at TIMESTAMP    NOT NULL DEFAULT now(),
    relationship_updated_by VARCHAR(255) NOT NULL,
    relationship_deleted_at TIMESTAMP,
    relationship_deleted_by VARCHAR(255),
    tree_id                  BIGINT       NOT NULL,
    person_a_id              BIGINT       NOT NULL,
    person_b_id              BIGINT       NOT NULL,
    relationship_type        VARCHAR(20)  NOT NULL,
    status                   VARCHAR(20),
    marriage_date            DATE,
    divorce_date             DATE,
    CONSTRAINT fk_relationship_person_a
        FOREIGN KEY (tree_id, person_a_id) REFERENCES person (tree_id, person_id) ON DELETE CASCADE,
    CONSTRAINT fk_relationship_person_b
        FOREIGN KEY (tree_id, person_b_id) REFERENCES person (tree_id, person_id) ON DELETE CASCADE,
    CONSTRAINT uk_relationship_pair UNIQUE (tree_id, relationship_type, person_a_id, person_b_id),
    CONSTRAINT ck_relationship_type
        CHECK (relationship_type IN ('PARENT_CHILD', 'SPOUSE', 'SIBLING')),
    CONSTRAINT ck_relationship_distinct_people CHECK (person_a_id <> person_b_id),
    -- For PARENT_CHILD, A is the parent. For symmetric types, A is the lower ID.
    CONSTRAINT ck_relationship_pair_order CHECK (relationship_type = 'PARENT_CHILD' OR person_a_id < person_b_id),
    CONSTRAINT ck_relationship_marital_fields
        CHECK (relationship_type = 'SPOUSE' OR (status IS NULL AND marriage_date IS NULL AND divorce_date IS NULL)),
    CONSTRAINT ck_relationship_marital_status
        CHECK (status IN ('MARRIED', 'DIVORCED', 'WIDOWED', 'PARTNERSHIP')),
    CONSTRAINT ck_relationship_marital_dates CHECK (divorce_date >= marriage_date)
);

ALTER SEQUENCE relationship_id_seq OWNED BY relationship.relationship_id;

CREATE INDEX idx_relationship_person_a ON relationship (tree_id, person_a_id);
CREATE INDEX idx_relationship_person_b ON relationship (tree_id, person_b_id);
