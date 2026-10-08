package com.github.TKnudsen.ComplexDataObject.data.time;

import java.util.Date;

import com.github.TKnudsen.ComplexDataObject.data.interval.NumberInterval;

/**
 * <p>
 * Stores a start and an end time stamp.
 * </p>
 *
 * <p>
 * Immutable, following {@link NumberInterval}: {@code setStartTime}/{@code
 * setEndTime} are removed, as nothing in the workspace actually used them.
 * </p>
 *
 * @version 1.06
 * @since 2016
 */
public class TimeInterval extends NumberInterval {

	protected TimeInterval() {

	}

	public TimeInterval(long startTime, long endTime) {
		this(startTime, endTime, "");
	}

	public TimeInterval(long startTime, long endTime, String name) {
		super(startTime, endTime, name);
	}

	public TimeDuration getTimeDuration() {
		return new TimeDuration(TimeQuantization.MILLISECONDS, Math.abs(getEndTime() - getStartTime()));
	}

	public long getStartTime() {
		return getStart().longValue();
	}

	public long getEndTime() {
		return getEnd().longValue();
	}

	@Override
	public String toString() {
		return "TimeInterval: [" + new Date(getStartTime()) + "-" + new Date(getEndTime()) + "]";
	}

}
