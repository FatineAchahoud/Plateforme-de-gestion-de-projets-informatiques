package com.team.issue.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/* Une ligne de l'historique : "changedBy a changé field de oldValue à newValue le changedAt" */
@Entity
@Table(name = "issue_history", indexes = @Index(name = "idx_issue_history_issue", columnList = "issue_id"))
@Getter
@Setter
@NoArgsConstructor
public class IssueHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    /* creation, title, description, category, priority, status, assignee */
    @Column(nullable = false, length = 30)
    private String field;

    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "changed_by", nullable = false)
    private Long changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    public IssueHistory(Long issueId, String field, String oldValue, String newValue,
                        Long changedBy, LocalDateTime changedAt) {
        this.issueId = issueId;
        this.field = field;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }
}
