package com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.clamping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataContainer;
import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataObject;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * Verifies priority-warning thresholds independently of clamping bounds.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class PercentileClampingProcessorTest {

	private static final Set<String> PRIORITY = Set.of("stock0", "stock9");
	private static final ClampConfigurationStore STORE = new ClampConfigurationStore() {
		@Override
		public Optional<ClampBounds> getBounds(String key) {
			return Optional.of(ClampBounds.of(20, 80));
		}
		@Override
		public boolean isIgnored(String key) {
			return false;
		}
		@Override
		public void setBounds(String key, ClampBounds bounds) {
		}
		@Override
		public void setIgnored(String key) {
		}
		@Override
		public void clearConfiguration(String key) {
		}
		@Override
		public Set<String> getKnownKeys() {
			return Set.of("value");
		}
		@Override
		public void reload() {
		}
	};

	@Test
	public void warnsOnlyAboveThresholdAndClampsRegardlessOfWarning() {
		Logger logger = Logger.getLogger(PercentileClampingProcessor.class.getName());
		List<LogRecord> warnings = new ArrayList<>();
		Handler handler = new Handler() {
			@Override
			public void publish(LogRecord record) {
				warnings.add(record);
			}
			@Override
			public void flush() {
			}
			@Override
			public void close() {
			}
		};
		logger.addHandler(handler);
		try {
			for (int threshold : new int[]{0, 1, 2, 3}) {
				warnings.clear();
				int[] hookCount = {0};
				PercentileClampingProcessor processor = new PercentileClampingProcessor(STORE,
						UnaryOperator.identity(), attribute -> !attribute.equals("value"), PRIORITY, threshold) {
					@Override
					protected void onPriorityItemsAffected(ComplexDataContainer container, String attribute,
							StatisticsSupport stats, int totalPriorityAffected) {
						assertEquals(2, totalPriorityAffected);
						hookCount[0]++;
					}
				};
				ComplexDataContainer container = data();
				processor.process(container);
				assertEquals(threshold < 2 ? 1 : 0, hookCount[0]);
				assertEquals(threshold < 2 ? 1 : 0, warnings.size());
				if (!warnings.isEmpty())
					assertTrue(warnings.getFirst().getMessage().contains("warning threshold: " + threshold));
				assertEquals(1.2, (Double) container.get("stock0").getAttribute("value"), 0.0001);
				assertEquals(7.8, (Double) container.get("stock9").getAttribute("value"), 0.0001);
				assertEquals(4.0, (Double) container.get("stock4").getAttribute("value"), 0);
			}
		} finally {
			logger.removeHandler(handler);
		}
	}

	@Test
	public void existingConstructorsPreserveDefaultAndNewConvenienceConstructorAcceptsCount() {
		assertEquals(1, new PercentileClampingProcessor(STORE).getPriorityAffectedWarningThreshold());
		assertEquals(1, new PercentileClampingProcessor(STORE, PRIORITY).getPriorityAffectedWarningThreshold());
		assertEquals(1, new PercentileClampingProcessor(STORE, UnaryOperator.identity(), PRIORITY)
				.getPriorityAffectedWarningThreshold());
		assertEquals(1, new PercentileClampingProcessor(STORE, UnaryOperator.identity(), a -> false, PRIORITY)
				.getPriorityAffectedWarningThreshold());
		assertEquals(5, new PercentileClampingProcessor(STORE, PRIORITY, 5).getPriorityAffectedWarningThreshold());
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsNegativeThreshold() {
		new PercentileClampingProcessor(STORE, PRIORITY, -1);
	}

	private static ComplexDataContainer data() {
		List<ComplexDataObject> objects = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			ComplexDataObject object = new ComplexDataObject((long) i);
			object.add("ISIN", "stock" + i);
			object.add("value", (double) i);
			objects.add(object);
		}
		return new ComplexDataContainer(objects, "ISIN");
	}
}
