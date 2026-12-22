package tests;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import utils.ElementUtils;
import utils.ExtentManager;

/**
 * Offline regression tests for the clearly-labelled local results/booking
 * fixtures. These tests install the Selenium NetworkInterceptor and navigate
 * directly to the real MakeMyTrip /flight/search and /flight/booking paths, so
 * no live MakeMyTrip page is loaded and the suite can run headless in CI.
 *
 * <p>The pages under test are the local demo fixture pages (yellow
 * "DEMO FIXTURE" banner) and their sample data - not live MakeMyTrip results.</p>
 */
public class FixtureFlowTest extends BaseTest {

	private static final String ONE_WAY_SEARCH_PATH = "/flight/search"
			+ "?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-2_C-1_I-0"
			+ "&intl=false&cabinClass=B&lang=eng";

	private static final String MULTI_CITY_SEARCH_PATH = "/flight/search"
			+ "?itinerary=DEL-BOM-31/12/2026_BOM-GOI-05/01/2027&tripType=M&paxType=A-1_C-0_I-0"
			+ "&intl=false&cabinClass=E&lang=eng";

	private ElementUtils utils;
	private WebDriverWait wait;

	private void initHelpers() {
		utils = new ElementUtils(driver);
		wait = new WebDriverWait(driver, Duration.ofSeconds(15));
	}

	private WebElement waitVisible(By locator) {
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	private int visibleCount(By locator) {
		int count = 0;
		for (WebElement element : driver.findElements(locator)) {
			try {
				if (element.isDisplayed()) {
					count++;
				}
			} catch (RuntimeException ignored) {
				// Element re-rendered.
			}
		}
		return count;
	}

	@Test(groups = { "fixture", "smoke" }, description = "Results fixture renders the search summary and sample flights from the /flight/search query string")
	public void testResultsFixtureRendersSearchSummary() {
		initHelpers();
		ExtentManager.result("Offline fixture test: results page at the real /flight/search path (no live site call)");
		openFixturePage(ONE_WAY_SEARCH_PATH);

		WebElement banner = waitVisible(By.id("demoFixtureBanner"));
		Assert.assertTrue(banner.getText().contains("DEMO FIXTURE"), "Fixture banner should be visible");
		Assert.assertTrue(driver.getCurrentUrl().contains("/flight/search"), "Real search path should stay in the URL bar");
		Assert.assertTrue(driver.getCurrentUrl().contains("tripType=O"), "Query string should be preserved");
		ExtentManager.pass("Clearly-labelled DEMO FIXTURE banner shown at the real /flight/search URL");

		Assert.assertEquals(waitVisible(By.id("routeTitle")).getText().trim(), "Delhi (DEL) \u2192 Mumbai (BOM)",
				"Route title should come from the itinerary query parameter");
		String tripMeta = waitVisible(By.id("tripMeta")).getText();
		Assert.assertTrue(tripMeta.contains("Thu, 31 Dec 2026"), "Trip meta should show departure date: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("One Way"), "Trip meta should show trip type: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("Business"), "Trip meta should show cabin class: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("2 Adults, 1 Child"), "Trip meta should show travellers: " + tripMeta);
		Assert.assertEquals(waitVisible(By.id("paxPill")).getText().trim(), "2 Adults, 1 Child \u00b7 Business",
				"Traveller pill should match paxType and cabinClass");

		int cardCount = wait.until(webDriver -> visibleCount(By.cssSelector("#flightList .flightCard")));
		Assert.assertEquals(cardCount, 4, "Fixture should render 4 sample flight cards");
		Assert.assertEquals(visibleCount(By.cssSelector("#flightList .viewFaresBtn")), 4,
				"Every sample flight card should have a VIEW FARES button");
		ExtentManager.attachScreenshot(driver, "Fixture results parsed from query string");
		ExtentManager.pass("Results fixture parsed itinerary, date, trip type, travellers and cabin from the query string");
	}

	@Test(groups = { "fixture", "regression" }, description = "Results fixture lists all legs for a multi-city itinerary")
	public void testResultsFixtureRendersMultiCityLegs() {
		initHelpers();
		ExtentManager.result("Offline fixture test: multi-city itinerary with two legs on the results fixture");
		openFixturePage(MULTI_CITY_SEARCH_PATH);
		waitVisible(By.id("demoFixtureBanner"));

		Assert.assertEquals(waitVisible(By.id("routeTitle")).getText().trim(), "Delhi (DEL) \u2192 Mumbai (BOM)",
				"Route title should show the first leg");
		String tripMeta = waitVisible(By.id("tripMeta")).getText();
		Assert.assertTrue(tripMeta.contains("Multi City"), "Trip meta should show Multi City: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("Legs:"), "Trip meta should list the multi-city legs: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("Delhi (DEL) \u2192 Mumbai (BOM)"), "First leg missing: " + tripMeta);
		Assert.assertTrue(tripMeta.contains("Mumbai (BOM) \u2192 Goa (GOI) on Tue, 05 Jan 2027"),
				"Second leg missing: " + tripMeta);
		Assert.assertEquals(waitVisible(By.id("paxPill")).getText().trim(), "1 Adult \u00b7 Economy",
				"Traveller pill should match paxType and cabinClass");
		ExtentManager.attachScreenshot(driver, "Fixture results - multi-city legs");
		ExtentManager.pass("Multi-city legs rendered correctly from a two-segment itinerary");
	}

	@DataProvider(name = "fixtureItineraryVariants")
	public Object[][] fixtureItineraryVariants() {
		return new Object[][] {
				{ "Round trip BLR-DEL, 3 adults, First Class",
						"/flight/search?itinerary=BLR-DEL-15/01/2027_DEL-BLR-20/01/2027&tripType=R"
								+ "&paxType=A-3_C-0_I-0&intl=false&cabinClass=F&lang=eng",
						"Bengaluru (BLR) \u2192 Delhi (DEL)", "Fri, 15 Jan 2027", "Round Trip", "First Class", "3 Adults",
						"Return: Delhi (DEL) \u2192 Bengaluru (BLR) on Wed, 20 Jan 2027" },
				{ "One way MAA-HYD, 2 adults + 2 children + 1 infant, Premium Economy",
						"/flight/search?itinerary=MAA-HYD-18/01/2027&tripType=O&paxType=A-2_C-2_I-1"
								+ "&intl=false&cabinClass=PE&lang=eng",
						"Chennai (MAA) \u2192 Hyderabad (HYD)", "Mon, 18 Jan 2027", "One Way", "Premium Economy",
						"2 Adults, 2 Children, 1 Infant", null } };
	}

	@Test(groups = { "fixture", "regression" }, dataProvider = "fixtureItineraryVariants", description = "Results fixture parses round-trip, cabin and passenger variations from the /flight/search query string")
	public void testResultsFixtureParsesQueryVariants(String variantName, String searchPath, String expectedRoute,
			String expectedDate, String expectedTripType, String expectedCabin, String expectedPax, String expectedReturn) {
		initHelpers();
		ExtentManager.result("Offline fixture query variant: " + variantName);
		openFixturePage(searchPath);
		waitVisible(By.id("demoFixtureBanner"));

		Assert.assertEquals(waitVisible(By.id("routeTitle")).getText().trim(), expectedRoute,
				"Route title should come from the first itinerary segment");
		String tripMeta = waitVisible(By.id("tripMeta")).getText();
		Assert.assertTrue(tripMeta.contains(expectedDate), "Trip meta should contain date '" + expectedDate + "': " + tripMeta);
		Assert.assertTrue(tripMeta.contains(expectedTripType),
				"Trip meta should contain trip type '" + expectedTripType + "': " + tripMeta);
		Assert.assertTrue(tripMeta.contains(expectedCabin), "Trip meta should contain cabin '" + expectedCabin + "': " + tripMeta);
		Assert.assertTrue(tripMeta.contains(expectedPax), "Trip meta should contain travellers '" + expectedPax + "': " + tripMeta);
		if (expectedReturn != null) {
			Assert.assertTrue(tripMeta.contains(expectedReturn),
					"Round-trip meta should contain the return leg '" + expectedReturn + "': " + tripMeta);
		}
		Assert.assertEquals(waitVisible(By.id("paxPill")).getText().trim(), expectedPax + " \u00b7 " + expectedCabin,
				"Traveller pill should match the query variant");
		int cardCount = wait.until(webDriver -> visibleCount(By.cssSelector("#flightList .flightCard")));
		Assert.assertEquals(cardCount, 4, "Every query variant should render the 4 sample cards");
		ExtentManager.pass("Fixture parsed query variant: " + variantName);
	}

	@Test(groups = { "fixture", "regression" }, description = "Fare panels toggle open/closed and only one flight's fares stay expanded at a time")
	public void testFarePanelToggleKeepsOnlyOnePanelOpen() {
		initHelpers();
		ExtentManager.result("Offline fixture test: VIEW FARES / HIDE FARES toggle and single-expanded-panel rule");
		openFixturePage(ONE_WAY_SEARCH_PATH);
		wait.until(webDriver -> visibleCount(By.cssSelector("#flightList .flightCard")) == 4);

		By panels = By.cssSelector("#flightList .fare-panel");
		By viewButtons = By.cssSelector("#flightList .viewFaresBtn");
		Assert.assertEquals(visibleCount(panels), 0, "All fare panels should start collapsed");

		utils.click(driver.findElements(viewButtons).get(0));
		wait.until(webDriver -> visibleCount(panels) == 1);
		Assert.assertEquals(driver.findElements(viewButtons).get(0).getText().trim(), "HIDE FARES",
				"Expanded flight should show HIDE FARES");
		Assert.assertEquals(visibleCount(By.cssSelector("#flightList .fare-option")), 2,
				"First flight should show two fare options (Saver and Flexi)");
		ExtentManager.pass("First flight expanded: HIDE FARES button and 2 fare options visible");

		utils.click(driver.findElements(viewButtons).get(1));
		wait.until(webDriver -> {
			List<WebElement> open = driver.findElements(panels);
			try {
				return !open.get(0).isDisplayed() && open.get(1).isDisplayed();
			} catch (RuntimeException e) {
				return false;
			}
		});
		Assert.assertEquals(visibleCount(panels), 1, "Only one fare panel should be open at a time");
		Assert.assertEquals(driver.findElements(viewButtons).get(0).getText().trim(), "VIEW FARES",
				"Previous flight should reset to VIEW FARES");
		Assert.assertEquals(driver.findElements(viewButtons).get(1).getText().trim(), "HIDE FARES",
				"Second flight should show HIDE FARES");
		ExtentManager.attachScreenshot(driver, "Fixture results - second flight fare panel open");
		ExtentManager.pass("Opening a second flight collapsed the first - single-panel rule works");

		utils.click(driver.findElements(viewButtons).get(1));
		wait.until(webDriver -> visibleCount(panels) == 0);
		Assert.assertEquals(driver.findElements(viewButtons).get(1).getText().trim(), "VIEW FARES",
				"Clicking HIDE FARES should collapse the panel");
		ExtentManager.pass("Clicking HIDE FARES collapsed the panel and reset the button label");
	}

	@Test(groups = { "fixture", "regression" }, description = "Booking fixture carries the chosen flight/fare summary and keeps every input disabled (no payment/submission)")
	public void testBookingFixtureCarriesFareSummaryAndBlocksSubmission() {
		initHelpers();
		ExtentManager.result("Offline fixture test: results -> Flexi fare -> traveller-details booking fixture");
		openFixturePage(ONE_WAY_SEARCH_PATH);
		wait.until(webDriver -> visibleCount(By.cssSelector("#flightList .flightCard")) == 4);

		utils.click(driver.findElements(By.cssSelector("#flightList .viewFaresBtn")).get(0));
		waitVisible(By.cssSelector("#flightList .flightCard:first-child .bookNowBtn[data-fare='Flexi']"));
		utils.click(waitVisible(By.cssSelector("#flightList .flightCard:first-child .bookNowBtn[data-fare='Flexi']")));

		wait.until(ExpectedConditions.urlContains("/flight/booking"));
		String url = driver.getCurrentUrl();
		Assert.assertTrue(url.contains("/flight/booking"), "Should navigate to the real booking path: " + url);
		Assert.assertTrue(url.contains("fare=Flexi"), "Selected fare should be carried in the URL: " + url);
		Assert.assertTrue(url.contains("price=5699"), "Selected price should be carried in the URL: " + url);
		Assert.assertTrue(waitVisible(By.id("demoFixtureBanner")).getText().contains("DEMO FIXTURE"),
				"Booking fixture banner should be visible");
		ExtentManager.pass("Book Now navigated to /flight/booking with fare=Flexi and price=5699 in the URL");

		Assert.assertEquals(waitVisible(By.id("sumRoute")).getText().trim(), "Delhi (DEL) \u2192 Mumbai (BOM)");
		Assert.assertEquals(waitVisible(By.id("sumDate")).getText().trim(), "Thu, 31 Dec 2026");
		Assert.assertEquals(waitVisible(By.id("sumPax")).getText().trim(), "2 Adults, 1 Child");
		Assert.assertEquals(waitVisible(By.id("sumCabin")).getText().trim(), "Business");
		Assert.assertEquals(waitVisible(By.id("sumAirline")).getText().trim(), "IndiGo");
		Assert.assertEquals(waitVisible(By.id("sumFare")).getText().trim(), "Flexi Fare");
		Assert.assertEquals(waitVisible(By.id("sumBase")).getText().trim(), "\u20b95,699");
		Assert.assertEquals(waitVisible(By.id("sumTax")).getText().trim(), "\u20b9798");
		Assert.assertEquals(waitVisible(By.id("sumTotal")).getText().trim(), "\u20b96,497");
		ExtentManager.pass("Booking summary matches the selected flight/fare: IndiGo Flexi, 2 Adults + 1 Child, Business, total \u20b96,497");

		List<WebElement> enabledControls = driver.findElements(By.xpath(
				"//section[contains(@class,'card')]//*[self::input or self::select or self::textarea or self::button][not(@disabled)]"));
		Assert.assertTrue(enabledControls.isEmpty(),
				"Every traveller-details form control should be disabled in the demo fixture, found "
						+ enabledControls.size() + " enabled control(s)");
		Assert.assertFalse(driver.findElement(By.id("firstName")).isEnabled(), "Traveller inputs must stay disabled");
		String body = driver.findElement(By.tagName("body")).getText();
		Assert.assertTrue(body.contains("Automation stops on this page."),
				"Fixture should clearly state that automation stops on the booking page");
		Assert.assertTrue(body.contains("no payment") || body.toLowerCase().contains("no ticket is booked"),
				"Fixture should state that no payment/booking is made");
		ExtentManager.attachScreenshot(driver, "Fixture booking page - disabled form and fare summary");
		ExtentManager.pass("All traveller-details controls are disabled; page clearly states automation stops before payment");
	}
}
