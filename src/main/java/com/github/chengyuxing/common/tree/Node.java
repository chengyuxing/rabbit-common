package com.github.chengyuxing.common.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;

/**
 * Base node for {@link Tree}. A null parent ID denotes a root.
 *
 * @param <T>  concrete node type
 * @param <ID> node identifier type
 */
public class Node<T, ID> {
    private ID id;
    private ID pid;
    private final List<T> children = new ArrayList<>();
    private T parent;
    private boolean linked;
    private Map<String, Object> attributes = new HashMap<>();

    protected Node() {
    }

    public Node(@NotNull ID id, @Nullable ID pid) {
        Objects.requireNonNull(id, "id is null");
        this.id = id;
        this.pid = pid;
    }

    public final ID getId() {
        return id;
    }

    public final ID getPid() {
        return pid;
    }

    public final @Unmodifiable List<T> viewChildren() {
        return Collections.unmodifiableList(children);
    }

    public final T getParent() {
        return parent;
    }

    final List<T> getChildren() {
        return children;
    }

    final boolean isLinked() {
        return linked;
    }

    final void link(ID pid, T parent) {
        this.pid = pid;
        this.parent = parent;
        this.linked = true;
    }

    final void copyDataFrom(Node<T, ID> source) {
        this.id = source.id;
        this.pid = source.pid;
        if (source.attributes != null) {
            this.attributes = new HashMap<>(source.attributes);
        }
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, Object> attributes) {
        if (attributes == null) return;
        this.attributes = new LinkedHashMap<>(attributes);
    }
}
