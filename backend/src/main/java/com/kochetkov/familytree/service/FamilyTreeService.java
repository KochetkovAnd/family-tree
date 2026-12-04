package com.kochetkov.familytree.service;

import com.kochetkov.familytree.converter.FamilyTreeConverter;
import com.kochetkov.familytree.dto.FamilyTreeDTO;
import com.kochetkov.familytree.entity.FamilyTree;
import com.kochetkov.familytree.entity.UserFamilyTree;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.FamilyTreeRepository;
import com.kochetkov.familytree.repository.UserFamilyTreeRepository;
import com.kochetkov.familytree.repository.UserRepository;
import com.kochetkov.familytree.service.base.AuditEntityService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FamilyTreeService extends AuditEntityService<FamilyTree, FamilyTreeDTO, FamilyTreeRepository, FamilyTreeConverter> {

    private static final int MAX_NAME_LENGTH = 255;

    private final TreeAccessService treeAccess;
    private final UserRepository userRepository;
    private final UserFamilyTreeRepository membershipRepository;

    public FamilyTreeService(
            FamilyTreeRepository repository,
            FamilyTreeConverter converter,
            TreeAccessService treeAccess,
            UserRepository userRepository,
            UserFamilyTreeRepository membershipRepository
    ) {
        super(repository, converter);
        this.treeAccess = treeAccess;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional
    public FamilyTreeDTO createForCurrentUser(String name) {
        Long userId = treeAccess.currentUserId();
        String normalized = name == null ? "" : name.strip();
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > MAX_NAME_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TREE_NAME",
                    "Название дерева должно содержать от 1 до 255 символов");
        }

        FamilyTree tree = new FamilyTree();
        tree.setName(normalized);
        tree = repository.save(tree);

        UserFamilyTree membership = new UserFamilyTree();
        membership.setUser(userRepository.getReferenceById(userId));
        membership.setTree(tree);
        membershipRepository.save(membership);

        return converter.toDTO(tree);
    }

    public List<FamilyTreeDTO> findByUserId(Long userId) {
        if (!treeAccess.currentUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Нет доступа к списку деревьев этого пользователя");
        }
        return converter.toListDTO(repository.findByUserId(userId));
    }
}
