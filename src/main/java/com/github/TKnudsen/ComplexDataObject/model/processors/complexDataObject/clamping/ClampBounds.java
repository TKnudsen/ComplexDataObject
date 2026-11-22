package com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.clamping;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * A pair of percentile or absolute value bounds for suppressing outliers.
 * Existing JSON entries containing lowerPercentile/upperPercentile remain
 * percentile rules. Absolute rules contain lowerValue/upperValue instead;
 * loading or saving never converts between these interpretations.
 * </p>
 *
 * <p>
 * Deliberately mutable with a no-arg constructor for straightforward JSON
 * (de)serialization; treat instances as immutable in application code and use
 * {@link #of(double, double)} to create one.
 * </p>
 *
 * @version 1.1
 * @since 2026
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE)
public class ClampBounds {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private Double lowerPercentile;
	@JsonInclude(JsonInclude.Include.NON_NULL)
	private Double upperPercentile;
	@JsonInclude(JsonInclude.Include.NON_NULL)
	private Double lowerValue;
	@JsonInclude(JsonInclude.Include.NON_NULL)
	private Double upperValue;

	// the date these bounds were last set, in ISO-8601 (e.g. "2026-09-29") --
	// lets a human curating the configuration see at a glance which entries
	// are old enough that the underlying distribution may have drifted and
	// the bounds may need revisiting; absent (null) on entries written before
	// this field existed
	private String lastUpdated;

	/** For JSON deserialization only; prefer {@link #of(double, double)}. */
	public ClampBounds() {
	}

	private ClampBounds(double lowerPercentile, double upperPercentile) {
		this.lowerPercentile = lowerPercentile;
		this.upperPercentile = upperPercentile;
		this.lastUpdated = LocalDate.now().toString();
	}

	public static ClampBounds of(double lowerPercentile, double upperPercentile) {
		if (!Double.isFinite(lowerPercentile) || !Double.isFinite(upperPercentile) || lowerPercentile < 0
				|| lowerPercentile > 100 || upperPercentile < 0 || upperPercentile > 100)
			throw new IllegalArgumentException("ClampBounds: percentiles must be within [0, 100]");
		if (lowerPercentile >= upperPercentile)
			throw new IllegalArgumentException("ClampBounds: lowerPercentile must be < upperPercentile");

		return new ClampBounds(lowerPercentile, upperPercentile);
	}

	/**
	 * Creates fixed value bounds, retained unchanged when the dataset changes.
	 *
	 * @param lowerValue
	 *            inclusive lower bound in the attribute's units
	 * @param upperValue
	 *            inclusive upper bound; may equal the lower bound
	 * @return an absolute rule, independent of the observed distribution
	 */
	public static ClampBounds absolute(double lowerValue, double upperValue) {
		if (!Double.isFinite(lowerValue) || !Double.isFinite(upperValue) || lowerValue > upperValue)
			throw new IllegalArgumentException("Absolute bounds must be finite and lower <= upper");
		ClampBounds bounds = new ClampBounds();
		bounds.lowerPercentile = null;
		bounds.upperPercentile = null;
		bounds.lowerValue = lowerValue;
		bounds.upperValue = upperValue;
		bounds.lastUpdated = LocalDate.now().toString();
		return bounds;
	}

	/** Missing absolute fields in existing files imply percentile semantics. */
	public boolean isAbsolute() {
		return lowerValue != null || upperValue != null;
	}

	public double getLowerValue() {
		if (!isAbsolute() || lowerValue == null)
			throw new IllegalStateException("Not a complete absolute rule");
		return lowerValue;
	}

	public double getUpperValue() {
		if (!isAbsolute() || upperValue == null)
			throw new IllegalStateException("Not a complete absolute rule");
		return upperValue;
	}

	/**
	 * Resolves either rule kind using the established percentile implementation.
	 */
	public double[] resolve(StatisticsSupport statistics) {
		if (isAbsolute()) {
			if (lowerPercentile != null || upperPercentile != null)
				throw new IllegalArgumentException("A clamp rule cannot mix percentile and absolute bounds");
			ClampBounds.absolute(getLowerValue(), getUpperValue());
			return new double[]{lowerValue, upperValue};
		}
		ClampBounds.of(getLowerPercentile(), getUpperPercentile());
		return new double[]{statistics.getPercentile(lowerPercentile), statistics.getPercentile(upperPercentile)};
	}

	public double getLowerPercentile() {
		if (isAbsolute())
			throw new IllegalStateException("Absolute rule has no lower percentile");
		return lowerPercentile;
	}

	public void setLowerPercentile(double lowerPercentile) {
		this.lowerPercentile = lowerPercentile;
	}

	public double getUpperPercentile() {
		if (isAbsolute())
			throw new IllegalStateException("Absolute rule has no upper percentile");
		return upperPercentile;
	}

	public void setUpperPercentile(double upperPercentile) {
		this.upperPercentile = upperPercentile;
	}

	/**
	 * ISO-8601 date these bounds were last set, or null if unknown (set before this
	 * field existed).
	 */
	public String getLastUpdated() {
		return lastUpdated;
	}

	public void setLastUpdated(String lastUpdated) {
		this.lastUpdated = lastUpdated;
	}

	@Override
	public String toString() {
		if (isAbsolute())
			return "ClampBounds [" + lowerValue + ", " + upperValue + ", lastUpdated=" + lastUpdated + "]";
		return "ClampBounds [p" + lowerPercentile + ", p" + upperPercentile + ", lastUpdated=" + lastUpdated + "]";
	}
}
