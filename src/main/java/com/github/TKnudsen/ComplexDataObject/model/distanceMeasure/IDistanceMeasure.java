package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure;

import java.util.function.ToDoubleBiFunction;

import com.github.TKnudsen.ComplexDataObject.data.interfaces.ISelfDescription;

/**
 * <p>
 * Models distance or dissimilarity between two objects of the same type.
 * Smaller values indicate closer objects; this is not a similarity-score contract.
 * Measures need not satisfy every metric axiom, such as the triangle inequality.
 * Implementations document their scale, domain restrictions and undefined-input
 * behavior. Feature normalization and feature ordering belong to the input contract;
 * they must not change implicitly when adapting an input representation.
 * </p>
 *
 * @version 1.02
 * @since 2017
 */
public interface IDistanceMeasure<T> extends ToDoubleBiFunction<T, T>, ISelfDescription {

	public double getDistance(T o1, T o2);
}
