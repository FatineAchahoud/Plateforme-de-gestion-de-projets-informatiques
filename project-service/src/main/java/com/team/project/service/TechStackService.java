package com.team.project.service;

import com.team.project.dto.CreateTechStackRequest;
import com.team.project.dto.TechStackResponse;
import com.team.project.entity.Project;
import com.team.project.entity.TechCategory;
import com.team.project.entity.TechStack;
import com.team.project.exception.DuplicateResourceException;
import com.team.project.exception.ResourceNotFoundException;
import com.team.project.repository.ProjectRepository;
import com.team.project.repository.TechStackRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TechStackService {

    private final TechStackRepository techStackRepository;
    private final ProjectRepository projectRepository;
    private final ProjectAuthorizationService authorizationService;

    @Transactional(readOnly = true)
    public List<TechStackResponse> listCatalog(TechCategory category, String search) {
        boolean hasSearch = search != null && !search.isBlank();
        List<TechStack> stacks;

        if (category != null && hasSearch) {
            stacks = techStackRepository.findByCategoryAndNameContainingIgnoreCaseOrderByNameAsc(category, search.trim());
        } else if (category != null) {
            stacks = techStackRepository.findByCategoryOrderByNameAsc(category);
        } else if (hasSearch) {
            stacks = techStackRepository.findByNameContainingIgnoreCaseOrderByNameAsc(search.trim());
        } else {
            stacks = techStackRepository.findAllByOrderByCategoryAscNameAsc();
        }

        return stacks.stream().map(TechStackResponse::fromEntity).toList();
    }

    @Transactional
    public TechStackResponse createTechStack(CreateTechStackRequest request) {
        String normalizedName = request.name().trim();
        if (techStackRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("Tech stack '" + normalizedName + "' already exists");
        }

        TechStack saved = techStackRepository.save(TechStack.builder()
                .name(normalizedName)
                .category(request.category())
                .build());
        return TechStackResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<TechStackResponse> listProjectTechStacks(Long projectId, AuthenticatedUser currentUser) {
        authorizationService.requireMember(projectId, currentUser.userId());
        Project project = loadProjectWithStacks(projectId);
        return sortAndMap(project.getTechStacks());
    }

    @Transactional
    public List<TechStackResponse> replaceProjectTechStacks(
            Long projectId,
            Set<Long> stackIds,
            AuthenticatedUser currentUser
    ) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = loadProjectWithStacks(projectId);

        Set<TechStack> resolved = new LinkedHashSet<>();
        if (stackIds != null && !stackIds.isEmpty()) {
            List<TechStack> found = techStackRepository.findAllById(stackIds);
            if (found.size() != stackIds.size()) {
                Set<Long> foundIds = found.stream().map(TechStack::getId).collect(Collectors.toSet());
                Set<Long> missing = new HashSet<>(stackIds);
                missing.removeAll(foundIds);
                throw new ResourceNotFoundException("Tech stacks not found for IDs: " + missing);
            }
            resolved.addAll(found);
        }

        project.getTechStacks().clear();
        project.getTechStacks().addAll(resolved);
        Project saved = projectRepository.save(project);
        return sortAndMap(saved.getTechStacks());
    }

    @Transactional
    public List<TechStackResponse> attachTechStack(Long projectId, Long stackId, AuthenticatedUser currentUser) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = loadProjectWithStacks(projectId);
        TechStack stack = techStackRepository.findById(stackId)
                .orElseThrow(() -> new ResourceNotFoundException("Tech stack not found with id: " + stackId));

        project.addTechStack(stack);
        Project saved = projectRepository.save(project);
        return sortAndMap(saved.getTechStacks());
    }

    @Transactional
    public List<TechStackResponse> detachTechStack(Long projectId, Long stackId, AuthenticatedUser currentUser) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = loadProjectWithStacks(projectId);
        TechStack stack = techStackRepository.findById(stackId)
                .orElseThrow(() -> new ResourceNotFoundException("Tech stack not found with id: " + stackId));

        project.removeTechStack(stack);
        Project saved = projectRepository.save(project);
        return sortAndMap(saved.getTechStacks());
    }

    private Project loadProjectWithStacks(Long projectId) {
        return projectRepository.findWithTechStacksById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
    }

    private List<TechStackResponse> sortAndMap(Set<TechStack> stacks) {
        return stacks.stream()
                .map(TechStackResponse::fromEntity)
                .sorted(Comparator.comparing(TechStackResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
