package com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.clamping;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;

import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataContainer;
import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataContainers;
import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataObject;
import com.github.TKnudsen.ComplexDataObject.model.io.parsers.objects.Parsers;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.IComplexDataObjectProcessor;
import com.github.TKnudsen.ComplexDataObject.model.tools.MathFunctions;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * Clamps outliers using percentile rules or explicit absolute bounds in
 * whichever attributes of a container are registered in a
 * {@link ClampConfigurationStore}, driven entirely by that configuration rather
 * than by any attribute list baked into source code.
 * </p>
 *
 * <p>
 * Not tied to any particular container or attribute-naming scheme: a container
 * attribute is looked up in the store under its <i>canonical key</i>, produced
 * by the {@code keyNormalizer} given at construction -- the identity function
 * for a container whose attribute names already match the store 1:1, or
 * something that collapses many concrete names onto one shared key (e.g.
 * stripping a generated suffix) for a container that doesn't. Every attribute
 * whose canonical key is neither registered nor marked ignored is reported via
 * {@code LOG.warning}, making configuration gaps visible without stopping
 * execution.
 * </p>
 *
 * <p>
 * An optional {@code skipAttribute} predicate, given at construction, lets a
 * caller exclude a whole category of attributes from clamping and from the gap
 * warning entirely -- e.g. a caller whose attribute names carry an uncertainty
 * marker (a standard deviation accompanying a point estimate) may want those
 * skipped outright, since clamping them against the point estimate's own bounds
 * would be meaningless. Defaults to never skipping anything.
 * </p>
 *
 * <p>
 * A {@code priorityKeySet} of item primary keys is monitored during clamping. A
 * warning is logged when the combined count of lower- and upper-clamped
 * priority items exceeds the configured absolute threshold (default: 1 per
 * attribute). This threshold controls diagnostics only; it does not change the
 * clamping bounds or prevent clamping.
 * </p>
 *
 * <p>
 * {@link #onBeforeClamp(ComplexDataContainer, String, StatisticsSupport)} and
 * {@link #onPriorityItemsAffected(ComplexDataContainer, String, StatisticsSupport, int)}
 * are no-op extension points a subclass can override to add e.g. a
 * visualization step -- this class itself has no opinion on how (or whether) to
 * visualize a distribution.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class PercentileClampingProcessor implements IComplexDataObjectProcessor {

	private static final Logger LOG = Logger.getLogger(PercentileClampingProcessor.class.getName());

	/**
	 * Canonical keys for which the "unregistered attribute" warning has already been
	 * logged. process() runs on every container (per run, per batch), so an
	 * unregistered attribute would otherwise re-log the same config-level warning on
	 * each call. Warn once per key per JVM; the message is stable configuration advice,
	 * not per-container state, so a static dedup is appropriate.
	 */
	private static final Set<String> warnedUnregisteredKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** Default maximum affected priority items per attribute before warning. */
	public static final int DEFAULT_PRIORITY_AFFECTED_WARNING_THRESHOLD = 1;

	private final int priorityAffectedWarningThreshold;
	private final ClampConfigurationStore store;
	private final UnaryOperator<String> keyNormalizer;
	private final Predicate<String> skipAttribute;
	private final Set<String> priorityKeySet;

	public PercentileClampingProcessor(ClampConfigurationStore store) {
		this(store, UnaryOperator.identity(), attribute -> false, Collections.emptySet());
	}

	public PercentileClampingProcessor(ClampConfigurationStore store, Set<String> priorityKeySet) {
		this(store, UnaryOperator.identity(), attribute -> false, priorityKeySet);
	}

	/**
	 * @param store
	 *            clamp configuration
	 * @param priorityKeySet
	 *            priority items to monitor
	 * @param priorityAffectedWarningThreshold
	 *            nonnegative absolute count allowed per attribute before warning;
	 *            zero warns for any affected priority item
	 */
	public PercentileClampingProcessor(ClampConfigurationStore store, Set<String> priorityKeySet,
			int priorityAffectedWarningThreshold) {
		this(store, UnaryOperator.identity(), attribute -> false, priorityKeySet, priorityAffectedWarningThreshold);
	}

	public PercentileClampingProcessor(ClampConfigurationStore store, UnaryOperator<String> keyNormalizer,
			Set<String> priorityKeySet) {
		this(store, keyNormalizer, attribute -> false, priorityKeySet);
	}

	public PercentileClampingProcessor(ClampConfigurationStore store, UnaryOperator<String> keyNormalizer,
			Predicate<String> skipAttribute, Set<String> priorityKeySet) {
		this(store, keyNormalizer, skipAttribute, priorityKeySet, DEFAULT_PRIORITY_AFFECTED_WARNING_THRESHOLD);
	}

	/**
	 * Creates a processor with an explicit warning threshold. Clamping itself is
	 * unchanged; diagnostics and the priority-affected hook run only when the
	 * combined lower/upper affected count exceeds this threshold per attribute.
	 *
	 * @param store
	 *            clamp configuration
	 * @param keyNormalizer
	 *            maps attribute names to configuration keys
	 * @param skipAttribute
	 *            attributes to exclude; null excludes none
	 * @param priorityKeySet
	 *            priority items to monitor; null monitors none
	 * @param priorityAffectedWarningThreshold
	 *            nonnegative absolute count allowed before warning; zero warns for
	 *            any affected priority item
	 * @throws IllegalArgumentException
	 *             if the threshold is negative
	 */
	public PercentileClampingProcessor(ClampConfigurationStore store, UnaryOperator<String> keyNormalizer,
			Predicate<String> skipAttribute, Set<String> priorityKeySet, int priorityAffectedWarningThreshold) {
		if (priorityAffectedWarningThreshold < 0)
			throw new IllegalArgumentException("PercentileClampingProcessor: warning threshold must not be negative");
		if (store == null)
			throw new IllegalArgumentException("PercentileClampingProcessor: store must not be null");
		if (keyNormalizer == null)
			throw new IllegalArgumentException("PercentileClampingProcessor: keyNormalizer must not be null");

		this.priorityAffectedWarningThreshold = priorityAffectedWarningThreshold;
		this.store = store;
		this.keyNormalizer = keyNormalizer;
		this.skipAttribute = skipAttribute == null ? attribute -> false : skipAttribute;
		this.priorityKeySet = priorityKeySet == null ? Collections.emptySet() : priorityKeySet;
	}

	@Override
	public DataProcessingCategory getPreprocessingCategory() {
		return DataProcessingCategory.DATA_CLEANING;
	}

	@Override
	public void process(List<ComplexDataObject> data) {
		process(new ComplexDataContainer(data, "ISIN"));
	}

	@Override
	public void process(ComplexDataContainer container) {
		for (String attribute : container.getAttributes()) {
			if (skipAttribute.test(attribute))
				continue;

			String canonicalKey = keyNormalizer.apply(attribute);

			if (store.isIgnored(canonicalKey))
				continue;

			Optional<ClampBounds> bounds = store.getBounds(canonicalKey);
			if (!bounds.isPresent()) {
				if (warnedUnregisteredKeys.add(canonicalKey))
					LOG.warning("PercentileClampingProcessor: unregistered attribute in container: '" + attribute
							+ "' (canonical key '" + canonicalKey
							+ "') -- add clamp bounds or mark it ignored. Further occurrences suppressed.");
				continue;
			}

			clampAttribute(container, bounds.get(), attribute);
		}
	}

	/**
	 * Clamps the values of {@code attribute} to the configured bounds. Existing
	 * percentile rules use the same calculation as before; absolute rules retain
	 * their fixed thresholds.
	 *
	 * <p>
	 * When priority items are affected, a warning is logged with the count at the
	 * lower and upper bound separately, and the average original value at each
	 * bound -- providing enough information to judge whether re-calibration is
	 * needed.
	 *
	 * @param container
	 *            the container to modify; must not be null
	 * @param bounds
	 *            percentile or absolute rule
	 * @param attribute
	 *            the name of the attribute to clamp
	 */
	private void clampAttribute(ComplexDataContainer container, ClampBounds bounds, String attribute) {

		if (!container.containsAttribute(attribute))
			return;

		double[] validValues = ComplexDataContainers.getAttributeValuesNumerical(container, attribute, true, true,
				false);
		if (validValues.length == 0) {
			LOG.warning("PercentileClampingProcessor.clampAttribute: no valid values for '" + attribute + "'");
			return;
		}

		StatisticsSupport stats = new StatisticsSupport(validValues);
		double[] resolved = bounds.resolve(stats);
		double lowerBound = resolved[0];
		double upperBound = resolved[1];
		String lowerDescription = bounds.isAbsolute() ? "value" : "p" + bounds.getLowerPercentile();
		String upperDescription = bounds.isAbsolute() ? "value" : "p" + bounds.getUpperPercentile();

		LOG.fine("clampAttribute: '" + attribute + "' to [" + lowerDescription + "=" + lowerBound + ", "
				+ upperDescription
				+ "=" + upperBound + "]");

		onBeforeClamp(container, attribute, stats);

		// Track priority-item clamping separately for lower and upper bounds,
		// accumulating original values to compute averages for the warning message.
		int priorityLowerCount = 0;
		int priorityUpperCount = 0;
		double priorityLowerValueSum = 0.0;
		double priorityUpperValueSum = 0.0;

		for (ComplexDataObject item : container) {
			Double d = Parsers.parseDouble(item.getAttribute(attribute));
			if (d == null || d.isNaN())
				continue;

			if (d < lowerBound) {
				if (priorityKeySet.contains(Parsers.parseString(item.getAttribute("ISIN")))) {
					priorityLowerCount++;
					priorityLowerValueSum += d;
				}
				item.add(attribute, lowerBound);
			} else if (d > upperBound) {
				if (priorityKeySet.contains(Parsers.parseString(item.getAttribute("ISIN")))) {
					priorityUpperCount++;
					priorityUpperValueSum += d;
				}
				item.add(attribute, upperBound);
			}
		}

		int totalPriorityAffected = priorityLowerCount + priorityUpperCount;
		if (totalPriorityAffected > priorityAffectedWarningThreshold) {
			String nl = System.lineSeparator();
			StringBuilder warning = new StringBuilder();
			warning.append("PercentileClampingProcessor: priority item(s) affected by clamping")
					.append(" for attribute '").append(attribute).append("':").append(nl);

			if (priorityLowerCount > 0) {
				double avgOriginal = MathFunctions.round(priorityLowerValueSum / priorityLowerCount, 4);
				warning.append("  lower bound (").append(lowerDescription).append(" = ")
						.append(MathFunctions.round(lowerBound, 4)).append("): ").append(priorityLowerCount)
						.append(" item(s) clamped").append(", avg original value = ").append(avgOriginal).append(nl);
			}

			if (priorityUpperCount > 0) {
				double avgOriginal = MathFunctions.round(priorityUpperValueSum / priorityUpperCount, 4);
				warning.append("  upper bound (").append(upperDescription).append(" = ")
						.append(MathFunctions.round(upperBound, 4)).append("): ").append(priorityUpperCount)
						.append(" item(s) clamped").append(", avg original value = ").append(avgOriginal).append(nl);
			}

			warning.append("  total affected: ").append(totalPriorityAffected)
					.append("; warning threshold: ").append(priorityAffectedWarningThreshold)
					.append(" - consider recalibrating the bounds for this attribute.");

			LOG.warning(warning.toString());

			onPriorityItemsAffected(container, attribute, stats, totalPriorityAffected);
		}
	}

	/**
	 * Called once per clamped attribute, right after its bounds are computed but
	 * before the container is modified. No-op by default; a subclass can override
	 * this to add e.g. a distribution visualization for calibration purposes.
	 */
	protected void onBeforeClamp(ComplexDataContainer container, String attribute, StatisticsSupport stats) {
	}

	/**
	 * Called once per clamped attribute, only when the combined affected priority
	 * count exceeds the configured warning threshold, after the warning is logged.
	 * No-op by default.
	 */
	protected void onPriorityItemsAffected(ComplexDataContainer container, String attribute, StatisticsSupport stats,
			int totalPriorityAffected) {
	}

	/**
	 * Logs a fixed percentile breakdown of the given {@link StatisticsSupport} for
	 * calibration purposes. Exposed to subclasses so an overridden extension hook
	 * can reuse it.
	 */
	protected void logPercentileBreakdown(StatisticsSupport stats, String attribute, boolean extendedVersion) {
		// Build the entire breakdown as a single message so that the Logger
		// emits one header line rather than one per percentile row.
		String nl = System.lineSeparator();

		String msg;
		if (extendedVersion) {
			msg = "Percentile breakdown for '" + attribute + "':" + nl + "  min   : "
					+ MathFunctions.round(stats.getMin(), 2) + nl + "  p0.1  : "
					+ MathFunctions.round(stats.getPercentile(0.1), 2) + nl + "  p0.25  : "
					+ MathFunctions.round(stats.getPercentile(0.25), 2) + nl + "  p0.5  : "
					+ MathFunctions.round(stats.getPercentile(0.5), 2) + nl + "  p1.0  : "
					+ MathFunctions.round(stats.getPercentile(1), 2) + nl + "  p2.0  : "
					+ MathFunctions.round(stats.getPercentile(2), 2) + nl + "  p50   : "
					+ MathFunctions.round(stats.getMedian(), 2) + nl + "  mean  : "
					+ MathFunctions.round(stats.getMean(), 2) + nl + "  p98   : "
					+ MathFunctions.round(stats.getPercentile(98), 2) + nl + "  p99   : "
					+ MathFunctions.round(stats.getPercentile(99), 2) + nl + "  p99.5 : "
					+ MathFunctions.round(stats.getPercentile(99.5), 2) + nl + "  p99.75 : "
					+ MathFunctions.round(stats.getPercentile(99.75), 2) + nl + "  p99.9 : "
					+ MathFunctions.round(stats.getPercentile(99.9), 2) + nl + "  max   : "
					+ MathFunctions.round(stats.getMax(), 2);
		} else {
			msg = "Percentile breakdown for '" + attribute + "':" + nl + "  min   : "
					+ MathFunctions.round(stats.getMin(), 2) + nl + "  p1.0  : "
					+ MathFunctions.round(stats.getPercentile(1), 2) + nl + "  p2.0  : "
					+ MathFunctions.round(stats.getPercentile(2), 2) + nl + "  p50   : "
					+ MathFunctions.round(stats.getMedian(), 2) + nl + "  mean  : "
					+ MathFunctions.round(stats.getMean(), 2) + nl + "  p98   : "
					+ MathFunctions.round(stats.getPercentile(98), 2) + nl + "  p99   : "
					+ MathFunctions.round(stats.getPercentile(99), 2) + nl + "  max   : "
					+ MathFunctions.round(stats.getMax(), 2);
		}

		LOG.info(msg);
	}

	/**
	 * @return absolute affected-priority count allowed per attribute before warning
	 */
	public int getPriorityAffectedWarningThreshold() {
		return priorityAffectedWarningThreshold;
	}

	/**
	 * Unmodifiable view of the priority keys this processor was constructed with.
	 */
	public Collection<String> getPriorityKeySet() {
		return Collections.unmodifiableSet(priorityKeySet);
	}
}
