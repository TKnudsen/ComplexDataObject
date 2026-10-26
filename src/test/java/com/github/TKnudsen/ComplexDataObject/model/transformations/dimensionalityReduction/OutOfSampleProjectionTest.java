package com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.LinkedHashMap;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;

/**
 * <p>
 * Regression checks for projection of unseen inputs without changing fitted
 * coordinates or the training mapping.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class OutOfSampleProjectionTest {
	/**
	 * Checks single and batch APIs, midpoint interpolation and fixed references.
	 */
	@Test
	public void projectsUnseenInputsWithoutRefitting() {
		FixedProjection projection = new FixedProjection();
		NumericalFeatureVector result = projection.transform(1.0).get(0);
		assertNotNull(result);
		assertArrayEquals(new double[] { 0.5, 0.5 }, result.getVector(), 1e-12);
		assertArrayEquals(result.getVector(), projection.transform(List.of(1.0)).get(0).getVector(), 1e-12);
		assertEquals(2, projection.getMapping().size());
		assertArrayEquals(new double[] { 0.0, 0.0 }, projection.transform(0.0).get(0).getVector(), 0.0);
		assertArrayEquals(new double[] { 1.0, 1.0 }, projection.transform(2.0).get(0).getVector(), 0.0);
	}

	/**
	 * Rejects invalid distances rather than creating invalid colors downstream.
	 */
	@Test(expected = IllegalArgumentException.class)
	public void rejectsNonfiniteQueries() {
		new FixedProjection().transform(Double.NaN);
	}

	/**
	 * <p>
	 * Small fitted embedding whose unseen inputs exercise the shared base class.
	 * </p>
	 *
	 * @version 1.0
	 * @since 2026
	 */
	private static final class FixedProjection extends DimensionalityReduction<Double> {
		/**
		 * Supplies two fixed reference positions and their source-domain distances.
		 */
		private FixedProjection() {
			featureVectors = List.of(0.0, 2.0);
			distanceMeasure = (first, second) -> Math.abs(first - second);
			outputDimensionality = 2;
			calculateDimensionalityReduction();
		}

		/**
		 * Initializes the controlled fitted mapping.
		 */
		@Override
		public void calculateDimensionalityReduction() {
			mapping = new LinkedHashMap<>();
			mapping.put(0.0, vector(0.0));
			mapping.put(2.0, vector(1.0));
		}

		/**
		 * Creates a two-dimensional reference position.
		 *
		 * @param value shared coordinate value
		 * @return reference vector
		 */
		private static NumericalFeatureVector vector(double value) {
			return new NumericalFeatureVector(List.of(new NumericalFeature("x", value), new NumericalFeature("y", value)));
		}
	}
}
