package com.team.project.repository;

import com.team.project.entity.Project;
import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;
import com.team.project.entity.ProjectStatus;
import com.team.project.entity.TechStack;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class ProjectSpecifications {

    private ProjectSpecifications() {
    }

    public static Specification<Project> forUserWithFilters(
            Long userId,
            ProjectStatus status,
            String search,
            Long techStackId,
            ProjectRole role
    ) {
        return (root, query, cb) -> {
            if (query != null) {
                query.distinct(true);
            }

            List<Predicate> predicates = new ArrayList<>();

            Join<Project, ProjectMember> memberJoin = root.join("members");
            predicates.add(cb.equal(memberJoin.get("userId"), userId));

            if (role != null) {
                predicates.add(cb.equal(memberJoin.get("projectRole"), role));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("name")), pattern);
                Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                predicates.add(cb.or(nameMatch, descMatch));
            }

            if (techStackId != null) {
                Join<Project, TechStack> stackJoin = root.join("techStacks");
                predicates.add(cb.equal(stackJoin.get("id"), techStackId));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
