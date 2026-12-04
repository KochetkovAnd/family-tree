package com.kochetkov.familytree.repository;

import com.kochetkov.familytree.entity.Relationship;
import com.kochetkov.familytree.repository.base.AuditEntityRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RelationshipRepository extends AuditEntityRepository<Relationship> {

    @Query("select r from Relationship r where r.treeId = :treeId order by r.id")
    List<Relationship> findAllByTreeId(@Param("treeId") Long treeId);

    Optional<Relationship> findByTreeIdAndId(Long treeId, Long relationshipId);

    Optional<Relationship> findByTreeIdAndTypeAndPersonAIdAndPersonBId(
            Long treeId, Relationship.Type type, Long personAId, Long personBId
    );

    @Query("""
            select r from Relationship r
            where r.treeId = :treeId and (r.personAId = :personId or r.personBId = :personId)
            order by r.id
            """)
    List<Relationship> findAllForPerson(@Param("treeId") Long treeId, @Param("personId") Long personId);

    @Query(value = """
            with recursive descendants(person_id) as (
                select cast(:childId as bigint)
                union
                select r.person_b_id
                from relationship r
                join descendants d on r.person_a_id = d.person_id
                where r.tree_id = :treeId and r.relationship_type = 'PARENT_CHILD'
            )
            select exists (select 1 from descendants where person_id = :parentId)
            """, nativeQuery = true)
    boolean wouldCreateAncestryCycle(
            @Param("treeId") Long treeId, @Param("parentId") Long parentId, @Param("childId") Long childId
    );
}
