package tests;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.testng.Assert;
import org.testng.annotations.Test;

import utils.ExtentManager;

/**
 * Offline WCAG A/AA accessibility audits of the clearly-labelled local fixture
 * pages using axe-core (vendored in {@code src/test/resources/axe.min.js},
 * version 4.10.3, Mozilla Public License 2.0).
 *
 * <p>These run headless against the intercepted fixture pages only - no live
 * MakeMyTrip page is loaded and no third-party requests are made.</p>
 */
public class AccessibilityTest extends BaseTest {

	private static final List<String> WCAG_TAGS = List.of("wcag2a", "wcag2aa", "wcag21a", "wcag21aa");

	private static final String RESULTS_PATH = "/flight/search"
			+ "?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-2_C-1_I-0"
			+ "&intl=false&cabinClass=B&lang=eng";

	private static final String BOOKING_PATH = "/flight/booking"
			+ "?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-2_C-1_I-0&intl=false&cabinClass=B&lang=eng"
			+ "&fare=Flexi&price=5699&airline=IndiGo";

	@Test(groups = { "fixture", "accessibility" }, description = "Results fixture passes an automated axe-core WCAG A/AA audit")
	public void testResultsFixtureHasNoAccessibilityViolations() {
		runAxeAudit(RESULTS_PATH, "Results fixture");
	}

	@Test(groups = { "fixture", "accessibility" }, description = "Booking fixture (traveller details, no payment) passes an automated axe-core WCAG A/AA audit")
	public void testBookingFixtureHasNoAccessibilityViolations() {
		runAxeAudit(BOOKING_PATH, "Booking fixture");
	}

	@SuppressWarnings("unchecked")
	private void runAxeAudit(String pathAndQuery, String label) {
		ExtentManager.result("Offline accessibility audit (" + label + "): axe-core rules for " + WCAG_TAGS);
		openFixturePage(pathAndQuery);
		Assert.assertTrue(driver.findElement(By.id("demoFixtureBanner")).isDisplayed(),
				label + " should show the DEMO FIXTURE banner");

		JavascriptExecutor js = (JavascriptExecutor) driver;
		js.executeScript(loadAxeSource());
		Object rawResult = js.executeAsyncScript(
				"var done = arguments[arguments.length - 1];"
						+ "axe.run(document, { runOnly: { type: 'tag', values: arguments[0] } })"
						+ ".then(function (result) { done(result); })"
						+ ".catch(function (error) { done({ error: String(error) }); });",
				WCAG_TAGS);

		Assert.assertTrue(rawResult instanceof Map, "axe-core should return a result object but returned: " + rawResult);
		Map<String, Object> result = (Map<String, Object>) rawResult;
		Assert.assertNull(result.get("error"), "axe-core failed to run: " + result.get("error"));

		List<Map<String, Object>> violations = (List<Map<String, Object>>) result.get("violations");
		Assert.assertNotNull(violations, "axe-core result should include a violations list");
		int passCount = countRules(result.get("passes"));
		int incompleteCount = countRules(result.get("incomplete"));
		ExtentManager.result("axe-core on " + label + ": " + passCount + " rules passed, " + incompleteCount
				+ " need review, " + violations.size() + " violation(s)");

		List<String> summaries = new ArrayList<>();
		for (Map<String, Object> violation : violations) {
			String id = String.valueOf(violation.get("id"));
			String impact = String.valueOf(violation.get("impact"));
			String help = String.valueOf(violation.get("help"));
			List<Map<String, Object>> nodes = (List<Map<String, Object>>) violation.get("nodes");
			String targets = "";
			if (nodes != null) {
				List<String> nodeTargets = new ArrayList<>();
				for (Map<String, Object> node : nodes) {
					nodeTargets.add(String.valueOf(node.get("target")));
				}
				targets = " -> " + String.join(", ", nodeTargets);
			}
			String summary = id + " [" + impact + "] " + help + targets;
			summaries.add(summary);
			ExtentManager.warn("Accessibility violation on " + label + ": " + summary);
		}
		ExtentManager.attachScreenshot(driver, label + " - axe-core accessibility audit");

		Assert.assertTrue(violations.isEmpty(),
				"axe-core reported " + violations.size() + " WCAG A/AA violation(s) on " + label + ": "
						+ String.join(" | ", summaries));
		ExtentManager.pass(label + " passed axe-core WCAG A/AA checks (" + passCount + " rules passed)");
	}

	private static int countRules(Object value) {
		return value instanceof List<?> ? ((List<?>) value).size() : 0;
	}

	private static String loadAxeSource() {
		try (InputStream input = AccessibilityTest.class.getClassLoader().getResourceAsStream("axe.min.js")) {
			Assert.assertNotNull(input, "axe.min.js should be on the test classpath");
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read axe.min.js", e);
		}
	}
}
