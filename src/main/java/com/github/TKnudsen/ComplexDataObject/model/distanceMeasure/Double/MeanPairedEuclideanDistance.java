package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

import java.util.Objects;

/**
 * <p>
 * Computes the mean Euclidean distance between corresponding two-dimensional
 * points. Each array stores all first coordinates followed by all second
 * coordinates: [x0, ..., xn, y0, ..., yn]. This preserves the shared calculation
 * of ToolsLib's original DFT and PIP distances, without depending on either
 * representation. Inputs must have equal, positive, even lengths.
 * </p>
 *
 * @version 1.01
 * @since 2011
 */
public class MeanPairedEuclideanDistance extends DoubleDistanceMeasure {

	private static final long serialVersionUID = 1L;

	@Override
	public double getDistance(double[] first, double[] second) {
		Objects.requireNonNull(first, "First point array");
		Objects.requireNonNull(second, "Second point array");
		if (first.length != second.length || first.length == 0 || first.length % 2 != 0)
			throw new IllegalArgumentException("Point arrays require equal, positive, even lengths");
		int count = first.length / 2;
		double sum = 0;
		double scale = 0;
		for (int i = 0; i < count; i++) {
			double distance = Math.hypot(first[i] - second[i], first[count + i] - second[count + i]);
			sum += distance;
			scale = Math.max(scale, distance);
		}
		// Retain ordinary and subnormal results, including NaN/infinity propagation.
		if (!Double.isInfinite(sum) || !Double.isFinite(scale))
			return sum / count;

		// The individual distances are finite; only their sum overflowed.
		double normalizedSum = 0;
		for (int i = 0; i < count; i++)
			normalizedSum += Math.hypot(first[i] - second[i], first[count + i] - second[count + i]) / scale;
		return scale * (normalizedSum / count);
	}

	@Override
	public String getName() {
		return "Mean Paired Euclidean Distance";
	}
}
