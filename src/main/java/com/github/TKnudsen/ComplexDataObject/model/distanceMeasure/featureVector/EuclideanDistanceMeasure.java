package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector;

/**
 * <p>
 * Euclidean distance for numerical feature vectors, delegating to the array
 * implementation. Coordinates must have equal lengths and matching feature order;
 * unmatched dimensions are never silently discarded.
 * </p>
 *
 * @version 1.04
 * @since 2012
 */
public class EuclideanDistanceMeasure extends NumericalFeatureVectorDistanceMeasure {

	/**
	 * 
	 */
	private static final long serialVersionUID = -2728016822703430883L;

	public EuclideanDistanceMeasure() {
		super(new com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.EuclideanDistanceMeasure());
	}

	@Override
	public String getName() {
		return "EuclideanDistanceMeasure";
	}

	@Override
	public String getDescription() {
		return "Euclidean distance measure for numerical feature vectors";
	}

	@Override
	public boolean equals(Object o) {
		if (o == this)
			return true;
		if (!(o instanceof EuclideanDistanceMeasure))
			return false;
		return true;
	}

}
