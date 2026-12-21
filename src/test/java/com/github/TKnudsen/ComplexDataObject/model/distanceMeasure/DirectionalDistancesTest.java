package com.github.TKnudsen.ComplexDataObject.model.distanceMeasure;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Random;

import org.apache.commons.math3.stat.correlation.PearsonsCorrelation;
import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.AbsoluteCorrelationDistance;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.CorrelationDistance;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.CosineDistance;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasureTools;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.NumericalFeatureVectorDistanceMeasure;

/**
 * <p>
 * Verifies signed and unsigned distance semantics, stable numerical evaluation,
 * undefined-input policies and feature-vector adaptation.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class DirectionalDistancesTest {

	private static final double TOLERANCE = 1e-12;

	@Test
	public void cosineDistinguishesAlignedOrthogonalAndOppositeDirections() {
		var distance = new CosineDistance();
		double[] first = {1, 0};
		assertEquals(0, distance.getDistance(first, new double[]{10, 0}), TOLERANCE);
		assertEquals(1, distance.getDistance(first, new double[]{0, 1}), TOLERANCE);
		assertEquals(2, distance.getDistance(first, new double[]{-10, 0}), TOLERANCE);
		assertEquals(1 + 1 / Math.sqrt(2), distance.getDistance(first, new double[]{-1, 1}), TOLERANCE);
	}

	@Test
	public void signedCorrelationDistinguishesReversedPatternsFromUncorrelatedOnes() {
		var distance = new CorrelationDistance();
		double[] first = {-1, 0, 1};
		assertEquals(0, distance.getDistance(first, new double[]{8, 10, 12}), TOLERANCE);
		assertEquals(1, distance.getDistance(first, new double[]{1, -2, 1}), TOLERANCE);
		assertEquals(2, distance.getDistance(first, new double[]{12, 10, 8}), TOLERANCE);
	}

	@Test
	public void absoluteCorrelationExplicitlyTreatsAnticorrelationAsEquivalent() {
		var distance = new AbsoluteCorrelationDistance();
		double[] first = {-1, 0, 1};
		assertEquals(0, distance.getDistance(first, new double[]{8, 10, 12}), TOLERANCE);
		assertEquals(0, distance.getDistance(first, new double[]{12, 10, 8}), TOLERANCE);
		assertEquals(1, distance.getDistance(first, new double[]{1, -2, 1}), TOLERANCE);
	}

	@Test
	public void correlationRemovesOffsetsButCosineDoesNot() {
		double[] first = {1, 2, 3}, second = {101, 102, 103};
		assertEquals(0, new CorrelationDistance().getDistance(first, second), TOLERANCE);
		assertTrue(new CosineDistance().getDistance(first, second) > 0.05);
	}

	@Test
	public void ordinaryInputsMatchIndependentCosineAndCommonsMathPearsonFormulas() {
		var random = new Random(127);
		for (int length = 2; length <= 24; length++) {
			double[] first = random.doubles(length, -10, 10).toArray();
			double[] second = random.doubles(length, -10, 10).toArray();
			double dot = 0, firstSquares = 0, secondSquares = 0;
			for (int i = 0; i < length; i++) {
				dot += first[i] * second[i];
				firstSquares += first[i] * first[i];
				secondSquares += second[i] * second[i];
			}
			double cosine = dot / Math.sqrt(firstSquares) / Math.sqrt(secondSquares);
			double correlation = new PearsonsCorrelation().correlation(first, second);
			assertEquals(1 - cosine, new CosineDistance().getDistance(first, second), TOLERANCE);
			assertEquals(1 - correlation, new CorrelationDistance().getDistance(first, second), TOLERANCE);
			assertEquals(1 - Math.abs(correlation),
					new AbsoluteCorrelationDistance().getDistance(first, second), TOLERANCE);
		}
	}

	@Test
	public void finiteExtremeScalesDoNotOverflowOrUnderflow() {
		var cosine = new CosineDistance();
		assertEquals(0, cosine.getDistance(new double[]{1e300, 2e300}, new double[]{1e-300, 2e-300}), TOLERANCE);
		assertEquals(2, cosine.getDistance(new double[]{Double.MIN_VALUE, 0},
				new double[]{-Double.MIN_VALUE, 0}), TOLERANCE);
		assertEquals(2, cosine.getDistance(new double[]{Double.MAX_VALUE, 0},
				new double[]{-Double.MAX_VALUE, 0}), TOLERANCE);
		double[] first = {-1e300, 0, 1e300}, second = {3e-300, 2e-300, 1e-300};
		assertEquals(2, new CorrelationDistance().getDistance(first, second), TOLERANCE);
		assertEquals(0, new AbsoluteCorrelationDistance().getDistance(first, second), TOLERANCE);
	}

	@Test
	public void correlationPreservesSmallRepresentableVariationsOnLargeOffsets() {
		var signed = new CorrelationDistance();
		var absolute = new AbsoluteCorrelationDistance();
		for (double offset : new double[]{1e16, -1e16}) {
			double[] shifted = {offset, offset + 2, offset + 6};
			double[] original = shifted.clone();
			assertEquals(0, signed.getDistance(shifted, new double[]{0, 2, 6}), TOLERANCE);
			assertEquals(2, signed.getDistance(shifted, new double[]{0, -2, -6}), TOLERANCE);
			assertEquals(1, signed.getDistance(shifted, new double[]{-2, 3, -1}), TOLERANCE);
			assertEquals(0, absolute.getDistance(shifted, new double[]{0, 2, 6}), TOLERANCE);
			assertEquals(0, absolute.getDistance(shifted, new double[]{0, -2, -6}), TOLERANCE);
			assertArrayEquals(original, shifted, 0);
		}
	}

	@Test
	public void correlationCenteringHandlesOverflowingDifferencesAndSubnormalVariation() {
		var distance = new CorrelationDistance();
		assertEquals(0, distance.getDistance(new double[]{-Double.MAX_VALUE, 0, Double.MAX_VALUE},
				new double[]{-1, 0, 1}), TOLERANCE);
		assertEquals(2, distance.getDistance(new double[]{Double.MAX_VALUE, 0, -Double.MAX_VALUE},
				new double[]{-1, 0, 1}), TOLERANCE);
		assertEquals(0, distance.getDistance(new double[]{0, Double.MIN_VALUE, 3 * Double.MIN_VALUE},
				new double[]{0, 1, 3}), TOLERANCE);
	}

	@Test
	public void undefinedComparisonsRemainUndefinedRatherThanBecomingZeroDistance() {
		var cosine = new CosineDistance();
		assertTrue(Double.isNaN(cosine.getDistance(new double[]{0, 0}, new double[]{1, 2})));
		for (DoubleDistanceMeasure distance : measures()) {
			assertTrue(Double.isNaN(distance.getDistance(new double[0], new double[0])));
			assertTrue(Double.isNaN(distance.getDistance(new double[]{1, Double.NaN}, new double[]{1, 2})));
			assertTrue(Double.isNaN(distance.getDistance(new double[]{1, 2}, new double[]{1, Double.POSITIVE_INFINITY})));
		}
		for (DoubleDistanceMeasure distance : List.of(new CorrelationDistance(), new AbsoluteCorrelationDistance())) {
			assertTrue(Double.isNaN(distance.getDistance(new double[]{7, 7, 7}, new double[]{1, 2, 3})));
			assertTrue(Double.isNaN(distance.getDistance(new double[]{1, 2, 3}, new double[]{7, 7, 7})));
			assertTrue(Double.isNaN(distance.getDistance(new double[]{7, 7}, new double[]{7, 7})));
			assertTrue(Double.isNaN(distance.getDistance(new double[]{1}, new double[]{2})));
		}
	}

	@Test
	public void inputContractRejectsNullsAndIncompatibleDimensions() {
		for (DoubleDistanceMeasure distance : measures()) {
			assertThrows(NullPointerException.class, () -> distance.getDistance(null, new double[]{1}));
			assertThrows(NullPointerException.class, () -> distance.getDistance(new double[]{1}, null));
			assertThrows(IllegalArgumentException.class,
					() -> distance.getDistance(new double[]{1}, new double[]{1, 2}));
		}
	}

	@Test
	public void adaptersPreserveFormulasPoliciesMetadataAndCoordinates() {
		double[] first = {1, 2, 3}, second = {3, 2, 1};
		var firstVector = NumericalFeatureVectors.createNumericalFeatureVector(first, "first", "original");
		var secondVector = NumericalFeatureVectors.createNumericalFeatureVector(second, "second", "original");
		var differentLength = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{1, 2});
		for (DoubleDistanceMeasure distance : measures()) {
			var adapter = new NumericalFeatureVectorDistanceMeasure(distance);
			double expected = distance.getDistance(first, second);
			assertEquals(expected, adapter.getDistance(firstVector, secondVector), 0);
			assertEquals(expected, adapter.applyAsDouble(firstVector, secondVector), 0);
			assertEquals(distance.getName(), adapter.getName());
			assertThrows(NullPointerException.class, () -> adapter.getDistance(null, secondVector));
			assertThrows(IllegalArgumentException.class, () -> adapter.getDistance(firstVector, differentLength));
		}
		assertArrayEquals(first, firstVector.getVector(), 0);
		assertArrayEquals(second, secondVector.getVector(), 0);
		assertEquals("first", firstVector.getName());
		assertEquals("original", firstVector.getDescription());
	}

	@Test
	public void distancesAreSymmetricAndRemainWithinTheirDeclaredRanges() {
		var random = new Random(289);
		for (int run = 0; run < 100; run++) {
			double[] first = random.doubles(10, -100, 100).toArray();
			double[] second = random.doubles(10, -100, 100).toArray();
			for (DoubleDistanceMeasure distance : measures()) {
				double value = distance.getDistance(first, second);
				double maximum = distance instanceof AbsoluteCorrelationDistance ? 1 : 2;
				assertTrue(value >= 0 && value <= maximum);
				assertEquals(value, distance.getDistance(second, first), TOLERANCE);
				assertEquals(0, distance.getDistance(first, first), TOLERANCE);
			}
		}
	}

	@Test
	public void factoryPublishesExplicitDistanceNamesWithoutChangingItsDefault() {
		assertTrue(DoubleDistanceMeasureTools.getDistFunction("CosineDistance") instanceof CosineDistance);
		assertTrue(DoubleDistanceMeasureTools.getDistFunction("CorrelationDistance") instanceof CorrelationDistance);
		assertTrue(DoubleDistanceMeasureTools.getDistFunction("AbsoluteCorrelationDistance")
				instanceof AbsoluteCorrelationDistance);
		assertTrue(DoubleDistanceMeasureTools.distanceMeasures().containsAll(
				List.of("CosineDistance", "CorrelationDistance", "AbsoluteCorrelationDistance")));
		assertEquals("EuclideanDistance", DoubleDistanceMeasureTools.distanceMeasures().get(0));
	}

	private static List<DoubleDistanceMeasure> measures() {
		return List.of(new CosineDistance(), new CorrelationDistance(), new AbsoluteCorrelationDistance());
	}
}
