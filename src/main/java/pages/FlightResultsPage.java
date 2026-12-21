package pages;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import exceptions.SiteBlockedException;
import utils.ElementUtils;
import utils.ExtentManager;

/**
 * Page Object for the MakeMyTrip flight results page.
 *
 * <p><b>Live-site note:</b> MakeMyTrip fronted by Akamai currently answers
 * automated browsers on /flight/search with a 6-byte "200-OK" placeholder
 * instead of the results page. The interaction methods below are best-effort
 * and are only exercised when the real results page is served; the booking
 * E2E test detects the placeholder and skips with a clear message.</p>
 */
public class FlightResultsPage {

	private static final By FLIGHT_CARDS = By.cssSelector(
			"div[class*='flightCard'], div[data-cy*='flightCard'], div[class*='listingCard']");
	private static final By VIEW_FARES = By.xpath(
			"//button[contains(translate(normalize-space(.), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), 'VIEW FARES')]"
					+ " | //*[@role='button'][contains(translate(normalize-space(.), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), 'VIEW FARES')]"
					+ " | //span[contains(translate(normalize-space(.), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), 'VIEW FARES')]");
	private static final By BOOK_NOW = By.xpath(
			"//button[contains(translate(normalize-space(.), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), 'BOOK NOW')]"
					+ " | //*[@role='button'][contains(translate(normalize-space(.), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), 'BOOK NOW')]");

	private final WebDriver driver;
	private final ElementUtils utils;

	public FlightResultsPage(WebDriver driver) {
		this.driver = driver;
		this.utils = new ElementUtils(driver);
	}

	/**
	 * Waits until either the real results grid or the Akamai "200-OK"
	 * placeholder has rendered.
	 */
	public void waitForOutcome() {
		ExtentManager.step("Inspecting the /flight/search response: looking for flight cards or the anti-bot placeholder");
		try {
			utils.getWait().until(webDriver -> isBotChallengePage() || isResultsLoaded());
		} catch (TimeoutException e) {
			throw new IllegalStateException("Flight results page neither loaded nor returned the anti-bot placeholder. URL="
					+ driver.getCurrentUrl() + ", title=" + safeTitle(), e);
		}
	}

	/**
	 * MakeMyTrip/Akamai serves a tiny HTML page whose entire visible body is
	 * "200-OK" to automated browsers on the search results route.
	 */
	public boolean isBotChallengePage() {
		try {
			String body = driver.findElement(By.tagName("body")).getText().trim();
			if ("200-OK".equalsIgnoreCase(body)) {
				return true;
			}
			return body.length() < 20 && driver.getPageSource().contains("<pre>200-OK</pre>");
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** True when the framework is showing its clearly-labelled local demo results page. */
	public boolean isFixturePage() {
		try {
			return !driver.findElements(By.id("demoFixtureBanner")).isEmpty();
		} catch (RuntimeException e) {
			return false;
		}
	}

	public boolean isResultsLoaded() {
		if (isBotChallengePage()) {
			return false;
		}
		try {
			if (!driver.getCurrentUrl().contains("/flight/search")) {
				return false;
			}
			for (WebElement card : driver.findElements(FLIGHT_CARDS)) {
				if (card.isDisplayed()) {
					return true;
				}
			}
			for (WebElement button : driver.findElements(VIEW_FARES)) {
				if (button.isDisplayed()) {
					return true;
				}
			}
		} catch (RuntimeException ignored) {
			// Page still loading.
		}
		return false;
	}

	/**
	 * Fails fast with {@link SiteBlockedException} when MakeMyTrip serves the
	 * anti-bot placeholder.
	 */
	public FlightResultsPage verifyResultsAvailable() {
		waitForOutcome();
		if (isBotChallengePage()) {
			throw new SiteBlockedException("MakeMyTrip served its Akamai anti-bot placeholder (body: '200-OK') instead of "
					+ "flight results for " + driver.getCurrentUrl()
					+ ". Automated browsers are currently blocked on the results/booking flow.");
		}
		return this;
	}

	public int getFlightCardCount() {
		int visible = 0;
		for (WebElement card : driver.findElements(FLIGHT_CARDS)) {
			try {
				if (card.isDisplayed()) {
					visible++;
				}
			} catch (RuntimeException ignored) {
				// Card re-rendered.
			}
		}
		return visible;
	}

	/** Expands the fare options of the first flight in the results list. */
	public FlightResultsPage openFareOptionsForFirstFlight() {
		ExtentManager.step("Clicking 'View Fares' on the first flight in the results list");
		List<WebElement> buttons = driver.findElements(VIEW_FARES);
		for (WebElement button : buttons) {
			try {
				if (button.isDisplayed()) {
					utils.click(button);
					utils.sleep(1500);
					return this;
				}
			} catch (RuntimeException ignored) {
				// Try next matching element.
			}
		}
		throw new IllegalStateException("No visible 'View Fares' control found on the results page");
	}

	/** Selects the first available fare and proceeds towards the booking page. */
	public FlightResultsPage selectFirstFare() {
		ExtentManager.step("Clicking 'Book Now' on the first fare option");
		List<WebElement> buttons = driver.findElements(BOOK_NOW);
		for (WebElement button : buttons) {
			try {
				if (button.isDisplayed()) {
					utils.click(button);
					utils.sleep(1500);
					return this;
				}
			} catch (RuntimeException ignored) {
				// Try next matching element.
			}
		}
		throw new IllegalStateException("No visible 'Book Now' control found in the fare options");
	}

	private String safeTitle() {
		try {
			return driver.getTitle();
		} catch (RuntimeException e) {
			return "";
		}
	}
}
