package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Long;

/**
 * <p>
 * Absolute difference between two Long values.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class AbsoluteLongDistance extends LongDistanceMeasure {

	private static final long serialVersionUID = 1L;

	@Override
	public double getDistance(Long o1, Long o2) {
		if (o1 == null || o2 == null)
			throw new NullPointerException(getName() + ": given value was null");

		return Math.abs(o2 - o1);
	}

	@Override
	public String getName() {
		return "Absolute Long Distance";
	}

}
