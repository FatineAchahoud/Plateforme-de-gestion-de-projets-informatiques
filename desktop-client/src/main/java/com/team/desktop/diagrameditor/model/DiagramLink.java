package com.team.desktop.diagrameditor.model;

import java.util.UUID;

public class DiagramLink {

    private String id;
    private LinkType type;
    private String sourceId;
    private String targetId;

    public DiagramLink() {
    }

    public DiagramLink(LinkType type, String sourceId, String targetId) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.sourceId = sourceId;
        this.targetId = targetId;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public LinkType getType() { return type; }
    public void setType(LinkType type) { this.type = type; }

    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public boolean isReflexive() {
        return sourceId != null && sourceId.equals(targetId);
    }
}
