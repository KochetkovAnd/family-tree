package com.kochetkov.familytree.service;

import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.FamilyTreeRepository;
import com.kochetkov.familytree.repository.UserFamilyTreeRepository;
import com.kochetkov.familytree.security.AppUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TreeAccessService {
    private final FamilyTreeRepository treeRepository;
    private final UserFamilyTreeRepository membershipRepository;

    public Long currentUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Требуется авторизация");
        }
        return principal.getId();
    }

    public void requireAccess(Long treeId) {
        if (!membershipRepository.existsByUserIdAndTreeIdAndDeletedAtIsNullAndTreeDeletedAtIsNull(currentUserId(), treeId)) {
            throw treeNotFound();
        }
    }

    // Keep graph mutations in a single order per tree, including cycle checks.
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockForWrite(Long treeId) {
        requireAccess(treeId);
        treeRepository.lockActiveTree(treeId).orElseThrow(TreeAccessService::treeNotFound);
        requireAccess(treeId);
    }

    private static ApiException treeNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "TREE_NOT_FOUND", "Дерево не найдено");
    }
}
