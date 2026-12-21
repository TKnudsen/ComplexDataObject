package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasureTools;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.ManhattanDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.MeanPairedEuclideanDistance;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.SumOfSquaredErrors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.WeightedEuclideanDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.EuclideanDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.FeatureVectorDistanceMeasureFactory;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.NumericalFeatureVectorDistanceMeasure;

/**
 * <p>
 * Checks migrated numerical distances and consistent feature-vector adaptation.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class DistanceMigrationTest {

	@Test
	public void squaredErrorPreservesTheOriginalFormulaAndDirection() {
		var distance = new SumOfSquaredErrors();
		assertEquals(25, distance.getDistance(new double[]{0, 0}, new double[]{3, 4}), 0);
		assertEquals(0, distance.getDistance(new double[]{3, 4}, new double[]{3, 4}), 0);
		assertEquals(0, distance.getDistance(new double[0], new double[0]), 0);
		assertTrue(Double.isNaN(distance.getDistance(null, new double[0])));
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[]{1}, new double[]{1, 2}));
	}

	@Test
	public void pairedDistanceAveragesPointDistancesRatherThanFlatteningOrSquaringThem() {
		var distance = new MeanPairedEuclideanDistance();
		double[] first = {0, 0, 0, 0};
		double[] second = {3, 0, 4, 6};
		assertEquals(5.5, distance.getDistance(first, second), 0);
		assertEquals(5.5, distance.getDistance(second, first), 0);
		assertEquals(0, distance.getDistance(second, second), 0);
		assertEquals(5e200, distance.getDistance(new double[]{0, 0}, new double[]{3e200, 4e200}), 1e185);
	}

	@Test
	public void pairedDistanceDoesNotOverflowWhenTheMeanIsRepresentable() {
		var distance = new MeanPairedEuclideanDistance();
		double maximum = Double.MAX_VALUE;
		assertEquals(maximum, distance.getDistance(new double[]{maximum, maximum, 0, 0}, new double[4]), 0);
		assertEquals(maximum, distance.getDistance(new double[4], new double[]{maximum, maximum, 0, 0}), 0);
		assertEquals(maximum * 0.75,
				distance.getDistance(new double[]{maximum, maximum / 2, 0, 0}, new double[4]), Math.ulp(maximum));
		assertEquals(maximum * 0.5,
				distance.getDistance(new double[]{maximum, 0, maximum, 0, 0, 0, 0, 0}, new double[8]), 0);
	}

	@Test
	public void pairedDistanceRetainsSubnormalAndUndefinedInputResults() {
		var distance = new MeanPairedEuclideanDistance();
		assertEquals(Double.MIN_VALUE,
				distance.getDistance(new double[]{0, Double.MIN_VALUE, Double.MIN_VALUE, 0, 0, 0}, new double[6]), 0);
		assertEquals(Double.POSITIVE_INFINITY,
				distance.getDistance(new double[]{Double.POSITIVE_INFINITY, 0, 0, 0}, new double[4]), 0);
		assertTrue(Double.isNaN(distance.getDistance(
				new double[]{Double.POSITIVE_INFINITY, Double.NaN, 0, 0}, new double[4])));
		assertTrue(Double.isNaN(distance.getDistance(
				new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.NaN, 0, 0, 0}, new double[6])));
	}

	@Test
	public void malformedPointRepresentationsAreRejectedInsteadOfSilentlyLosingCoordinates() {
		var distance = new MeanPairedEuclideanDistance();
		assertThrows(NullPointerException.class, () -> distance.getDistance(null, new double[]{1, 2}));
		for (double[] invalid : new double[][]{new double[0], {1}, {1, 2, 3}})
			assertThrows(IllegalArgumentException.class, () -> distance.getDistance(invalid, invalid));
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[]{1, 2}, new double[]{1, 2, 3, 4}));
	}

	@Test
	public void numericalAdapterPreservesEachUnderlyingArrayMeasure() {
		double[] first = {1, 2}, second = {4, 6};
		var firstVector = NumericalFeatureVectors.createNumericalFeatureVector(first);
		var secondVector = NumericalFeatureVectors.createNumericalFeatureVector(second);
		List<IDistanceMeasure<double[]>> measures = List.of(
				new com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.EuclideanDistanceMeasure(),
				new ManhattanDistanceMeasure(), new SumOfSquaredErrors(),
				new WeightedEuclideanDistanceMeasure(List.of(2.0, 0.5)));
		for (var measure : measures) {
			var adapter = new NumericalFeatureVectorDistanceMeasure(measure);
			assertEquals(measure.getDistance(first, second), adapter.getDistance(firstVector, secondVector), 0);
			assertEquals(measure.getDistance(first, second), adapter.applyAsDouble(firstVector, secondVector), 0);
			assertEquals(measure.getName(), adapter.getName());
			assertEquals(measure.getDescription(), adapter.getDescription());
		}
	}

	@Test
	public void featureVectorEuclideanRejectsThePreviouslyTruncatedDimensionMismatch() {
		var distance = new EuclideanDistanceMeasure();
		var first = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{1});
		var second = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{1, 100});
		assertThrows(IllegalArgumentException.class, () -> distance.getDistance(first, second));
		assertThrows(IllegalArgumentException.class, () -> distance.applyAsDouble(first, second));
		assertEquals(5, distance.getDistance(NumericalFeatureVectors.createNumericalFeatureVector(new double[]{0, 0}),
				NumericalFeatureVectors.createNumericalFeatureVector(new double[]{3, 4})), 0);
		assertTrue(Double.isNaN(distance.getDistance(null, second)));
		var factoryDistance = FeatureVectorDistanceMeasureFactory.createDistanceMeasure(List.of(first, second));
		assertThrows(IllegalArgumentException.class, () -> factoryDistance.getDistance(first, second));
	}

	@Test
	public void everyAdvertisedFactoryNameResolvesAndLegacyChebyshevSpellingStillWorks() {
		for (String name : DoubleDistanceMeasureTools.distanceMeasures())
			assertTrue(Double.isFinite(DoubleDistanceMeasureTools.getDistFunction(name)
					.getDistance(new double[]{1, 2}, new double[]{3, 4})));
		assertEquals(4, DoubleDistanceMeasureTools.getDistFunction("ChebyShevDistanceMeasure")
				.getDistance(new double[]{0, 0}, new double[]{3, 4}), 0);
		assertTrue(DoubleDistanceMeasureTools.getDistFunction("SumOfSquaredErrors") instanceof SumOfSquaredErrors);
		assertTrue(DoubleDistanceMeasureTools.getDistFunction("MeanPairedEuclideanDistance")
				instanceof MeanPairedEuclideanDistance);
	}
}
