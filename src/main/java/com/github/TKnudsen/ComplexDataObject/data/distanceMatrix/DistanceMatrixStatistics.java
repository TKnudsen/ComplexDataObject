package com.github.TKnudsen.ComplexDataObject.data.distanceMatrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * Wraps a distance matrix and records minimum and maximum off-diagonal
 * distances and their associated object pairs. Static helpers expose pairwise
 * distances and summary statistics. Extrema are initialized with infinities so
 * distances below one and coincident points are handled correctly.
 * </p>
 *
 * @version 1.03
 * @since 2020
 * @param <T> type of matrix elements
 */
public class DistanceMatrixStatistics<T> implements IDistanceMatrix<T> {

	// the wrapped distance matrix
	private final IDistanceMatrix<T> distanceMatrix;

	// statistics
	private double minDistance;
	private double maxDistance;

	// elements associated to statistics
	private List<T> closestElements = new ArrayList<>(2);
	private List<T> farestElements = new ArrayList<>(2);

	/**
	 * Wraps the supplied matrix and computes its off-diagonal distance
	 * statistics.
	 *
	 * @param distanceMatrix matrix to inspect or wrap
	 */
	public DistanceMatrixStatistics(IDistanceMatrix<T> distanceMatrix) {
		this.distanceMatrix = distanceMatrix;

		updateDistanceStatistics();
	}

	/**
	 * Computes off-diagonal extrema and their associated pairs, skipping
	 * mirrored entries for symmetric matrices. With no comparable pair,
	 * extrema retain their initial infinities and the pair lists remain empty.
	 */
	private void updateDistanceStatistics() {
		minDistance = Double.POSITIVE_INFINITY;
		maxDistance = Double.NEGATIVE_INFINITY;

		for (int i = 0; i < getElements().size(); i++)
			for (int j = 0; j < getElements().size(); j++)
				if (i == j) // assumption: only distances between Ts are relevant
					continue;
				else if (isSymmetric() && j < i)
					continue;
				else {
					T o1 = getElements().get(i);
					T o2 = getElements().get(j);
					double distance = getDistance(o1, o2);

					if (minDistance > distance) {
						minDistance = distance;

						closestElements.clear();
						closestElements.add(o1);
						closestElements.add(o2);
					}
					if (maxDistance < distance) {
						maxDistance = distance;
						farestElements.clear();
						farestElements.add(o1);
						farestElements.add(o2);
					}
				}
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @param o1 first object
	 * @param o2 second object
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public double getDistance(T o1, T o2) {
		return distanceMatrix.getDistance(o1, o2);
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @param t first object
	 * @param u second object
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public double applyAsDouble(T t, T u) {
		return distanceMatrix.applyAsDouble(t, u);
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public String getName() {
		return distanceMatrix.getName();
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public String getDescription() {
		return distanceMatrix.getDescription();
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public double[][] getDistanceMatrix() {
		return distanceMatrix.getDistanceMatrix();
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public List<? extends T> getElements() {
		return distanceMatrix.getElements();
	}

	/**
	 * Delegates to the wrapped distance matrix.
	 *
	 * @return value returned by the wrapped matrix
	 */
	@Override
	public boolean isSymmetric() {
		return distanceMatrix.isSymmetric();
	}

	/**
	 * Returns the minimum off-diagonal distance, or positive infinity when no
	 * pair was comparable.
	 *
	 * @return minimum observed distance
	 */
	public double getMinDistance() {
		return minDistance;
	}

	/**
	 * Returns the maximum off-diagonal distance, or negative infinity when no
	 * pair was comparable.
	 *
	 * @return maximum observed distance
	 */
	public double getMaxDistance() {
		return maxDistance;
	}

	/**
	 * Returns an unmodifiable view of the pair with minimum distance, or an
	 * empty view when no pair was comparable.
	 *
	 * @return unmodifiable closest-pair view
	 */
	public List<T> getClosestElements() {
		return Collections.unmodifiableList(closestElements);
	}

	/**
	 * Returns an unmodifiable view of the pair with maximum distance, or an
	 * empty view when no pair was comparable.
	 *
	 * @return unmodifiable farthest-pair view
	 */
	public List<T> getFarestElements() {
		return Collections.unmodifiableList(farestElements);
	}

	/**
	 * Collects matrix entries, optionally excluding the diagonal and mirrored
	 * entries. Skipping mirrored entries assumes a symmetric distance measure.
	 *
	 * @param distanceMatrix matrix to inspect or wrap
	 * @param excludeMainDiagonal whether to omit self-distances
	 * @param skipTransponedValues whether to omit entries below the diagonal
	 * @return selected matrix distances
	 */
	public static List<Double> getPairwiseDistances(IDistanceMatrix<?> distanceMatrix, boolean excludeMainDiagonal,
			boolean skipTransponedValues) {
		List<Double> distances = new ArrayList<>(
				distanceMatrix.getElements().size() * distanceMatrix.getElements().size());

		double[][] dm = distanceMatrix.getDistanceMatrix();
		for (int i = 0; i < distanceMatrix.getElements().size(); i++)
			for (int j = 0; j < distanceMatrix.getElements().size(); j++)
				if (excludeMainDiagonal && i == j)
					continue;
				else if (skipTransponedValues && j < i)
					continue;
				else
					distances.add(dm[i][j]);

		return distances;
	}

	/**
	 * Creates summary statistics from matrix entries selected by the diagonal
	 * and symmetry flags.
	 *
	 * @param <X> type of matrix elements
	 * @param distanceMatrix matrix to inspect or wrap
	 * @param excludeMainDiagonal whether to omit self-distances
	 * @param skipTransponedValues whether to omit entries below the diagonal
	 * @return statistics for the selected distances
	 */
	public static <X> StatisticsSupport getPairwiseDistanceStatistics(IDistanceMatrix<X> distanceMatrix,
			boolean excludeMainDiagonal, boolean skipTransponedValues) {
		List<Double> distances = getPairwiseDistances(distanceMatrix, excludeMainDiagonal, skipTransponedValues);

		return new StatisticsSupport(distances);
	}

}
