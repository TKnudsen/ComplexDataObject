package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

import java.util.List;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.WeightedDistanceMeasure;

/**
 * <p>
 * Computes a weighted Euclidean distance between two double arrays,
 * weighting each dimension's squared difference before taking the square
 * root; missing/NaN values contribute the configured null value. The bounded
 * overload supports per-call early abandonment without changing the exact,
 * unbounded calculation.
 * </p>
 *
 * @version 1.01
 * @since 2016
 */
public class WeightedEuclideanDistanceMeasure extends WeightedDistanceMeasure<double[]> {

	public WeightedEuclideanDistanceMeasure(List<Double> weights) {
		super(weights);
	}

	public WeightedEuclideanDistanceMeasure(List<Double> weights, double nullValue) {
		super(weights, nullValue);
	}

	@Override
	public String getDescription() {
		return "Calculated the weighted Euclidean distance.";
	}

	@Override
	public double getDistance(double[] o1, double[] o2) {
		if (o1.length != o2.length || o1.length != getWeights().size())
			throw new IllegalArgumentException(getName() + ": given arrays have different length");

		int length = o1.length;
		double result = 0;

		for (int i = 0; i < length; i++) {
			if (!Double.isNaN(o1[i] + o2[i]))
				result += getWeights().get(i) * Math.pow((o1[i] - o2[i]), 2);
			else
				result += getNullValue() * getWeights().get(i);
		}

		return Math.sqrt(result);
	}

	/**
	 * Computes the exact weighted distance when it is at most maxDistance, or
	 * returns positive infinity once the accumulated contributions prove the
	 * distance exceeds that bound. The bound is in ordinary distance units;
	 * equality is retained. No cutoff is stored on this measure.
	 *
	 * <p>
	 * Finite bounds require finite, nonnegative weights and a finite, nonnegative
	 * missing-value contribution. All weights are validated before abandonment.
	 * Positive infinity delegates to the existing unbounded calculation, including
	 * its input policies. Exceptional arithmetic also uses exact evaluation so a
	 * later undefined contribution cannot be hidden by early abandonment.
	 * </p>
	 *
	 * @param o1 first numerical array
	 * @param o2 second numerical array, with the same length and coordinate order
	 * @param maxDistance nonnegative distance bound, or positive infinity for no bound
	 * @return the exact distance if within the bound, positive infinity if outside,
	 *         or NaN if exact evaluation is undefined
	 * @throws IllegalArgumentException if the bound is NaN or negative, the lengths
	 *         differ, or finite-bound evaluation has unsupported weights or a missing-value contribution
	 */
	public double getDistance(double[] o1, double[] o2, double maxDistance) {
		if (Double.isNaN(maxDistance) || maxDistance < 0)
			throw new IllegalArgumentException("Distance bound must be nonnegative and not NaN");
		if (maxDistance == Double.POSITIVE_INFINITY)
			return getDistance(o1, o2);

		List<Double> weights = getWeights();
		if (o1.length != o2.length || o1.length != weights.size())
			throw new IllegalArgumentException(getName() + ": given arrays have different length");
		double nullValue = getNullValue();
		if (!Double.isFinite(nullValue) || nullValue < 0)
			throw new IllegalArgumentException("Bounded distance requires a finite, nonnegative missing-value contribution");

		boolean exactEvaluationRequired = false;
		for (int i = 0; i < weights.size(); i++) {
			Double weight = weights.get(i);
			if (weight == null || !Double.isFinite(weight) || weight < 0)
				throw new IllegalArgumentException("Bounded distance requires finite, nonnegative weights");
			if (Double.isInfinite(o1[i]) || Double.isInfinite(o2[i]))
				exactEvaluationRequired = true;
			if (weight == 0 && !Double.isNaN(o1[i] + o2[i])) {
				double difference = o1[i] - o2[i];
				if (!Double.isFinite(difference * difference))
					exactEvaluationRequired = true;
			}
		}
		if (exactEvaluationRequired) {
			double distance = getDistance(o1, o2);
			return distance > maxDistance ? Double.POSITIVE_INFINITY : distance;
		}

		double squaredBound = maxDistance * maxDistance;
		double sum = 0;
		for (int i = 0; i < o1.length; i++) {
			if (!Double.isNaN(o1[i] + o2[i]))
				sum += weights.get(i) * Math.pow(o1[i] - o2[i], 2);
			else
				sum += nullValue * weights.get(i);
			// Confirm in distance units to preserve equality at floating-point boundaries.
			if (sum > squaredBound && Math.sqrt(sum) > maxDistance)
				return Double.POSITIVE_INFINITY;
		}
		return Math.sqrt(sum);
	}

	@Override
	public String getName() {
		return "WeightedEuclidean";
	}

}