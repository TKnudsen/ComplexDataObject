package com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.clamping;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataContainer;
import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataObject;
import com.github.TKnudsen.ComplexDataObject.model.tools.StatisticsSupport;

/**
 * <p>
 * Verifies persisted percentile rules alongside explicit absolute bounds.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ClampBoundsCompatibilityTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	@Test
	public void existingStockJsonRetainsItsFieldsDatesAndPercentileResults() throws Exception {
		Path file = temporary.getRoot().toPath().resolve("stocks.json");
		String legacy = "{\"entries\":{\"stockAttribute\":{\"lowerPercentile\":1.25,\"upperPercentile\":98.75,\"lastUpdated\":\"2026-10-29\"},\"olderAttribute\":{\"lowerPercentile\":0,\"upperPercentile\":100}},\"ignored\":[\"ignoredAttribute\"]}";
		Files.writeString(file, legacy);
		var store = new FileClampConfigurationStore(file.toString());
		ClampBounds bounds = store.getBounds("stockAttribute").orElseThrow();
		assertFalse(bounds.isAbsolute());
		StatisticsSupport statistics = new StatisticsSupport(List.of(0d, 10d, 50d, 100d));
		assertArrayEquals(new double[]{statistics.getPercentile(1.25), statistics.getPercentile(98.75)},
				bounds.resolve(statistics), 0);
		store.setBounds("newAbsolute", ClampBounds.absolute(-12.5, 30));
		var mapper = new ObjectMapper();
		assertEquals(mapper.readTree(legacy).get("entries").get("stockAttribute"),
				mapper.readTree(file.toFile()).get("entries").get("stockAttribute"));
		assertEquals(0d, store.getBounds("olderAttribute").orElseThrow().getLowerPercentile(), 0);
		assertEquals(100d, store.getBounds("olderAttribute").orElseThrow().getUpperPercentile(), 0);
		assertNull(store.getBounds("olderAttribute").orElseThrow().getLastUpdated());
		assertFalse(mapper.readTree(file.toFile()).get("entries").get("olderAttribute").has("lowerValue"));
		assertFalse(mapper.readTree(mapper.writeValueAsString(bounds)).has("absolute"));
		var reopened = new FileClampConfigurationStore(file.toString());
		assertTrue(reopened.isIgnored("ignoredAttribute"));
		assertArrayEquals(new double[]{-12.5, 30}, reopened.getBounds("newAbsolute").orElseThrow().resolve(statistics),
				0);
		assertFalse(mapper.readTree(file.toFile()).get("entries").get("newAbsolute").has("lowerPercentile"));
	}

	@Test
	public void processorUsesFixedValuesEvenWhenTheDistributionChanges() throws Exception {
		var store = new FileClampConfigurationStore(temporary.getRoot().toPath().resolve("rules.json").toString());
		store.setBounds("value", ClampBounds.absolute(10, 30));
		for (double extreme : new double[]{100, 10000}) {
			ComplexDataObject low = row("low", 0), high = row("high", extreme);
			var container = new ComplexDataContainer(List.of(low, high), "key");
			new PercentileClampingProcessor(store, UnaryOperator.identity(), name -> !name.equals("value"), Set.of())
					.process(container);
			assertEquals(10d, ((Number) low.getAttribute("value")).doubleValue(), 0);
			assertEquals(30d, ((Number) high.getAttribute("value")).doubleValue(), 0);
		}
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsNonFiniteAbsoluteBounds() {
		ClampBounds.absolute(Double.NaN, 30);
	}

	private static ComplexDataObject row(String key, double value) {
		ComplexDataObject item = new ComplexDataObject();
		item.add("key", key);
		item.add("value", value);
		return item;
	}
}
