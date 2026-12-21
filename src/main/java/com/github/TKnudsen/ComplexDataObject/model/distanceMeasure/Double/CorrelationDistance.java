package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

/**
 * <p>
 * Computes signed Pearson correlation dissimilarity, 1 minus r, in [0, 2].
 * Positive affine relationships have distance zero, uncorrelated variation one,
 * and perfect anticorrelation two. Means are removed before comparison; input
 * offsets and positive scale factors do not affect the result. This is the
 * distance-oriented counterpart of ToolsLib's original signed correlation.
 * Constant, empty or nonfinite inputs yield NaN. Nulls and unequal lengths are
 * rejected. The triangle inequality is not guaranteed.
 * </p>
 *
 * @version 1.01
 * @since 2011
 */
public class CorrelationDistance extends CosineDistance {

	private static final long serialVersionUID = 1L;

	@Override
	public double getDistance(double[] first, double[] second) {
		return 1.0 - signedCosine(first, second, true);
	}

	@Override
	public String getName() {
		return "Correlation Distance";
	}
}
