package com.kochetkov.familytree.repository;

import com.kochetkov.familytree.entity.FamilyTree;
import com.kochetkov.familytree.repository.base.AuditEntityRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FamilyTreeRepository extends AuditEntityRepository<FamilyTree> {

    @Query("""
        SELECT uft.tree
        FROM UserFamilyTree uft
        WHERE uft.deletedAt IS NULL
            AND uft.tree.deletedAt IS NULL
            AND uft.user.id = :userId
        """)
    List<FamilyTree> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select tree from FamilyTree tree where tree.id = :treeId and tree.deletedAt is null")
    Optional<FamilyTree> lockActiveTree(Long treeId);
}
