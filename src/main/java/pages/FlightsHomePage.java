package pages;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import utils.ConfigReader;
import utils.ElementUtils;

/**
 * Page Object for the MakeMyTrip flights landing page
 * (https://www.makemytrip.com/flights/).
 */
public class FlightsHomePage {

	private static final By LOGIN_MODAL_CLOSE = By.cssSelector("span.commonModal__close, span[data-cy='closeModal']");
	private static final By FROM_CITY_INPUT = By.cssSelector("input[placeholder='From']");
	private static final By TO_CITY_INPUT = By.cssSelector("input[placeholder='To']");
	private static final By SUGGESTIONS = By.cssSelector("li.react-autosuggest__suggestion");
	private static final By DAY_CELLS = By.cssSelector("div.DayPicker-Day");

	private final WebDriver driver;
	private final ElementUtils utils;
	private final ConfigReader config;

	public FlightsHomePage(WebDriver driver) {
		this.driver = driver;
		this.utils = new ElementUtils(driver);
		this.config = new ConfigReader();
	}

	// ===================== NAVIGATION =====================

	public FlightsHomePage open() {
		driver.get(config.getProperty("baseUrl", "https://www.makemytrip.com/flights/"));
		utils.waitForPresence(By.id("fromCity"));
		// The page hydrates its React widgets and may show a login/promo modal.
		utils.sleep(2500);
		closeLoginModalIfPresent();
		utils.scrollToTop();
		utils.sleep(500);
		return this;
	}

	public void closeLoginModalIfPresent() {
		try {
			WebDriverWait shortWait = new WebDriverWait(driver, Duration.ofSeconds(4));
			WebElement close = shortWait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_MODAL_CLOSE));
			utils.click(close);
			utils.sleep(1000);
		} catch (RuntimeException ignored) {
			// No modal shown - nothing to close.
		}
	}

	// ===================== TRIP TYPE =====================

	public FlightsHomePage selectTripType(TripType tripType) {
		By locator = By.cssSelector("li[data-cy='" + tripType.getDataCy() + "']");
		utils.click(driver.findElement(locator));
		utils.sleep(900);
		return this;
	}

	public boolean isTripTypeSelected(TripType tripType) {
		WebElement tab = driver.findElement(By.cssSelector("li[data-cy='" + tripType.getDataCy() + "']"));
		String classes = tab.getAttribute("class");
		return classes != null && classes.contains("selected");
	}

	// ===================== CITIES =====================

	public FlightsHomePage selectFromCity(String city) {
		selectCity("fromCity", "From", city);
		return this;
	}

	public FlightsHomePage selectToCity(String city) {
		selectCity("toCity", "To", city);
		return this;
	}

	private void selectCity(String labelFor, String placeholder, String city) {
		WebElement label = driver.findElement(By.cssSelector("label[for='" + labelFor + "']"));
		utils.click(label);

		By inputLocator = "From".equals(placeholder) ? FROM_CITY_INPUT : TO_CITY_INPUT;
		WebElement cityInput = utils.waitForVisible(inputLocator);
		cityInput.sendKeys(city);

		String token = city.trim().toLowerCase();
		List<WebElement> suggestions = utils.getWait().until(webDriver -> {
			List<WebElement> items = webDriver.findElements(SUGGESTIONS);
			for (WebElement item : items) {
				try {
					if (item.isDisplayed() && item.getText().toLowerCase().contains(token)) {
						return items;
					}
				} catch (RuntimeException ignored) {
					// Suggestion list re-rendered while iterating.
				}
			}
			return null;
		});

		for (WebElement suggestion : suggestions) {
			try {
				if (suggestion.isDisplayed() && suggestion.getText().toLowerCase().contains(token)) {
					utils.click(suggestion);
					break;
				}
			} catch (RuntimeException ignored) {
				// Try next suggestion.
			}
		}
		utils.sleep(1200);
	}

	public String getFromCity() {
		return driver.findElement(By.id("fromCity")).getAttribute("value");
	}

	public String getToCity() {
		return driver.findElement(By.id("toCity")).getAttribute("value");
	}

	public FlightsHomePage swapCities() {
		WebElement swap = driver.findElement(By.cssSelector("span.fltSwipCircle"));
		try {
			swap.click();
		} catch (ElementClickInterceptedException e) {
			utils.jsClick(swap);
		}
		utils.sleep(1000);
		return this;
	}

	// ===================== DATES =====================

	public FlightsHomePage selectDepartureDate(LocalDate date) {
		ensureCalendarOpen(false);
		selectDateInCalendar(date);
		return this;
	}

	public FlightsHomePage selectReturnDate(LocalDate date) {
		ensureCalendarOpen(true);
		selectDateInCalendar(date);
		return this;
	}

	private boolean isCalendarOpen() {
		for (WebElement day : driver.findElements(DAY_CELLS)) {
			try {
				if (day.isDisplayed()) {
					return true;
				}
			} catch (RuntimeException ignored) {
				// Re-rendered cell.
			}
		}
		return false;
	}

	private void ensureCalendarOpen(boolean returnDate) {
		// Selecting the destination usually opens the calendar automatically,
		// sometimes after an animation; give it a moment before toggling manually.
		long deadline = System.currentTimeMillis() + 2500;
		while (System.currentTimeMillis() < deadline) {
			if (isCalendarOpen()) {
				return;
			}
			utils.sleep(150);
		}
		if (returnDate) {
			By returnTrigger = By.cssSelector("p[data-cy='returnDate'], div[data-cy='returnArea']");
			utils.click(driver.findElement(returnTrigger));
		} else {
			utils.click(driver.findElement(By.cssSelector("label[for='departure']")));
		}
		utils.getWait().until(webDriver -> isCalendarOpen());
	}

	private void selectDateInCalendar(LocalDate date) {
		String ariaLabel = date.format(DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH));
		By dayLocator = By.cssSelector("div.DayPicker-Day[aria-label='" + ariaLabel + "']");
		By nextMonth = By.cssSelector("span.DayPicker-NavButton--next");

		for (int month = 0; month < 15; month++) {
			List<WebElement> cells = driver.findElements(dayLocator);
			WebElement fallback = null;
			for (WebElement cell : cells) {
				try {
					if (!cell.isDisplayed() || isDisabled(cell)) {
						continue;
					}
					if (!isOutsideMonth(cell)) {
						utils.click(cell);
						utils.sleep(1300);
						return;
					}
					fallback = cell;
				} catch (RuntimeException ignored) {
					// Cell re-rendered.
				}
			}
			if (fallback != null) {
				utils.click(fallback);
				utils.sleep(1300);
				return;
			}

			List<WebElement> nextButtons = driver.findElements(nextMonth);
			WebElement next = null;
			for (WebElement candidate : nextButtons) {
				if (candidate.isDisplayed()) {
					next = candidate;
					break;
				}
			}
			if (next == null) {
				break;
			}
			utils.click(next);
			utils.sleep(600);
		}

		throw new IllegalStateException("Could not select date " + date + " (aria-label: " + ariaLabel
				+ ") in the MakeMyTrip date picker");
	}

	private boolean isDisabled(WebElement cell) {
		String classes = cell.getAttribute("class");
		return classes != null && classes.contains("DayPicker-Day--disabled");
	}

	private boolean isOutsideMonth(WebElement cell) {
		String classes = cell.getAttribute("class");
		return classes != null && classes.contains("DayPicker-Day--outside");
	}

	// ===================== TRAVELLERS & CABIN =====================

	/**
	 * Opens the travellers panel, selects adults/children/infants, continues to
	 * the cabin class dialog, selects the cabin class and closes the dialog.
	 */
	public FlightsHomePage configureTravellersAndCabin(int adults, int children, int infants, CabinClass cabinClass) {
		utils.click(driver.findElement(By.cssSelector("label[for='travellers']")));

		WebElement adultsList = utils.waitForVisible(By.cssSelector("li[data-cy='adults-1']"));
		utils.scrollIntoView(adultsList);

		selectCounter("adults", adults);
		selectCounter("children", children);
		selectCounter("infants", infants);

		utils.click(driver.findElement(By.cssSelector("button[data-cy='travellerApplyBtn']")));

		By cabinCard = By.cssSelector("div[data-cy='cabinClassCard-" + cabinClass.getCardIndex() + "']");
		utils.waitForClickable(cabinCard);
		utils.click(driver.findElement(cabinCard));
		utils.sleep(400);

		utils.click(driver.findElement(By.cssSelector("button[data-cy='cabinClassDoneBtn']")));
		utils.sleep(800);
		return this;
	}

	private void selectCounter(String category, int count) {
		By option = By.cssSelector("li[data-cy='" + category + "-" + count + "']");
		utils.click(driver.findElement(option));
		utils.sleep(350);
	}

	public String getTravellersSummary() {
		return driver.findElement(By.cssSelector("[data-cy='paxBreakdown']")).getText().replace("\n", " ").trim();
	}

	public String getCabinSummary() {
		return driver.findElement(By.cssSelector("[data-cy='flightCabinClass']")).getText().replace("\n", " ").trim();
	}

	public String getPassengerSummary() {
		WebElement cabin = driver.findElement(By.cssSelector("[data-cy='flightCabinClass']"));
		WebElement pax = driver.findElement(By.cssSelector("[data-cy='paxBreakdown']"));
		return (pax.getText() + " | " + cabin.getText()).replace("\n", " ").trim();
	}

	// ===================== SEARCH =====================

	public String search() {
		WebElement searchButton = driver.findElement(By.cssSelector("p[data-cy='submit']"));
		utils.click(searchButton);
		utils.waitForUrlContains("/flight/search");
		utils.sleep(1000);
		return driver.getCurrentUrl();
	}
}
