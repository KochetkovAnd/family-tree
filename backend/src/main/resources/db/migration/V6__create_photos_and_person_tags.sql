CREATE SEQUENCE photo_id_seq;

CREATE TABLE photo (
    photo_id         BIGINT       NOT NULL DEFAULT nextval('photo_id_seq') PRIMARY KEY,
    photo_created_at TIMESTAMP    NOT NULL DEFAULT now(),
    photo_created_by VARCHAR(255) NOT NULL,
    photo_updated_at TIMESTAMP    NOT NULL DEFAULT now(),
    photo_updated_by VARCHAR(255) NOT NULL,
    photo_deleted_at TIMESTAMP,
    photo_deleted_by VARCHAR(255),
    tree_id          BIGINT       NOT NULL,
    content_type     VARCHAR(100) NOT NULL,
    size_bytes       BIGINT       NOT NULL,
    caption          TEXT,
    taken_date       DATE,
    CONSTRAINT fk_photo_tree FOREIGN KEY (tree_id) REFERENCES family_tree (family_tree_id),
    CONSTRAINT uk_photo_tree_photo UNIQUE (tree_id, photo_id),
    CONSTRAINT ck_photo_size CHECK (size_bytes > 0)
);

ALTER SEQUENCE photo_id_seq OWNED BY photo.photo_id;

CREATE TABLE photo_person (
    tree_id    BIGINT  NOT NULL,
    photo_id   BIGINT  NOT NULL,
    person_id  BIGINT  NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_photo_person PRIMARY KEY (tree_id, photo_id, person_id),
    CONSTRAINT fk_photo_person_photo
        FOREIGN KEY (tree_id, photo_id) REFERENCES photo (tree_id, photo_id) ON DELETE CASCADE,
    CONSTRAINT fk_photo_person_person
        FOREIGN KEY (tree_id, person_id) REFERENCES person (tree_id, person_id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_photo_person_primary
    ON photo_person (tree_id, person_id)
    WHERE is_primary;

CREATE INDEX idx_photo_person_person ON photo_person (tree_id, person_id);
