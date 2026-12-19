package com.github.TKnudsen.ComplexDataObject.model.processors.features.numericalData;

import java.util.ArrayList;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectorContainer;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory;

/**
 * <p>
 * Applies the logistic sigmoid function to each feature value, squashing it
 * into the open interval (0, 1).
 * </p>
 *
 * @author Christian Ritter
 *
 */
public class SigmoidNormalization implements INumericalFeatureVectorProcessor {

	@Override
	public void process(List<NumericalFeatureVector> data) {
		for (NumericalFeatureVector fv : data) {
			for (NumericalFeature f : fv.getVectorRepresentation()) {
				f.setFeatureValue(1.0 / (1.0 + Math.exp(-f.getFeatureValue())));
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
