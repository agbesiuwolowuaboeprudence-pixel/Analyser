package com.rbac.analyser.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * A link between a {@code subject} and a {@code target}. Subclasses give the two ends
 * meaningful names (user -> role, role -> permission).
 */
public abstract class Assignment {

    private String id;
    private String subject;
    private String target;

    protected Assignment() {
    }

    protected Assignment(String id, String subject, String target) {
        this.id = id;
        this.subject = subject;
        this.target = target;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    @JsonIgnore
    public String getSubject() {
        return subject;
    }

    @JsonIgnore
    public void setSubject(String subject) {
        this.subject = subject;
    }

    @JsonIgnore
    public String getTarget() {
        return target;
    }

    @JsonIgnore
    public void setTarget(String target) {
        this.target = target;
    }
}
