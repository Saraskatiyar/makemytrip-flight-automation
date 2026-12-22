package tests;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.devtools.NetworkInterceptor;
import org.testng.SkipException;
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

	/**
	 * Installs the local results/booking fixture and navigates directly to a
	 * MakeMyTrip path such as {@code /flight/search?...}. Used by the
	 * offline fixture regression suite: no live landing page is loaded and the
	 * request is answered by the interceptor, so the suite can run headless in
	 * CI without touching makemytrip.com.
	 */
	protected void openFixturePage(String pathAndQuery) {
		enableResultsFixture();
		if (fixtureInterceptor == null) {
			throw new SkipException("Local demo fixture is disabled (-DlocalResultsFixture=false). "
					+ "The fixture suite needs the labelled local fixture pages enabled.");
		}
		driver.get("https://www.makemytrip.com" + pathAndQuery);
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
