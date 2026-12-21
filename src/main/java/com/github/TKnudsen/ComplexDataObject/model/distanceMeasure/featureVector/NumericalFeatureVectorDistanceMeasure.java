package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector;

import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;

/**
 * <p>
 * Adapts a numerical array distance to numerical feature vectors without
 * reimplementing the calculation. Coordinates must use the same feature order,
 * units and preprocessing. The underlying measure defines dimensionality,
 * missing-value and null-input behavior. No normalization or truncation is applied.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class NumericalFeatureVectorDistanceMeasure implements IDistanceMeasure<NumericalFeatureVector> {

	private final IDistanceMeasure<double[]> distanceMeasure;

	public NumericalFeatureVectorDistanceMeasure(IDistanceMeasure<double[]> distanceMeasure) {
		this.distanceMeasure = Objects.requireNonNull(distanceMeasure);
	}

	@Override
	public double getDistance(NumericalFeatureVector first, NumericalFeatureVector second) {
		return distanceMeasure.getDistance(first == null ? null : first.getVector(),
				second == null ? null : second.getVector());
	}

	@Override
	public double applyAsDouble(NumericalFeatureVector first, NumericalFeatureVector second) {
		return getDistance(first, second);
	}

	@Override
	public String getName() {
		return distanceMeasure.getName();
	}

	@Override
	public String getDescription() {
		return distanceMeasure.getDescription();
	}
}
