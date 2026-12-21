package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;

import utils.ElementUtils;
import utils.ExtentManager;

/**
 * Page Object for the MakeMyTrip flight booking page (traveller details).
 *
 * <p>The framework deliberately stops on this page before any payment step:
 * no ticket is purchased and no payment details are entered.</p>
 */
public class BookingPage {

	private final WebDriver driver;
	private final ElementUtils utils;

	public BookingPage(WebDriver driver) {
		this.driver = driver;
		this.utils = new ElementUtils(driver);
	}

	public BookingPage waitForBookingPage() {
		ExtentManager.step("Waiting for the traveller-details booking page (flow stops on this page - no payment)");
		try {
			utils.getWait().until(webDriver -> isLoaded());
		} catch (TimeoutException e) {
			throw new IllegalStateException("Booking page did not load. URL=" + driver.getCurrentUrl()
					+ ", title=" + safeTitle(), e);
		}
		return this;
	}

	public boolean isLoaded() {
		String url = driver.getCurrentUrl();
		if (url.contains("/flight/booking") || url.contains("/flight/review")) {
			return true;
		}
		try {
			String body = driver.findElement(By.tagName("body")).getText().toLowerCase();
			return body.contains("traveller details") || body.contains("review your booking")
					|| body.contains("add new traveller");
		} catch (RuntimeException e) {
			return false;
		}
	}

	public String getUrl() {
		return driver.getCurrentUrl();
	}

	private String safeTitle() {
		try {
			return driver.getTitle();
		} catch (RuntimeException e) {
			return "";
		}
	}
}
