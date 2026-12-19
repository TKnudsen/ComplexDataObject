package com.github.TKnudsen.ComplexDataObject.model.processors.features.numericalData;

import java.util.ArrayList;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectorContainer;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory;

/**
 * <p>
 * Mean-centers numerical feature vectors by subtracting, for every feature
 * dimension, the mean value computed across the given list of vectors.
 * </p>
 *
 * @author Christian Ritter
 *
 */
public class MeanNormalization implements INumericalFeatureVectorProcessor {

	@Override
	public void process(List<NumericalFeatureVector> data) {
		if (data.size() < 1)
			return;
		for (int i = 0; i < data.get(0).sizeOfFeatures(); i++) {
			double mean = 0.0;
			int sum = 0;
			for (NumericalFeatureVector fv : data) {
				mean += fv.getFeature(i).getFeatureValue();
				sum++;
			}
			mean = mean / sum;
			for (NumericalFeatureVector fv : data) {
				fv.getFeature(i).setFeatureValue(fv.getFeature(i).getFeatureValue() - mean);
			}
		}
	}

	@Override
	public DataProcessingCategory getPreprocessingCategory() {
		return DataProcessingCategory.DATA_NORMALIZATION;
	}

	@Override
	public void process(NumericalFeatureVectorContainer container) {
		List<NumericalFeatureVector> data = new ArrayList<>();
		for (NumericalFeatureVector fv : container)
			data.add(fv);
		process(data);
	}

}
