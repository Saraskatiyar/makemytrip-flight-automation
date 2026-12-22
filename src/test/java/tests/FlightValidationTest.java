package tests;

import java.time.LocalDate;

import org.testng.Assert;
import org.testng.annotations.Test;

import listeners.RetryAnalyzer;
import pages.FlightsHomePage;
import pages.TripType;
import utils.ExtentManager;

/**
 * Live negative/validation tests against the MakeMyTrip flights landing page.
 * These verify MakeMyTrip's own client-side safeguards (same origin and
 * destination, unknown city queries, past/pre-departure dates and infant vs
 * adult passenger limits). No results page is needed.
 */
public class FlightValidationTest extends BaseTest {

	@Test(groups = { "live", "negative", "regression" }, retryAnalyzer = RetryAnalyzer.class, description = "Same origin and destination is rejected with MakeMyTrip's inline error and no navigation to results")
	public void testSameOriginAndDestinationShowsError() {
		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectFromCity("Delhi", "DEL");
		home.selectToCity("Delhi", "DEL");
		ExtentManager.result("Selected the same airport for both cities -> From: '" + home.getFromCity() + "' | To: '"
				+ home.getToCity() + "'");

		home.submitSearchExpectingValidation();
		String error = home.waitForSameCityError();
		String url = driver.getCurrentUrl();
		ExtentManager.attachScreenshot(driver, "Same-city validation error");
		ExtentManager.result("Validation message: '" + error + "' | URL: " + url);

		Assert.assertEquals(error, "From & To airports cannot be the same", "Unexpected same-city validation message");
		Assert.assertFalse(url.contains("/flight/search"), "Same-city search should not navigate to results: " + url);
		Assert.assertTrue(url.contains("/flights"), "User should stay on the flights landing page: " + url);
		ExtentManager.pass("Same-city validation stopped the search and showed the inline error");
	}

	@Test(groups = { "live", "negative", "regression" }, retryAnalyzer = RetryAnalyzer.class, description = "Typing an unknown city shows no autosuggest rows and leaves the origin unchanged")
	public void testUnknownCityShowsNoSuggestions() {
		FlightsHomePage home = new FlightsHomePage(driver).open();
		String originBefore = home.getFromCity();
		int suggestionCount = home.typeOriginCityQuery("Zzzzq");
		String originAfter = home.getFromCity();
		ExtentManager.attachScreenshot(driver, "Unknown city - no suggestions");
		ExtentManager.result("Suggestions shown for 'Zzzzq': " + suggestionCount + " | Origin still: '" + originAfter + "'");

		Assert.assertEquals(suggestionCount, 0, "Unknown city should produce no autosuggest rows");
		Assert.assertEquals(originAfter, originBefore, "Origin city should remain unchanged when nothing is picked");
		home.dismissAutosuggest();
		ExtentManager.pass("Unknown city query showed 0 suggestions and did not change the origin");
	}

	@Test(groups = { "live", "negative", "regression" }, retryAnalyzer = RetryAnalyzer.class, description = "Calendar disables past dates and, for round trips, return dates before the departure date")
	public void testCalendarDisablesPastAndPreDepartureDates() {
		LocalDate today = LocalDate.now();
		LocalDate departure = today.plusDays(12);
		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ROUND_TRIP);

		home.openDepartureCalendar();
		boolean yesterdayDisabled = home.isDateDisabledInOpenCalendar(today.minusDays(1));
		boolean futureEnabled = !home.isDateDisabledInOpenCalendar(departure);
		ExtentManager.attachScreenshot(driver, "Departure calendar - past date disabled");
		Assert.assertTrue(yesterdayDisabled, "Yesterday should be disabled in the departure calendar");
		ExtentManager.pass("Past date (" + today.minusDays(1) + ") is disabled in the departure calendar");
		Assert.assertTrue(futureEnabled, "A future date should be selectable in the departure calendar");

		home.selectDepartureDate(departure);
		Assert.assertTrue(home.isDateSelectedInOpenCalendar(departure),
				"Departure date should be selected: " + departure);
		boolean dayBeforeDisabled = home.isDateDisabledInOpenCalendar(departure.minusDays(1));
		boolean dayAfterEnabled = !home.isDateDisabledInOpenCalendar(departure.plusDays(1));
		ExtentManager.attachScreenshot(driver, "Return calendar - dates before departure disabled");
		ExtentManager.result("Return calendar checks around departure " + departure + " -> day before disabled="
				+ dayBeforeDisabled + ", day after enabled=" + dayAfterEnabled);
		Assert.assertTrue(dayBeforeDisabled, "Return calendar should disable dates before the departure date");
		Assert.assertTrue(dayAfterEnabled, "Return calendar should allow dates after the departure date");
		ExtentManager.pass("Return calendar blocked dates before the selected departure date");
	}

	@Test(groups = { "live", "negative", "regression" }, retryAnalyzer = RetryAnalyzer.class, description = "Travellers panel validates that infants cannot outnumber adults")
	public void testInfantsCannotExceedAdults() {
		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.openTravellersPanel();
		home.setTravellerCount("infants", 2);
		String error = home.waitForTravellersPanelError();
		ExtentManager.attachScreenshot(driver, "Travellers validation - infants exceed adults");
		ExtentManager.result("Validation message: '" + error + "'");

		Assert.assertTrue(error.contains("Number of infants cannot be more than adults"),
				"Expected infant/adult validation message but was: " + error);
		ExtentManager.pass("Travellers panel rejected 2 infants with only 1 adult");
	}
}
