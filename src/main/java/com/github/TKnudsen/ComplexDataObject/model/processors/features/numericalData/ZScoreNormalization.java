package com.github.TKnudsen.ComplexDataObject.model.processors.features.numericalData;

import java.util.ArrayList;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectorContainer;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * Standardizes numerical feature vectors per feature dimension: subtracts the
 * dimension mean and divides by the dimension standard deviation, so that each
 * feature ends up with mean 0 and standard deviation 1 (z-score). A dimension
 * whose standard deviation is zero or undefined is only mean-centered, to avoid
 * division by zero.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ZScoreNormalization implements INumericalFeatureVectorProcessor {

	@Override
	public void process(List<NumericalFeatureVector> data) {
		if (data.size() < 1)
			return;

		int dimensions = data.get(0).sizeOfFeatures();
		for (int i = 0; i < dimensions; i++) {
			List<Double> columnValues = new ArrayList<>();
			for (NumericalFeatureVector fv : data)
				columnValues.add(fv.getFeature(i).getFeatureValue());

			StatisticsSupport statistics = new StatisticsSupport(columnValues);
			double mean = statistics.getMean();
			double std = statistics.getStandardDeviation();

			boolean scale = !Double.isNaN(std) && std != 0.0;
			for (NumericalFeatureVector fv : data) {
				double value = fv.getFeature(i).getFeatureValue();
				fv.getFeature(i).setFeatureValue(scale ? (value - mean) / std : value - mean);
			}
		}
	}

	@Override
	public void process(NumericalFeatureVectorContainer container) {
		List<NumericalFeatureVector> data = new ArrayList<>();
		for (NumericalFeatureVector fv : container)
			data.add(fv);
		process(data);
	}

	@Override
	public DataProcessingCategory getPreprocessingCategory() {
		return DataProcessingCategory.DATA_NORMALIZATION;
	}
}
