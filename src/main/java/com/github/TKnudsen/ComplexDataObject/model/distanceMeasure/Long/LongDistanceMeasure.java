package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Long;

import java.io.Serializable;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;

/**
 * <p>
 * Basic class for all Long distance measures.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public abstract class LongDistanceMeasure implements IDistanceMeasure<Long>, Serializable {

	private static final long serialVersionUID = 1L;

	public double applyAsDouble(Long t, Long u) {
		return getDistance(t, u);
	}

	public double dist(Long a, Long b) {
		return getDistance(a, b);
	}

	@Override
	public String getDescription() {
		return getName();
	}
}
