package com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleBiFunction;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataTransformationCategory;

/**
 * <p>
 * Basis for dimensionality reduction algorithms. Maintains generalizable data
 * structures.
 * </p>
 *
 * @version 1.06
 * @since 2012
 */
public abstract class DimensionalityReduction<X> implements IDimensionalityReduction<X, NumericalFeatureVector> {

	/**
	 * feature vectors for the model creation and dimensionality reduction
	 */
	protected List<? extends X> featureVectors;

	/**
	 * used by many routines to calculate pairwise distances
	 */
	protected ToDoubleBiFunction<? super X, ? super X> distanceMeasure;

	/**
	 * the dimensionality of the manifold to be learned
	 */
	protected int outputDimensionality;

	protected Map<X, NumericalFeatureVector> mapping;

	@Override
	public DataTransformationCategory getDataTransformationCategory() {
		return DataTransformationCategory.DIMENSION_REDUCTION;
	}

	@Override
	public Map<X, NumericalFeatureVector> getMapping() {
		return mapping;
	}

	@Override
	public List<NumericalFeatureVector> transform(X inputObject) {
		if (getMapping() == null)
			throw new NullPointerException("mapping is null: dimensionality-reduction model not calculated yet?");

		if (getMapping().get(inputObject) != null)
			return Arrays.asList(new NumericalFeatureVector[]{getMapping().get(inputObject)});

		List<X> lst = new ArrayList<>();
		lst.add(inputObject);
		return transform(lst);
	}

	/**
	 * Uses the model to transform given data to the mapped space. Does not build a
	 * new model!
	 */
	@Override
	public List<NumericalFeatureVector> transform(List<X> inputObjects) {
		if (inputObjects == null)
			throw new NullPointerException("DimensionalityReduction: input objects must not be null");

		if (inputObjects.size() == 0)
			throw new IllegalArgumentException("DimensionalityReduction: input objects' size was 0");

		if (getMapping() == null)
			throw new NullPointerException("mapping is null: dimensionality-reduction model not calculated yet?");

		List<NumericalFeatureVector> output = new ArrayList<>();
		for (X x : inputObjects)
			if (getMapping().containsKey(x))
				output.add(getMapping().get(x));
			else {
				NumericalFeatureVector projected = projectUnseen(x);
				output.add(projected);
				if (projected == null)
					System.err.println(
							"DimensionalityReduction: input object identified that was not used for model building. null value added.");
			}

		return output;
	}

	/**
	 * Interpolates an unseen input from up to four fitted neighbors when a distance
	 * measure is available. Native transform implementations (such as PCA) override
	 * the public transform method and retain their own behavior. Fitted coordinates
	 * and the training mapping are not modified.
	 *
	 * @param inputObject
	 *            unseen input in the model's original domain
	 * @return independent interpolated vector, or null if interpolation is
	 *         unavailable
	 * @throws IllegalArgumentException
	 *             if a distance is negative or nonfinite
	 */
	private NumericalFeatureVector projectUnseen(X inputObject) {
		if (distanceMeasure == null || getMapping().isEmpty()) {
			return null;
		}
		Map<X, Double> distances = new LinkedHashMap<>();
		for (X reference : getMapping().keySet()) {
			double distance = distanceMeasure.applyAsDouble(inputObject, reference);
			if (!Double.isFinite(distance) || distance < 0.0) {
				throw new IllegalArgumentException("Projection distances must be finite and nonnegative.");
			}
			distances.put(reference, distance);
		}
		List<X> neighbors = new ArrayList<>(distances.keySet());
		neighbors.sort(Comparator.comparingDouble(distances::get));
		double minimum = distances.get(neighbors.get(0));
		double[] coordinates = new double[outputDimensionality];
		double total = 0.0;
		for (int i = 0; i < Math.min(4, neighbors.size()); i++) {
			X reference = neighbors.get(i);
			double distance = distances.get(reference);
			double weight = minimum == 0.0
					? (distance == 0.0 ? 1.0 : 0.0)
					: Math.pow(minimum / distance, 2);
			double[] position = getMapping().get(reference).getVector();
			for (int d = 0; d < coordinates.length; d++) {
				coordinates[d] += weight * position[d];
			}
			total += weight;
		}
		List<NumericalFeature> features = new ArrayList<>();
		for (int d = 0; d < coordinates.length; d++) {
			features.add(new NumericalFeature("dim" + d, coordinates[d] / total));
		}
		return new NumericalFeatureVector(features);
	}

	@Override
	public int getOutputDimensionality() {
		return outputDimensionality;
	}

	public void setOutputDimensionality(int outputDimensionality) {
		this.outputDimensionality = outputDimensionality;

		this.mapping = null;
	}

}
