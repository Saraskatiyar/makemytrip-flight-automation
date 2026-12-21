package tests;

import java.time.LocalDate;

import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

import listeners.RetryAnalyzer;
import pages.BookingPage;
import pages.FlightResultsPage;
import pages.FlightsHomePage;
import pages.TripType;

/**
 * End-to-end live flow: search -> results -> fare selection -> booking page.
 * The test intentionally stops on the traveller-details booking page and never
 * enters payment information or purchases a ticket.
 *
 * <p>MakeMyTrip's results route is protected by Akamai bot detection, which
 * currently answers automated browsers with a "200-OK" placeholder. When that
 * happens the test is skipped with an explicit reason instead of failing
 * falsely; it runs end-to-end whenever the real results page is served.</p>
 */
public class FlightBookingTest extends BaseTest {

	private static final String ANTI_BOT_SKIP_REASON = "MakeMyTrip served its Akamai anti-bot placeholder ('200-OK') "
			+ "on /flight/search instead of live flight results. The search was submitted successfully and the URL was "
			+ "validated, but the results/fare/booking pages cannot be exercised from an automated browser while "
			+ "Akamai blocks the session.";

	@Test(retryAnalyzer = RetryAnalyzer.class, description = "Search a one-way Delhi to Mumbai flight, choose a fare and reach the booking page without making a payment")
	public void testFlightSearchToBookingPage() {
		LocalDate departure = LocalDate.now().plusDays(10);

		FlightsHomePage home = new FlightsHomePage(driver).open();
		home.selectTripType(TripType.ONE_WAY);
		home.selectFromCity("Delhi");
		home.selectToCity("Mumbai");
		home.selectDepartureDate(departure);
		String searchUrl = home.search();
		System.out.println("Search URL: " + searchUrl);
		Assert.assertTrue(searchUrl.contains("/flight/search"), "Search did not navigate to the results route: " + searchUrl);

		FlightResultsPage resultsPage = new FlightResultsPage(driver);
		resultsPage.waitForOutcome();

		if (resultsPage.isBotChallengePage()) {
			throw new SkipException(ANTI_BOT_SKIP_REASON);
		}

		Assert.assertTrue(resultsPage.isResultsLoaded(), "Results page did not render flights");
		Assert.assertTrue(resultsPage.getFlightCardCount() > 0, "Expected at least one flight in the results");
		resultsPage.openFareOptionsForFirstFlight();
		resultsPage.selectFirstFare();

		BookingPage bookingPage = new BookingPage(driver).waitForBookingPage();
		Assert.assertTrue(bookingPage.isLoaded(),
				"Booking page (traveller details) did not load. URL: " + bookingPage.getUrl());
		// Deliberately stop here: no traveller/payment entry and no ticket purchase.
	}
}
