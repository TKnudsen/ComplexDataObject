package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double;

/**
 * <p>
 * Computes absolute Pearson correlation dissimilarity, 1 minus abs(r), in [0, 1].
 * Both perfect positive correlation and perfect anticorrelation have distance
 * zero; uncorrelated variation has distance one. Use explicitly when reversed
 * patterns should count as equivalent. This is the distance-oriented counterpart
 * of ToolsLib's original absolute-correlation score. Undefined-input policies
 * match CorrelationDistance. The triangle inequality is not guaranteed.
 * </p>
 *
 * @version 1.02
 * @since 2011
 */
public class AbsoluteCorrelationDistance extends CorrelationDistance {

	private static final long serialVersionUID = 1L;

	@Override
	public double getDistance(double[] first, double[] second) {
		return 1.0 - Math.abs(signedCosine(first, second, true));
	}

	@Override
	public String getName() {
		return "Absolute Correlation Distance";
	}
}
