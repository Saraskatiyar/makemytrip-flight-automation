package tests;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.devtools.NetworkInterceptor;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import fixture.DemoSiteFixture;
import utils.Demo;
import utils.DriverFactory;

public class BaseTest {

	protected WebDriver driver;
	private NetworkInterceptor fixtureInterceptor;

	@BeforeMethod(alwaysRun = true)
	public void setUp() {
		DriverFactory.initDriver();
		driver = DriverFactory.getDriver();
	}

	/**
	 * Installs the local demo results/booking fixture just before the search is
	 * submitted, so the live landing page and search form load completely
	 * untouched. When enabled, MakeMyTrip's blocked /flight/search response is
	 * replaced in-flight by the clearly-labelled local demo results page.
	 */
	protected void enableResultsFixture() {
		if (fixtureInterceptor != null || !DemoSiteFixture.isEnabled()) {
			return;
		}
		try {
			fixtureInterceptor = DemoSiteFixture.install(driver);
		} catch (RuntimeException e) {
			// If interception cannot be installed, tests fall back to the live
			// site response (including anti-bot detection on /flight/search).
			System.out.println("  [WARN] Could not install local results fixture: " + e.getMessage());
		}
	}

	@AfterMethod(alwaysRun = true)
	public void tearDown() {
		// In demo mode leave the final browser state on screen for a moment.
		Demo.pause(400);
		if (fixtureInterceptor != null) {
			try {
				fixtureInterceptor.close();
			} catch (RuntimeException ignored) {
				// Session may already be gone.
			}
			fixtureInterceptor = null;
		}
		DriverFactory.quitDriver();
		driver = null;
	}
}
