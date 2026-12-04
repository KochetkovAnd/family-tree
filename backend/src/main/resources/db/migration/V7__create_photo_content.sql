CREATE TABLE photo_content (
    photo_id  BIGINT NOT NULL PRIMARY KEY REFERENCES photo (photo_id) ON DELETE CASCADE,
    original  BYTEA  NOT NULL,
    thumbnail BYTEA  NOT NULL,
    CONSTRAINT ck_photo_content_nonempty CHECK (octet_length(original) > 0 AND octet_length(thumbnail) > 0)
);
