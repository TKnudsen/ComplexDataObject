package com.github.TKnudsen.ComplexDataObject.data.interval;

import java.util.Objects;

/**
 * <p>
 * Stores a numerical interval defined by a start and an end value. The start
 * value must not be larger than the end value.
 * </p>
 *
 * <p>
 * Immutable: {@code start} and {@code end} are set once, at construction.
 * (Earlier versions exposed {@code setStart}/{@code setEnd}; a workspace-wide
 * check found no real caller of either -- callers that change an interval, such
 * as the zoom/pan handlers in infoVis, already build a new
 * {@code NumberInterval} and fire an old/new change event rather than mutating
 * one in place.) The protected no-arg constructor remains, for subclasses and
 * de-serialization that construct via reflection and set the protected fields
 * directly.
 * </p>
 *
 * <p>
 * {@code equals}/{@code hashCode} compare {@code start}, {@code end} and
 * {@code name} together (an earlier version ignored {@code name} and compared
 * via {@code hashCode()} equality rather than fields, both fixed here).
 * </p>
 *
 * @version 1.05
 * @since 2016
 */
public class NumberInterval {

	protected Number start;
	protected Number end;
	protected String name;

	protected NumberInterval() {

	}

	public NumberInterval(Number start, Number end) {
		this(start, end, "");
	}

	public NumberInterval(Number start, Number end, String name) {
		this.start = start;
		this.end = end;

		if (end.doubleValue() < start.doubleValue())
			throw new IllegalArgumentException(getName() + ": start value must not be larger than end value");

		this.name = name;
	}

	public boolean contains(Number value) {
		if (value.doubleValue() >= start.doubleValue() && value.doubleValue() <= end.doubleValue())
			return true;
		else
			return false;
	}

	public Number getDuration() {
		return Math.abs(getEnd().doubleValue() - getStart().doubleValue());
	}

	public Number getStart() {
		return start;
	}

	public Number getEnd() {
		return end;
	}

	@Override
	public int hashCode() {
		int hash = 17;

		hash = 29 * hash + start.hashCode();

		hash = 29 * hash + end.hashCode();

		hash = 29 * hash + (name == null ? 0 : name.hashCode());

		return hash;
	}

	@Override
	public boolean equals(Object obj) {
		if (obj == null)
			return false;

		if (!(obj instanceof NumberInterval))
			return false;

		NumberInterval that = (NumberInterval) obj;
		return this.start.equals(that.start) && this.end.equals(that.end) && Objects.equals(this.name, that.name);
	}

	@Override
	public String toString() {
		return "Interval: [" + start + "-" + end + "]";
	}

	public String getName() {
		return name;
	}

}
