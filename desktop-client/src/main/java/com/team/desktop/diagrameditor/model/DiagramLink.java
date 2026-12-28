package com.team.desktop.diagrameditor.model;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

public class DiagramLink {

    private String id;
    private LinkType type;
    private String sourceId;
    private String targetId;
    private String name = "";
    private String sourceLabel = "";
    private String targetLabel = "";
    private double y;
    private LinkRoute route = LinkRoute.STRAIGHT;
    private Double bendX;
    private Double bendY;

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

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }

    public String getSourceLabel() { return sourceLabel; }
    public void setSourceLabel(String sourceLabel) { this.sourceLabel = sourceLabel == null ? "" : sourceLabel; }

    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel == null ? "" : targetLabel; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public LinkRoute getRoute() { return route == null ? LinkRoute.STRAIGHT : route; }
    public void setRoute(LinkRoute route) { this.route = route == null ? LinkRoute.STRAIGHT : route; }

    public Double getBendX() { return bendX; }
    public void setBendX(Double bendX) { this.bendX = bendX; }

    public Double getBendY() { return bendY; }
    public void setBendY(Double bendY) { this.bendY = bendY; }

    @JsonIgnore
    public boolean isReflexive() {
        return sourceId != null && sourceId.equals(targetId);
    }
}
