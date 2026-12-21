package tests;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import org.testng.Assert;
import org.testng.Reporter;
import org.testng.annotations.Test;

import dataproviders.FlightDataProvider;
import listeners.RetryAnalyzer;
import pages.CabinClass;
import pages.FlightResultsPage;
import pages.FlightsHomePage;
import pages.TripType;

/**
 * Live UI tests for the MakeMyTrip flights search form. These tests verify the
 * trip type, city autosuggest, date picker, travellers/cabin dialogs and the
 * resulting /flight/search URL (itinerary, trip type, passenger and cabin
 * parameters).
 */
public class FlightSearchTest extends BaseTest {

	private static final DateTimeFormatter URL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	@Test(dataProvider = "oneWaySearchData", dataProviderClass = FlightDataProvider.class, retryAnalyzer = RetryAnalyzer.class, description = "One-way flight search builds the correct itinerary, trip type, passenger and cabin query parameters")
	public void testOneWayFlightSearch(Map<String, Object> data) {
		String fromCity = String.valueOf(data.get("fromCity"));
		String fromCode = String.valueOf(data.get("fromCode"));
		String toCity = String.valueOf(data.get("toCity"));
		String toCode = String.valueOf(data.get("toCode"));
		LocalDate departure = LocalDate.now().plusDays(intValue(data.get("departureOffsetDays")));

		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ONE_WAY);
		home.selectFromCity(fromCity);
		home.selectToCity(toCity);
		home.selectDepartureDate(departure);

		String url = home.search();
		System.out.println("Search URL: " + url);

		Assert.assertTrue(url.contains("/flight/search"), "Unexpected search URL: " + url);
		Assert.assertTrue(url.contains("itinerary=" + fromCode + "-" + toCode + "-" + departure.format(URL_DATE)),
				"Itinerary mismatch. URL: " + url);
		Assert.assertTrue(url.contains("tripType=O"), "Expected one-way trip type. URL: " + url);
		Assert.assertTrue(url.contains("paxType=A-1_C-0_I-0"), "Expected 1 adult passenger. URL: " + url);
		Assert.assertTrue(url.contains("cabinClass=E"), "Expected Economy cabin. URL: " + url);
		Assert.assertTrue(url.contains("intl=false"), "Expected domestic itinerary. URL: " + url);

		logResultsOutcome();
	}

	@Test(dataProvider = "roundTripSearchData", dataProviderClass = FlightDataProvider.class, retryAnalyzer = RetryAnalyzer.class, description = "Round-trip search with 2 adults, 1 child and Business class builds the correct itinerary and passenger query parameters")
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

		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ROUND_TRIP);
		home.selectFromCity(fromCity);
		home.selectToCity(toCity);
		home.selectDepartureDate(departure);
		home.selectReturnDate(returning);
		home.configureTravellersAndCabin(adults, children, infants, cabinClass);

		int totalTravellers = adults + children + infants;
		String travellersSummary = home.getTravellersSummary();
		Assert.assertTrue(travellersSummary.contains(String.valueOf(totalTravellers)),
				"Expected " + totalTravellers + " travellers but summary was: " + travellersSummary);
		String cabinSummary = home.getCabinSummary();
		Assert.assertTrue(cabinSummary.contains(cabinClass.getSummaryText()),
				"Expected cabin '" + cabinClass.getSummaryText() + "' but summary was: " + cabinSummary);

		String url = home.search();
		System.out.println("Search URL: " + url);

		String expectedItinerary = "itinerary=" + fromCode + "-" + toCode + "-" + departure.format(URL_DATE) + "_"
				+ toCode + "-" + fromCode + "-" + returning.format(URL_DATE);
		Assert.assertTrue(url.contains(expectedItinerary), "Itinerary mismatch. Expected: " + expectedItinerary
				+ " URL: " + url);
		Assert.assertTrue(url.contains("tripType=R"), "Expected round-trip trip type. URL: " + url);
		Assert.assertTrue(url.contains("paxType=A-" + adults + "_C-" + children + "_I-" + infants),
				"Passenger breakdown mismatch. URL: " + url);
		Assert.assertTrue(url.contains("cabinClass=" + data.get("cabinCode")),
				"Expected cabinClass=" + data.get("cabinCode") + ". URL: " + url);
		Assert.assertTrue(url.contains("intl=false"), "Expected domestic itinerary. URL: " + url);

		logResultsOutcome();
	}

	@Test(retryAnalyzer = RetryAnalyzer.class, description = "Swap cities control exchanges the origin and destination selected in the search form")
	public void testSwapCities() {
		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectFromCity("Delhi");
		home.selectToCity("Mumbai");

		String fromBeforeSwap = home.getFromCity();
		String toBeforeSwap = home.getToCity();
		Assert.assertTrue(fromBeforeSwap.toLowerCase().contains("delhi"),
				"Origin should be Delhi before swap but was: " + fromBeforeSwap);
		Assert.assertTrue(toBeforeSwap.toLowerCase().contains("mumbai"),
				"Destination should be Mumbai before swap but was: " + toBeforeSwap);

		home.swapCities();

		Assert.assertEquals(home.getFromCity(), toBeforeSwap, "Origin and destination should be swapped");
		Assert.assertEquals(home.getToCity(), fromBeforeSwap, "Destination and origin should be swapped");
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
			String note;
			if (resultsPage.isBotChallengePage()) {
				note = "MakeMyTrip served its Akamai anti-bot placeholder ('200-OK') on the results route. "
						+ "Search form submission succeeded; results/booking flow is auto-skipped.";
			} else {
				note = "Live results page loaded with " + resultsPage.getFlightCardCount() + " visible flight cards.";
			}
			System.out.println("NOTE: " + note);
			Reporter.log(note);
		} catch (RuntimeException e) {
			String note = "Could not determine results page outcome: " + e.getMessage();
			System.out.println("NOTE: " + note);
			Reporter.log(note);
		}
	}

	private static int intValue(Object value) {
		return ((Number) value).intValue();
	}
}
