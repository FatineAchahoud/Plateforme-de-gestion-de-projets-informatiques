package com.team.issue.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.team.issue.entity.IssueStatus;

/* Les règles de droits, une par une. Utilisateurs : 1 = déclarant, 2 = assigné, 3 = autre membre. */
class IssuePermissionsTest {

    private static IssuePermissions rights(String role, long userId, IssueStatus status) {
        return new IssuePermissions(role, userId, 1L, 2L, status);
    }

    @Test
    void adminCanDoEverything() {
        IssuePermissions admin = rights("ADMIN", 9L, IssueStatus.IN_PROGRESS);
        assertThat(admin.canEdit()).isTrue();
        assertThat(admin.canChangePriority()).isTrue();
        assertThat(admin.canAssign()).isTrue();
        assertThat(admin.canChangeStatus()).isTrue();
        assertThat(admin.canDelete()).isTrue();
    }

    @Test
    void simpleMemberCanOnlyRead() {
        IssuePermissions member = rights("USER", 3L, IssueStatus.OPEN);
        assertThat(member.canEdit()).isFalse();
        assertThat(member.canChangePriority()).isFalse();
        assertThat(member.canAssign()).isFalse();
        assertThat(member.canChangeStatus()).isFalse();
        assertThat(member.canDelete()).isFalse();
    }

    @Test
    void assigneeCanChangeStatusButNotAssignOrPriority() {
        IssuePermissions assignee = rights("USER", 2L, IssueStatus.OPEN);
        assertThat(assignee.canChangeStatus()).isTrue();
        assertThat(assignee.canAssign()).isFalse();
        assertThat(assignee.canChangePriority()).isFalse();
    }

    @Test
    void reporterCanDeleteOnlyWhileOpen() {
        assertThat(rights("USER", 1L, IssueStatus.OPEN).canDelete()).isTrue();
        assertThat(rights("USER", 1L, IssueStatus.IN_PROGRESS).canDelete()).isFalse();
        assertThat(rights("USER", 1L, IssueStatus.RESOLVED).canDelete()).isFalse();
        assertThat(rights("USER", 1L, IssueStatus.CLOSED).canDelete()).isFalse();
    }

    @Test
    void reporterCanEditButNotChangeStatusUnlessAssigned() {
        IssuePermissions reporter = rights("USER", 1L, IssueStatus.OPEN);
        assertThat(reporter.canEdit()).isTrue();
        assertThat(reporter.canChangeStatus()).isFalse();
    }

    @Test
    void roleIsPerProjectSoUnknownRoleIsNotAdmin() {
        assertThat(rights(null, 9L, IssueStatus.OPEN).canAssign()).isFalse();
        assertThat(rights("admin", 9L, IssueStatus.OPEN).canAssign()).isFalse();
    }
}
