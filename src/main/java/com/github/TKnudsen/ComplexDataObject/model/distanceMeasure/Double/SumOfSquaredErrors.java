package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

/**
 * <p>
 * Computes the sum of squared coordinate differences. Migrated from ToolsLib's
 * original implementation. This is squared Euclidean dissimilarity, without
 * the square root, and does not satisfy the triangle inequality.
 * Null inputs return NaN; unequal lengths are rejected.
 * </p>
 *
 * @version 1.0
 * @since 2012
 */
public class SumOfSquaredErrors extends DoubleDistanceMeasure {

	private static final long serialVersionUID = 8840634833751691909L;

	@Override
	public double getDistance(double[] first, double[] second) {
		if (first == null || second == null)
			return Double.NaN;
		if (first.length != second.length)
			throw new IllegalArgumentException(getName() + ": given arrays have different length");
		double sum = 0;
		for (int i = 0; i < first.length; i++) {
			double difference = first[i] - second[i];
			sum += difference * difference;
		}
		return sum;
	}

	@Override
	public String getName() {
		return "Sum of Squared Errors";
	}
}
