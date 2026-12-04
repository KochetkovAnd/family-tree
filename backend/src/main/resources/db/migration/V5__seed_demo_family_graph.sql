-- Add a three-generation example to the empty Ivan tree created by V2.
DO $$
DECLARE
    demo_tree_id BIGINT;
    matching_tree_count BIGINT;
BEGIN
    SELECT min(tree.family_tree_id), count(*)
    INTO demo_tree_id, matching_tree_count
    FROM family_tree tree
    JOIN user_family_tree membership ON membership.tree_id = tree.family_tree_id
    JOIN users account ON account.users_id = membership.user_id
    WHERE tree.name = 'Дерево Ивановых'
      AND account.nickname = 'ivan'
      AND tree.family_tree_deleted_at IS NULL
      AND account.users_deleted_at IS NULL
      AND membership.user_family_tree_deleted_at IS NULL;

    IF matching_tree_count <> 1 THEN
        RETURN;
    END IF;

    PERFORM 1 FROM family_tree WHERE family_tree_id = demo_tree_id FOR UPDATE;

    -- Skip populated trees, including trees with only soft-deleted people.
    IF EXISTS (SELECT 1 FROM person WHERE tree_id = demo_tree_id) THEN
        RETURN;
    END IF;

    WITH demo_people (seed_key, last_name, first_name, middle_name, maiden_name, gender, birthday) AS (
        VALUES
            ('paternal_grandfather', 'Иванов',  'Николай', 'Васильевич', NULL,        'MALE',   DATE '1938-02-11'),
            ('paternal_grandmother', 'Иванова', 'Анна',    'Павловна',   'Лебедева',  'FEMALE', DATE '1940-06-18'),
            ('maternal_grandfather', 'Петров',  'Михаил',  'Андреевич',  NULL,        'MALE',   DATE '1940-04-23'),
            ('maternal_grandmother', 'Петрова', 'Вера',    'Сергеевна',  'Орлова',    'FEMALE', DATE '1943-09-07'),
            ('father',              'Иванов',  'Алексей', 'Николаевич', NULL,        'MALE',   DATE '1965-05-14'),
            ('mother',              'Иванова', 'Елена',   'Михайловна', 'Петрова',   'FEMALE', DATE '1968-11-02'),
            ('older_brother',       'Иванов',  'Иван',    'Алексеевич', NULL,        'MALE',   DATE '1991-03-16'),
            ('younger_brother',     'Иванов',  'Павел',   'Алексеевич', NULL,        'MALE',   DATE '1995-08-29')
    ), numbered_people AS (
        SELECT nextval('person_person_id_seq') AS person_id, demo_people.*
        FROM demo_people
    ), inserted_people AS (
        INSERT INTO person (
            person_id, tree_id, person_lastname, person_firstname, person_secondname,
            person_maiden_name, person_gender, person_birthday, person_created_by, person_updated_by
        )
        SELECT person_id, demo_tree_id, last_name, first_name, middle_name,
               maiden_name, gender, birthday, 'system', 'system'
        FROM numbered_people
        RETURNING person_id
    ), demo_relationships (person_a, person_b, relation_type, marriage_date) AS (
        VALUES
            ('paternal_grandfather', 'paternal_grandmother', 'SPOUSE',       DATE '1962-07-14'),
            ('maternal_grandfather', 'maternal_grandmother', 'SPOUSE',       DATE '1965-10-09'),
            ('father',              'mother',              'SPOUSE',       DATE '1989-08-19'),
            ('paternal_grandfather', 'father',              'PARENT_CHILD', NULL),
            ('paternal_grandmother', 'father',              'PARENT_CHILD', NULL),
            ('maternal_grandfather', 'mother',              'PARENT_CHILD', NULL),
            ('maternal_grandmother', 'mother',              'PARENT_CHILD', NULL),
            ('father',              'older_brother',       'PARENT_CHILD', NULL),
            ('mother',              'older_brother',       'PARENT_CHILD', NULL),
            ('father',              'younger_brother',     'PARENT_CHILD', NULL),
            ('mother',              'younger_brother',     'PARENT_CHILD', NULL),
            ('older_brother',       'younger_brother',     'SIBLING',      NULL)
    )
    INSERT INTO relationship (
        tree_id, person_a_id, person_b_id, relationship_type, status, marriage_date,
        relationship_created_by, relationship_updated_by
    )
    SELECT demo_tree_id,
           CASE WHEN rel.relation_type = 'PARENT_CHILD' THEN a.person_id
                ELSE least(a.person_id, b.person_id) END,
           CASE WHEN rel.relation_type = 'PARENT_CHILD' THEN b.person_id
                ELSE greatest(a.person_id, b.person_id) END,
           rel.relation_type,
           CASE WHEN rel.relation_type = 'SPOUSE' THEN 'MARRIED' END,
           rel.marriage_date,
           'system',
           'system'
    FROM demo_relationships rel
    JOIN numbered_people a ON a.seed_key = rel.person_a
    JOIN numbered_people b ON b.seed_key = rel.person_b
    JOIN inserted_people inserted_a ON inserted_a.person_id = a.person_id
    JOIN inserted_people inserted_b ON inserted_b.person_id = b.person_id;
END;
$$;
