package com.rbac.analyser.domain.model;

/** The senior role inherits every permission of the junior role. */
public record HierarchyEdge(String senior, String junior) {
}
