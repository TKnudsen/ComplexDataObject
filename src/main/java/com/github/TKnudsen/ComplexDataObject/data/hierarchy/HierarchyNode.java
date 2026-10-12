package com.github.TKnudsen.ComplexDataObject.data.hierarchy;

import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.aggregates.Aggregate;

/**
 * One node of a domain-agnostic hierarchy of {@link Aggregate}s (e.g. a
 * hierarchical-clustering dendrogram's tree) -- kept as its own type, in its
 * own package, separate from {@link Aggregate} itself: an aggregate is just
 * a flat group with no notion of parent/children, while this is specifically
 * a tree node (children, {@link #isLeaf()}). Naming both "aggregate" would
 * have repeated the same honesty problem {@link Aggregate}'s own move out of
 * a rendering-focused library just fixed, one level down.
 *
 * @param <T> the raw item type the wrapped {@link Aggregate}s group
 * @version 1.0
 * @since 2026
 */
public interface HierarchyNode<T> {

	Aggregate<T> getAggregate();

	List<HierarchyNode<T>> getChildren();

	default boolean isLeaf() {
		List<HierarchyNode<T>> children = getChildren();
		return children == null || children.isEmpty();
	}
}
