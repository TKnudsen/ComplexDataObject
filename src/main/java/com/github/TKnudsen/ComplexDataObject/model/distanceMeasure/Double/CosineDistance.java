package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

import java.util.Objects;

import org.apache.commons.math3.stat.descriptive.moment.Mean;
import org.apache.commons.math3.util.MathArrays;

/**
 * <p>
 * Computes cosine dissimilarity, 1 minus the signed normalized dot product,
 * in [0, 2]. Same directions have distance zero, orthogonal directions one,
 * and opposite directions two. Unlike ToolsLib's original similarity and
 * Java-ML's clipped distance, genuine negative similarities are retained.
 * Zero-norm, empty or nonfinite inputs yield NaN. Nulls and unequal lengths
 * are rejected. This dissimilarity does not satisfy the triangle inequality.
 * </p>
 *
 * @version 1.0
 * @since 2013
 */
public class CosineDistance extends DoubleDistanceMeasure {

	private static final long serialVersionUID = 1L;

	@Override
	public double getDistance(double[] first, double[] second) {
		return 1.0 - signedCosine(first, second, false);
	}

	/**
	 * Computes a signed normalized dot product, optionally after removing means.
	 * Positive rescaling avoids overflow and underflow without changing direction
	 * or Pearson correlation. Input arrays are never changed.
	 */
	protected static double signedCosine(double[] first, double[] second, boolean centered) {
		Objects.requireNonNull(first, "First vector");
		Objects.requireNonNull(second, "Second vector");
		if (first.length != second.length)
			throw new IllegalArgumentException("Vectors must have equal lengths");
		if (first.length == 0)
			return Double.NaN;

		double firstScale = 0, secondScale = 0;
		for (int i = 0; i < first.length; i++) {
			if (!Double.isFinite(first[i]) || !Double.isFinite(second[i]))
				return Double.NaN;
			firstScale = Math.max(firstScale, Math.abs(first[i]));
			secondScale = Math.max(secondScale, Math.abs(second[i]));
		}
		if (firstScale == 0 || secondScale == 0)
			return Double.NaN;

		double[] scaledFirst;
		double[] scaledSecond;
		if (centered) {
			scaledFirst = centeredAndScaled(first);
			scaledSecond = centeredAndScaled(second);
		} else {
			scaledFirst = new double[first.length];
			scaledSecond = new double[second.length];
			for (int i = 0; i < first.length; i++) {
				scaledFirst[i] = first[i] / firstScale;
				scaledSecond[i] = second[i] / secondScale;
			}
		}

		double firstNorm = Math.sqrt(MathArrays.linearCombination(scaledFirst, scaledFirst));
		double secondNorm = Math.sqrt(MathArrays.linearCombination(scaledSecond, scaledSecond));
		if (firstNorm == 0 || secondNorm == 0)
			return Double.NaN;
		double similarity = MathArrays.linearCombination(scaledFirst, scaledSecond) / firstNorm / secondNorm;
		// Only remove floating-point excursions, not negative similarities.
		return Math.max(-1.0, Math.min(1.0, similarity));
	}

	/**
	 * Removes a common offset before rescaling so representable variations on a
	 * large baseline are not rounded away. Halving is needed only when subtracting
	 * finite values of opposite signs would overflow. Input values are not changed.
	 */
	private static double[] centeredAndScaled(double[] values) {
		double[] shifted = new double[values.length];
		boolean overflow = false;
		for (int i = 0; i < values.length; i++) {
			shifted[i] = values[i] - values[0];
			overflow |= !Double.isFinite(shifted[i]);
		}
		if (overflow)
			for (int i = 0; i < values.length; i++)
				shifted[i] = values[i] * 0.5 - values[0] * 0.5;

		double scale = 0;
		for (double value : shifted)
			scale = Math.max(scale, Math.abs(value));
		if (scale == 0)
			return shifted;
		for (int i = 0; i < shifted.length; i++)
			shifted[i] /= scale;

		double mean = new Mean().evaluate(shifted);
		for (int i = 0; i < shifted.length; i++)
			shifted[i] -= mean;
		return shifted;
	}

	@Override
	public String getName() {
		return "Cosine Distance";
	}
}
