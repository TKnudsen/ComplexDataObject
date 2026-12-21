package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.AbstractList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.WeightedEuclideanDistanceMeasure;

/**
 * <p>
 * Verifies distance-unit bounds, strict boundary handling, early abandonment,
 * and preservation of the existing weighted distance and missing-value behavior.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class BoundedWeightedEuclideanDistanceTest {

	@Test
	public void ordinaryDistanceUnitsRetainEqualityAndSignalOutsideTheBound() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0, 1.0));
		double[] first = {0, 0}, second = {3, 4};
		assertEquals(5, distance.getDistance(first, second, 6), 0);
		assertEquals(5, distance.getDistance(first, second, 5), 0);
		assertEquals(Double.POSITIVE_INFINITY, distance.getDistance(first, second, 4), 0);
		assertEquals(5, distance.getDistance(first, second), 0);
		assertEquals(5, distance.getDistance(first, second, Double.POSITIVE_INFINITY), 0);
	}

	@Test
	public void zeroBoundAcceptsOnlyZeroDistanceAndDoesNotMutateTheMeasure() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0, 0.0));
		assertEquals(0, distance.getDistance(new double[]{1, 9}, new double[]{1, 100}, 0), 0);
		assertEquals(Double.POSITIVE_INFINITY,
				distance.getDistance(new double[]{1, 9}, new double[]{2, 9}, 0), 0);
		assertEquals(0, distance.getDistance(new double[]{1, 9}, new double[]{1, 9}, -0.0), 0);
		assertEquals(1, distance.getDistance(new double[]{1, 9}, new double[]{2, 9}), 0);
		assertEquals(1, distance.getDistance(new double[]{1, 9}, new double[]{2, 9}, 2), 0);
		var empty = new WeightedEuclideanDistanceMeasure(List.of());
		assertEquals(0, empty.getDistance(new double[0], new double[0], 0), 0);
	}

	@Test
	public void missingValuesUseTheExistingConfiguredContribution() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(2.0, 3.0));
		double[] first = {Double.NaN, 3}, second = {2, 1};
		assertEquals(Math.sqrt(13), distance.getDistance(first, second, Math.sqrt(13)), 0);
		assertEquals(Double.POSITIVE_INFINITY, distance.getDistance(first, second, 3), 0);
		distance.setNullValue(4);
		assertEquals(Math.sqrt(20), distance.getDistance(first, second, 5), 0);
		assertEquals(Math.sqrt(20), distance.getDistance(first, second), 0);
		distance.setNullValue(0);
		assertEquals(Math.sqrt(12), distance.getDistance(first, second, 4), 0);
	}

	@Test
	public void everyWeightIsValidatedBeforeAnEarlyExitCanHideAnInvalidConfiguration() {
		double[] first = {100, 0}, second = {0, 0};
		for (Double invalid : new Double[]{-1.0, Double.NaN, Double.POSITIVE_INFINITY,
				Double.NEGATIVE_INFINITY, null}) {
			var distance = new WeightedEuclideanDistanceMeasure(Arrays.asList(1.0, invalid));
			assertThrows(IllegalArgumentException.class, () -> distance.getDistance(first, second, 1));
		}
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0, 1.0));
		for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
			distance.setNullValue(invalid);
			assertThrows(IllegalArgumentException.class, () -> distance.getDistance(first, second, 1));
		}
	}

	@Test
	public void rejectsInvalidBoundsAndIncompatibleDimensions() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0));
		for (double invalid : new double[]{-1, Double.NaN, Double.NEGATIVE_INFINITY})
			assertThrows(IllegalArgumentException.class,
					() -> distance.getDistance(new double[]{1}, new double[]{2}, invalid));
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[]{1}, new double[]{1, 2}, 1));
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[]{1, 2}, new double[]{1, 2}, 1));
		assertThrows(NullPointerException.class, () -> distance.getDistance(null, new double[]{1}, 1));
		assertThrows(NullPointerException.class, () -> distance.getDistance(new double[]{1}, null, 1));
	}

	@Test
	public void infiniteBoundPreservesAllExistingUnboundedConfigurationPolicies() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0, -1.0));
		double[] first = {3, 4}, second = {0, 0};
		assertTrue(Double.isNaN(distance.getDistance(first, second)));
		assertTrue(Double.isNaN(distance.getDistance(first, second, Double.POSITIVE_INFINITY)));
		distance.setWeights(List.of(1.0, 1.0));
		distance.setNullValue(Double.NaN);
		assertEquals(5, distance.getDistance(first, second), 0);
		assertEquals(5, distance.getDistance(first, second, Double.POSITIVE_INFINITY), 0);
		assertTrue(Double.isNaN(distance.getDistance(new double[]{Double.NaN, 4}, second)));
		assertTrue(Double.isNaN(distance.getDistance(new double[]{Double.NaN, 4}, second,
				Double.POSITIVE_INFINITY)));
	}

	@Test
	public void accumulationStopsAfterTheFirstDisqualifyingContribution() {
		var weights = new CountingWeights(64);
		var distance = new WeightedEuclideanDistanceMeasure(weights);
		double[] first = new double[64], second = new double[64];
		first[0] = 100;
		assertEquals(Double.POSITIVE_INFINITY, distance.getDistance(first, second, 1), 0);
		// Every weight was validated, but only the first was used in accumulation.
		assertEquals(2, weights.reads[0]);
		assertEquals(1, weights.reads[63]);
	}

	@Test
	public void randomWeightedComparisonsMatchExactResultsAtAndAroundTheirBounds() {
		var random = new Random(791);
		for (int run = 0; run < 200; run++) {
			double[] first = random.doubles(8, -10, 10).toArray();
			double[] second = random.doubles(8, -10, 10).toArray();
			var weights = random.doubles(8, 0.01, 5).boxed().toList();
			var distance = new WeightedEuclideanDistanceMeasure(weights);
			double expectedSum = 0;
			for (int i = 0; i < 8; i++)
				expectedSum += weights.get(i) * Math.pow(first[i] - second[i], 2);
			double exact = Math.sqrt(expectedSum);
			assertEquals(exact, distance.getDistance(first, second), 0);
			assertEquals(exact, distance.getDistance(first, second, exact), 0);
			assertEquals(exact, distance.getDistance(first, second, Math.nextUp(exact)), 0);
			assertEquals(Double.POSITIVE_INFINITY, distance.getDistance(first, second, Math.nextDown(exact)), 0);
		}
	}

	@Test
	public void overflowAndUnderflowOfTheSquaredBoundPreserveExistingArithmetic() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0));
		assertEquals(1e150, distance.getDistance(new double[]{1e150}, new double[]{0}, 1e200), 0);
		assertEquals(Double.POSITIVE_INFINITY,
				distance.getDistance(new double[]{Double.MAX_VALUE}, new double[]{0}, 1e200), 0);
		assertEquals(distance.getDistance(new double[]{1e-200}, new double[]{0}),
				distance.getDistance(new double[]{1e-200}, new double[]{0}, 1e-250), 0);
	}

	@Test
	public void earlyAbandonmentDoesNotHideLaterUndefinedArithmetic() {
		var distance = new WeightedEuclideanDistanceMeasure(List.of(1.0, 1.0));
		double[] first = {100, Double.POSITIVE_INFINITY}, second = {0, Double.POSITIVE_INFINITY};
		assertTrue(Double.isNaN(distance.getDistance(first, second)));
		assertTrue(Double.isNaN(distance.getDistance(first, second, 1)));
		distance.setWeights(List.of(1.0, 0.0));
		assertTrue(Double.isNaN(distance.getDistance(new double[]{100, 1e200}, new double[]{0, 0}, 1)));
		var single = new WeightedEuclideanDistanceMeasure(List.of(1.0));
		assertEquals(Math.sqrt(0.5), single.getDistance(new double[]{Double.POSITIVE_INFINITY},
				new double[]{Double.NEGATIVE_INFINITY}, 1), 0);
	}

	private static final class CountingWeights extends AbstractList<Double> {
		private final int[] reads;

		private CountingWeights(int count) {
			reads = new int[count];
		}

		@Override
		public Double get(int index) {
			reads[index]++;
			return 1.0;
		}

		@Override
		public int size() {
			return reads.length;
		}
	}
}
