package com.github.TKnudsen.ComplexDataObject.model.processors.features.numericalData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectorContainer;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory;

/**
 * <p>
 * Removes numerical features with the same finite value in every vector.
 * Operates in place and preserves vector identities and retained feature order.
 * Missing or non-finite values are not treated as a constant. Equality is
 * exact; small but real differences are retained. Schema mismatches fail before
 * mutation.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ConstantFeatureRemover implements INumericalFeatureVectorProcessor {

	private List<String> removedFeatureNames = Collections.emptyList();

	@Override
	public void process(NumericalFeatureVectorContainer container) {
		List<NumericalFeatureVector> data = new ArrayList<>();
		container.forEach(data::add);
		List<String> constant = findConstants(data);
		for (String name : constant)
			container.remove(name);
		removedFeatureNames = List.copyOf(constant);
	}

	@Override
	public void process(List<NumericalFeatureVector> data) {
		List<String> constant = findConstants(data);
		for (NumericalFeatureVector vector : data)
			for (String name : constant)
				vector.removeFeature(name);
		removedFeatureNames = List.copyOf(constant);
	}

	private List<String> findConstants(List<NumericalFeatureVector> data) {
		Objects.requireNonNull(data, "data");
		removedFeatureNames = Collections.emptyList();
		if (data.isEmpty())
			return Collections.emptyList();
		NumericalFeatureVector first = Objects.requireNonNull(data.get(0), "feature vector");
		int dimensions = first.getSize();
		for (NumericalFeatureVector vector : data) {
			Objects.requireNonNull(vector, "feature vector");
			if (vector.getSize() != dimensions)
				throw new IllegalArgumentException("ConstantFeatureRemover: incompatible feature dimensions");
			for (int d = 0; d < dimensions; d++)
				if (!Objects.equals(first.getFeature(d).getFeatureName(), vector.getFeature(d).getFeatureName()))
					throw new IllegalArgumentException("ConstantFeatureRemover: incompatible feature order");
		}
		List<String> constant = new ArrayList<>();
		for (int d = 0; d < dimensions; d++) {
			double value = first.get(d);
			boolean same = Double.isFinite(value);
			for (NumericalFeatureVector vector : data)
				if (!Double.isFinite(vector.get(d)) || vector.get(d) != value) {
					same = false;
					break;
				}
			if (same)
				constant.add(first.getFeature(d).getFeatureName());
		}
		return constant;
	}

	/** @return immutable names removed by the most recent processing call */
	public List<String> getRemovedFeatureNames() {
		return removedFeatureNames;
	}

	@Override
	public DataProcessingCategory getPreprocessingCategory() {
		return DataProcessingCategory.DATA_REDUCTION;
	}
}
