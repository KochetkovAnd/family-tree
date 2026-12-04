package com.kochetkov.familytree.repository;

import com.kochetkov.familytree.dto.PhotoDTO;
import com.kochetkov.familytree.dto.TreePhotoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class PhotoPersonRepository {
    private final JdbcClient jdbc;

    public List<TreePhotoDTO> listTreePhotos(Long treeId) {
        return jdbc.sql("""
                select p.photo_id, p.content_type, array(
                    select cast(pp.person_id as text)
                    from photo_person pp
                    where pp.tree_id = p.tree_id and pp.photo_id = p.photo_id
                    order by pp.person_id
                ) as person_ids
                from photo p
                where p.tree_id = ?
                order by p.photo_id desc
                """).param(treeId).query((rs, row) -> {
            var personIds = rs.getArray("person_ids");
            try {
                return new TreePhotoDTO(Long.toString(rs.getLong("photo_id")),
                        rs.getString("content_type"), List.of((String[]) personIds.getArray()));
            } finally {
                personIds.free();
            }
        }).list();
    }

    public List<PhotoDTO> gallery(Long treeId, Long personId) {
        return jdbc.sql("""
                select p.photo_id, pp.is_primary, p.content_type
                from photo_person pp
                join photo p on p.tree_id = pp.tree_id and p.photo_id = pp.photo_id
                where pp.tree_id = ? and pp.person_id = ?
                order by pp.is_primary desc, p.photo_id desc
                """).params(treeId, personId).query((rs, row) -> new PhotoDTO(
                Long.toString(rs.getLong("photo_id")), rs.getBoolean("is_primary"),
                rs.getString("content_type")
        )).list();
    }

    public Map<Long, Long> primaryByPerson(Long treeId) {
        return jdbc.sql("select person_id, photo_id from photo_person where tree_id = ? and is_primary")
                .param(treeId).query((rs, row) -> Map.entry(rs.getLong("person_id"), rs.getLong("photo_id")))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public boolean add(Long treeId, Long personId, Long photoId) {
        return jdbc.sql("""
                insert into photo_person (tree_id, person_id, photo_id, is_primary)
                values (?, ?, ?, not exists (
                    select 1 from photo_person where tree_id = ? and person_id = ? and is_primary
                ))
                returning is_primary
                """).params(treeId, personId, photoId, treeId, personId).query(Boolean.class).single();
    }

    public Optional<Boolean> primaryFlag(Long treeId, Long personId, Long photoId) {
        return jdbc.sql("select is_primary from photo_person where tree_id = ? and person_id = ? and photo_id = ?")
                .params(treeId, personId, photoId).query(Boolean.class).optional();
    }

    public void clearPrimary(Long treeId, Long personId) {
        jdbc.sql("update photo_person set is_primary = false where tree_id = ? and person_id = ? and is_primary")
                .params(treeId, personId).update();
    }

    public boolean markPrimary(Long treeId, Long personId, Long photoId) {
        return jdbc.sql("update photo_person set is_primary = true where tree_id = ? and person_id = ? and photo_id = ?")
                .params(treeId, personId, photoId).update() == 1;
    }

    public Optional<Boolean> remove(Long treeId, Long personId, Long photoId) {
        return jdbc.sql("""
                delete from photo_person where tree_id = ? and person_id = ? and photo_id = ?
                returning is_primary
                """).params(treeId, personId, photoId).query(Boolean.class).optional();
    }

    public void promoteOldest(Long treeId, Long personId) {
        jdbc.sql("""
                update photo_person set is_primary = true
                where tree_id = ? and person_id = ? and photo_id = (
                    select min(photo_id) from photo_person where tree_id = ? and person_id = ?
                )
                """).params(treeId, personId, treeId, personId).update();
    }

    public List<Long> peopleWithPrimaryPhoto(Long treeId, Long photoId) {
        return jdbc.sql("""
                select person_id from photo_person where tree_id = ? and photo_id = ? and is_primary
                """).params(treeId, photoId).query(Long.class).list();
    }
}
