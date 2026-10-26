package com.github.TKnudsen.ComplexDataObject.data.distanceMatrix;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

/**
 * <p>
 * Regression tests for distance-matrix extrema and farthest-pair discovery
 * when distances are below one or all points coincide.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class DistanceMatrixStatisticsTest {

	/**
	 * Verifies that extrema and the farthest pair are retained when every
	 * off-diagonal distance is below one.
	 */
	@Test
	public void findsFarthestPairWhenAllDistancesAreBelowOne() {
		var stats = new DistanceMatrixStatistics<>(
				new DistanceMatrixBlockedParallel<Double>(List.of(0.0, 0.1, 0.2), (a, b) -> Math.abs(a - b)));
		assertEquals(0.2, stats.getMaxDistance(), 1e-12);
		assertEquals(0.1, stats.getMinDistance(), 1e-12);
		assertEquals(List.of(0.0, 0.2), stats.getFarestElements());
	}

	/**
	 * Verifies that two coincident points still form a farthest pair with
	 * distance zero.
	 */
	@Test
	public void findsFarthestPairForCoincidentPoints() {
		var stats = new DistanceMatrixStatistics<>(
				new DistanceMatrixBlockedParallel<Double>(List.of(0.0, 0.0), (a, b) -> Math.abs(a - b)));
		assertEquals(0.0, stats.getMaxDistance(), 0.0);
		assertEquals(2, stats.getFarestElements().size());
	}
}
