package tests;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import org.testng.Assert;
import org.testng.annotations.Test;

import dataproviders.FlightDataProvider;
import listeners.RetryAnalyzer;
import pages.CabinClass;
import pages.FlightResultsPage;
import pages.FlightsHomePage;
import pages.TripType;
import utils.ExtentManager;

/**
 * Live UI tests for the MakeMyTrip flights search form. These tests verify the
 * trip type, city autosuggest, date picker, travellers/cabin dialogs and the
 * resulting /flight/search URL (itinerary, trip type, passenger and cabin
 * parameters).
 */
public class FlightSearchTest extends BaseTest {

	private static final DateTimeFormatter URL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter HUMAN_DATE = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH);

	@Test(priority = 1, retryAnalyzer = RetryAnalyzer.class, description = "Swap cities control exchanges the origin and destination selected in the search form")
	public void testSwapCities() {
		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectFromCity("Delhi", "DEL");
		home.selectToCity("Mumbai", "BOM");

		String fromBeforeSwap = home.getFromCity();
		String toBeforeSwap = home.getToCity();
		ExtentManager.result("Before swap -> From: " + fromBeforeSwap + " | To: " + toBeforeSwap);
		ExtentManager.pass("Before swap: origin shows Delhi (" + fromBeforeSwap + ")");
		Assert.assertTrue(fromBeforeSwap.toLowerCase().contains("delhi"),
				"Origin should be Delhi before swap but was: " + fromBeforeSwap);
		ExtentManager.pass("Before swap: destination shows Mumbai (" + toBeforeSwap + ")");
		Assert.assertTrue(toBeforeSwap.toLowerCase().contains("mumbai"),
				"Destination should be Mumbai before swap but was: " + toBeforeSwap);

		home.swapCities();

		String fromAfterSwap = home.getFromCity();
		String toAfterSwap = home.getToCity();
		ExtentManager.result("After swap  -> From: " + fromAfterSwap + " | To: " + toAfterSwap);
		ExtentManager.attachScreenshot(driver, "After swapping cities");
		Assert.assertEquals(fromAfterSwap, toBeforeSwap, "Origin and destination should be swapped");
		Assert.assertEquals(toAfterSwap, fromBeforeSwap, "Origin and destination should be swapped");
		ExtentManager.pass("Swap verified: origin is now Mumbai and destination is now Delhi");
	}

	@Test(priority = 2, dataProvider = "oneWaySearchData", dataProviderClass = FlightDataProvider.class, retryAnalyzer = RetryAnalyzer.class, description = "One-way flight search builds the correct itinerary, trip type, passenger and cabin query parameters")
	public void testOneWayFlightSearch(Map<String, Object> data) {
		String fromCity = String.valueOf(data.get("fromCity"));
		String fromCode = String.valueOf(data.get("fromCode"));
		String toCity = String.valueOf(data.get("toCity"));
		String toCode = String.valueOf(data.get("toCode"));
		LocalDate departure = LocalDate.now().plusDays(intValue(data.get("departureOffsetDays")));
		ExtentManager.result("Scenario: One-way " + fromCity + " (" + fromCode + ") -> " + toCity + " (" + toCode + "), "
				+ departure.format(HUMAN_DATE) + ", 1 adult, Economy");

		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ONE_WAY);
		home.selectFromCity(fromCity, fromCode);
		home.selectToCity(toCity, toCode);
		home.selectDepartureDate(departure);
		ExtentManager.attachScreenshot(driver, "Form filled - one-way " + fromCity + " to " + toCity);

		enableResultsFixture();
		String url = home.search();
		ExtentManager.result("Search URL: " + url);

		verifyUrlContains(url, "/flight/search", "Results route /flight/search");
		verifyUrlContains(url, "itinerary=" + fromCode + "-" + toCode + "-" + departure.format(URL_DATE),
				"Itinerary " + fromCode + "-" + toCode + "-" + departure.format(URL_DATE));
		verifyUrlContains(url, "tripType=O", "Trip type = One Way (tripType=O)");
		verifyUrlContains(url, "paxType=A-1_C-0_I-0", "Passengers = 1 adult, 0 children, 0 infants");
		verifyUrlContains(url, "cabinClass=E", "Cabin class = Economy (cabinClass=E)");
		verifyUrlContains(url, "intl=false", "Domestic itinerary (intl=false)");

		logResultsOutcome();
	}

	@Test(priority = 3, dataProvider = "roundTripSearchData", dataProviderClass = FlightDataProvider.class, retryAnalyzer = RetryAnalyzer.class, description = "Round-trip search with 2 adults, 1 child and Business class builds the correct itinerary and passenger query parameters")
	public void testRoundTripFlightSearchWithTravellersAndBusinessClass(Map<String, Object> data) {
		String fromCity = String.valueOf(data.get("fromCity"));
		String fromCode = String.valueOf(data.get("fromCode"));
		String toCity = String.valueOf(data.get("toCity"));
		String toCode = String.valueOf(data.get("toCode"));
		int adults = intValue(data.get("adults"));
		int children = intValue(data.get("children"));
		int infants = intValue(data.get("infants"));
		CabinClass cabinClass = CabinClass.valueOf(String.valueOf(data.get("cabinClass")));
		LocalDate departure = LocalDate.now().plusDays(intValue(data.get("departureOffsetDays")));
		LocalDate returning = LocalDate.now().plusDays(intValue(data.get("returnOffsetDays")));
		ExtentManager.result("Scenario: Round-trip " + fromCity + " (" + fromCode + ") <-> " + toCity + " (" + toCode
				+ "), " + departure.format(HUMAN_DATE) + " to " + returning.format(HUMAN_DATE) + ", " + adults
				+ " adult(s), " + children + " child(ren), " + infants + " infant(s), " + cabinClass.getLabel());

		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ROUND_TRIP);
		home.selectFromCity(fromCity, fromCode);
		home.selectToCity(toCity, toCode);
		home.selectDepartureDate(departure);
		home.selectReturnDate(returning);
		home.configureTravellersAndCabin(adults, children, infants, cabinClass);

		int totalTravellers = adults + children + infants;
		String travellersSummary = home.getTravellersSummary();
		String cabinSummary = home.getCabinSummary();
		ExtentManager.result("Form summary -> Travellers: '" + travellersSummary + "' | Cabin: '" + cabinSummary + "'");
		Assert.assertTrue(travellersSummary.contains(String.valueOf(totalTravellers)),
				"Expected " + totalTravellers + " travellers but summary was: " + travellersSummary);
		ExtentManager.pass("Travellers summary shows " + totalTravellers + " travellers");
		Assert.assertTrue(cabinSummary.contains(cabinClass.getSummaryText()),
				"Expected cabin '" + cabinClass.getSummaryText() + "' but summary was: " + cabinSummary);
		ExtentManager.pass("Cabin summary shows " + cabinClass.getSummaryText());
		ExtentManager.attachScreenshot(driver, "Form filled - round trip, travellers and Business class");

		enableResultsFixture();
		String url = home.search();
		ExtentManager.result("Search URL: " + url);

		String expectedItinerary = "itinerary=" + fromCode + "-" + toCode + "-" + departure.format(URL_DATE) + "_"
				+ toCode + "-" + fromCode + "-" + returning.format(URL_DATE);
		verifyUrlContains(url, expectedItinerary, "Round-trip itinerary " + fromCode + "-" + toCode + "-"
				+ departure.format(URL_DATE) + " / " + toCode + "-" + fromCode + "-" + returning.format(URL_DATE));
		verifyUrlContains(url, "tripType=R", "Trip type = Round Trip (tripType=R)");
		verifyUrlContains(url, "paxType=A-" + adults + "_C-" + children + "_I-" + infants,
				"Passengers = " + adults + " adult(s), " + children + " child(ren), " + infants + " infant(s)");
		verifyUrlContains(url, "cabinClass=" + data.get("cabinCode"),
				"Cabin class = " + cabinClass.getLabel() + " (cabinClass=" + data.get("cabinCode") + ")");
		verifyUrlContains(url, "intl=false", "Domestic itinerary (intl=false)");

		logResultsOutcome();
	}

	private static void verifyUrlContains(String url, String expected, String description) {
		Assert.assertTrue(url.contains(expected), description + " missing from search URL. Expected to contain '"
				+ expected + "' but URL was: " + url);
		ExtentManager.pass("URL check passed: " + description + "  [" + expected + "]");
	}

	/**
	 * The search form submission is verified through the URL above. MakeMyTrip
	 * currently serves an Akamai anti-bot placeholder ("200-OK") to automated
	 * browsers on /flight/search, so this helper records whichever outcome the
	 * live site returned without failing the search-form test.
	 */
	private void logResultsOutcome() {
		FlightResultsPage resultsPage = new FlightResultsPage(driver);
		try {
			resultsPage.waitForOutcome();
			if (resultsPage.isFixturePage()) {
				int cards = resultsPage.getFlightCardCount();
				ExtentManager.result("Outcome: local demo results fixture rendered at the real /flight/search URL (" + cards
						+ " sample flight cards). MakeMyTrip blocks automated browsers on this route, so the framework serves a clearly-labelled local fixture page.");
				ExtentManager.step("Live search form and generated URL were verified above; the results/booking pages are transparent demo fixtures.");
				ExtentManager.attachScreenshot(driver, "After search - local demo results fixture");
			} else if (resultsPage.isBotChallengePage()) {
				ExtentManager.result("Outcome: MakeMyTrip returned its Akamai anti-bot placeholder page (body: '200-OK') instead of flight results.");
				ExtentManager.step("Expected on automated browsers when the local results fixture is disabled - the search itself worked and the URL checks above passed.");
				ExtentManager.attachScreenshot(driver, "After search - anti-bot placeholder (200-OK) instead of results");
			} else {
				int cards = resultsPage.getFlightCardCount();
				ExtentManager.result("Outcome: live MakeMyTrip results page loaded with " + cards + " visible flight card(s).");
				ExtentManager.attachScreenshot(driver, "After search - live flight results");
			}
		} catch (RuntimeException e) {
			ExtentManager.warn("Could not determine results page outcome: " + e.getMessage());
			ExtentManager.attachScreenshot(driver, "After search - outcome unknown");
		}
	}

	private static int intValue(Object value) {
		return ((Number) value).intValue();
	}
}
