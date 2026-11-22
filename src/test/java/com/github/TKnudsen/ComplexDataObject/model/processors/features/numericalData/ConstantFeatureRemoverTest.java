package com.github.TKnudsen.ComplexDataObject.model.processors.features.numericalData;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectorContainer;

/**
 * <p>
 * Verifies exact constant detection and consistent feature removal.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ConstantFeatureRemoverTest {
	@Test
	public void removesConstantsAndPreservesOrderIdentityAndSmallDifferences() {
		var first = vector(4, 1, 2);
		var second = vector(4, 1 + 1e-12, 3);
		var processor = new ConstantFeatureRemover();
		processor.process(List.of(first, second));
		assertEquals(List.of("f0"), processor.getRemovedFeatureNames());
		assertEquals(2, first.getSize());
		assertEquals("f1", first.getFeature(0).getFeatureName());
		assertEquals(1, first.get(0), 0);
		assertEquals(3, second.get(1), 0);
	}

	@Test
	public void containerSchemaAndVectorsLoseTheSameDimensions() {
		var first = vector(2, 3);
		var second = vector(2, 4);
		var container = new NumericalFeatureVectorContainer(List.of(first, second));
		new ConstantFeatureRemover().process(container);
		assertEquals(1, first.getSize());
		assertEquals(1, second.getSize());
		assertFalse(first.getFeatureKeySet().contains("f0"));
		assertEquals("f1", first.getFeature(0).getFeatureName());
	}

	@Test
	public void missingAndNonFiniteValuesAreNotSilentlyRemoved() {
		var first = vector(1, Double.NaN, Double.POSITIVE_INFINITY);
		var second = vector(Double.NaN, Double.NaN, Double.POSITIVE_INFINITY);
		var processor = new ConstantFeatureRemover();
		processor.process(List.of(first, second));
		assertTrue(processor.getRemovedFeatureNames().isEmpty());
		assertEquals(3, first.getSize());
	}

	@Test
	public void emptySingletonAndRepeatedCallsHaveDefinedResults() {
		var processor = new ConstantFeatureRemover();
		var single = vector(1, 2);
		processor.process(List.of(single));
		assertEquals(0, single.getSize());
		assertEquals(List.of("f0", "f1"), processor.getRemovedFeatureNames());
		processor.process(List.of());
		assertTrue(processor.getRemovedFeatureNames().isEmpty());
	}

	@Test
	public void incompatibleSchemaFailsBeforeMutatingAnyVector() {
		var first = vector(1, 2);
		try {
			new ConstantFeatureRemover().process(List.of(first, vector(1)));
			fail("Expected schema rejection");
		} catch (IllegalArgumentException expected) {
			assertEquals(2, first.getSize());
		}
	}

	private static NumericalFeatureVector vector(double... values) {
		var features = new java.util.ArrayList<NumericalFeature>();
		for (int i = 0; i < values.length; i++)
			features.add(new NumericalFeature("f" + i, values[i]));
		return new NumericalFeatureVector(features);
	}
}
