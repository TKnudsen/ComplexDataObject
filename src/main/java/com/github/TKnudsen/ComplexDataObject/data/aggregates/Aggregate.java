package com.github.TKnudsen.ComplexDataObject.data.aggregates;

import java.util.List;

/**
 * A domain-agnostic "aggregate of items": a backend-defined group of
 * {@code T} (e.g. a cluster of poses, a bin of data rows, ...) exposed to
 * view code without exposing whatever internal representation (feature
 * vectors, distance measures, a specific clustering library's types, ...)
 * the backend used to produce it. A view needing to render an aggregate
 * (a dendrogram node, a node-link node, a legend entry) only ever needs
 * this -- never the backend's own cluster/vector types.
 *
 * <p>
 * Plain "aggregate", not "visual aggregate": this interface's own contract
 * (group items, pick a representative, a label) has nothing to do with
 * visualization -- it reads that way only because the view layer happens to
 * be one of its consumers. Lives here, in the one repository every other
 * repository in this ecosystem already depends on, rather than inside a
 * rendering-focused library, for exactly that reason.
 * </p>
 *
 * @param <T> the raw item type (e.g. a pose frame, a data row)
 * @version 1.0
 * @since 2026
 */
public interface Aggregate<T> {

	/** Every item this aggregate groups. */
	List<T> getElements();

	/** A single representative item (e.g. the medoid closest to the backend's centroid), or {@code null} if none is meaningful. */
	T getRepresentative();

	default int size() {
		return getElements().size();
	}

	String getLabel();
}
