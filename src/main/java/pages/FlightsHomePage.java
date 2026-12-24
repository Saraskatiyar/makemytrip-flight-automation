package pages;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import utils.ConfigReader;
import utils.ElementUtils;
import utils.ExtentManager;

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
		String baseUrl = config.getPropertyWithOverride("baseUrl", "https://www.makemytrip.com/flights/");
		ExtentManager.step("Opening MakeMyTrip flights landing page: " + baseUrl);
		driver.get(baseUrl);
		utils.waitForPresence(By.id("fromCity"));
		// The page hydrates its React widgets and may show a login/promo modal.
		utils.sleep(2500);
		closeLoginModalIfPresent();
		utils.scrollToTop();
		utils.sleep(500);
		ExtentManager.result("Landing page ready - flight search widget is visible");
		return this;
	}

	public void closeLoginModalIfPresent() {
		try {
			WebDriverWait shortWait = new WebDriverWait(driver, Duration.ofSeconds(4));
			WebElement close = shortWait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_MODAL_CLOSE));
			utils.click(close);
			utils.sleep(1000);
			ExtentManager.step("Closed the login/promo popup (no MakeMyTrip account or login is used)");
		} catch (RuntimeException ignored) {
			// No modal shown - nothing to close.
		}
	}

	// ===================== TRIP TYPE =====================

	public FlightsHomePage selectTripType(TripType tripType) {
		ExtentManager.step("Selecting trip type: " + tripType.getLabel());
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
		return selectFromCity(city, null);
	}

	public FlightsHomePage selectFromCity(String city, String airportCode) {
		selectCity("fromCity", "From", city, airportCode);
		ExtentManager.step("Origin selected: " + getFromCity());
		return this;
	}

	public FlightsHomePage selectToCity(String city) {
		return selectToCity(city, null);
	}

	public FlightsHomePage selectToCity(String city, String airportCode) {
		selectCity("toCity", "To", city, airportCode);
		ExtentManager.step("Destination selected: " + getToCity());
		return this;
	}

	private void selectCity(String labelFor, String placeholder, String city, String airportCode) {
		String cityToken = city.trim().toLowerCase(Locale.ENGLISH);
		String codeSuffix = airportCode != null && !airportCode.isBlank() ? " (" + airportCode + ")" : "";
		ExtentManager.step("Choosing " + placeholder + " city: " + city + codeSuffix);

		for (int attempt = 1; attempt <= 2; attempt++) {
			WebElement label = utils.waitForVisible(By.cssSelector("label[for='" + labelFor + "']"));
			utils.click(label);

			By inputLocator = "From".equals(placeholder) ? FROM_CITY_INPUT : TO_CITY_INPUT;
			WebElement cityInput = utils.waitForVisible(inputLocator);
			utils.type(cityInput, city);
			// Let the autosuggest list settle before clicking a row.
			utils.sleep(400);

			String pickedText = pickSuggestion(city, airportCode);
			ExtentManager.step("Picked airport suggestion: " + pickedText);
			utils.sleep(1200);

			String selected = "From".equals(placeholder) ? getFromCity() : getToCity();
			if (selected != null && selected.toLowerCase(Locale.ENGLISH).contains(cityToken)) {
				return;
			}
			ExtentManager.warn("City field shows '" + selected + "' instead of " + city + codeSuffix
					+ " - retrying selection (attempt " + attempt + " of 2)");
		}
		throw new IllegalStateException("Could not select " + placeholder + " city " + city + codeSuffix
				+ " - field still shows '" + ("From".equals(placeholder) ? getFromCity() : getToCity()) + "'");
	}

	/**
	 * Waits for a matching suggestion row and clicks a freshly located element.
	 * Re-locating on every pass matters because MakeMyTrip re-renders the
	 * autosuggest list while it is being animated/filtered.
	 */
	private String pickSuggestion(String city, String airportCode) {
		long deadline = System.currentTimeMillis() + 15_000;
		RuntimeException lastError = null;
		while (System.currentTimeMillis() < deadline) {
			List<WebElement> suggestions = driver.findElements(SUGGESTIONS);
			for (WebElement suggestion : suggestions) {
				try {
					if (!suggestion.isDisplayed()) {
						continue;
					}
					String text = suggestion.getText();
					if (!matchesSuggestion(text, city, airportCode)) {
						continue;
					}
					String normalized = text.replaceAll("\\s+", " ").trim();
					utils.click(suggestion);
					return normalized;
				} catch (RuntimeException e) {
					// List re-rendered or click intercepted - fetch fresh rows and retry.
					lastError = e;
				}
			}
			utils.sleep(250);
		}
		throw new IllegalStateException("No matching airport suggestion found for " + city
				+ (airportCode != null ? " (" + airportCode + ")" : "")
				+ (lastError != null ? " (last error: " + lastError.getClass().getSimpleName() + ")" : ""));
	}

	/**
	 * Picks the right autosuggest row. When an airport code is known, the row
	 * must start with that code (e.g. "DEL New Delhi, India...") so nearby-airport
	 * entries such as "HDO Hindon Airport 29 km from New Delhi" never win.
	 */
	private boolean matchesSuggestion(String suggestionText, String city, String airportCode) {
		String normalized = suggestionText.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ENGLISH);
		String cityToken = city.trim().toLowerCase(Locale.ENGLISH);
		if (airportCode != null && !airportCode.isBlank()) {
			String codePrefix = airportCode.trim().toLowerCase(Locale.ENGLISH) + " ";
			return normalized.startsWith(codePrefix) && normalized.contains(cityToken);
		}
		return normalized.contains(cityToken) && !normalized.contains(" km from ");
	}

	public String getFromCity() {
		return driver.findElement(By.id("fromCity")).getAttribute("value");
	}

	public String getToCity() {
		return driver.findElement(By.id("toCity")).getAttribute("value");
	}

	public FlightsHomePage swapCities() {
		String fromBefore = getFromCity();
		String toBefore = getToCity();
		ExtentManager.step("Clicking the swap-cities control (currently " + fromBefore + " -> " + toBefore + ")");
		WebElement swap = driver.findElement(By.cssSelector("span.fltSwipCircle"));
		utils.click(swap);
		utils.sleep(1000);
		ExtentManager.step("After swap: " + getFromCity() + " -> " + getToCity());
		return this;
	}

	// ===================== MULTI-CITY =====================

	/**
	 * Fills the "To" city of a multi-city leg (0-based index). The leg's From
	 * city is either a MakeMyTrip default or carried over from the previous leg.
	 */
	public FlightsHomePage selectMultiCityDestination(int legIndex, String city, String airportCode) {
		return selectMultiCityCity(legIndex, false, city, airportCode);
	}

	/** Fills the "From" city of a multi-city leg (0-based index). */
	public FlightsHomePage selectMultiCityOrigin(int legIndex, String city, String airportCode) {
		return selectMultiCityCity(legIndex, true, city, airportCode);
	}

	private FlightsHomePage selectMultiCityCity(int legIndex, boolean origin, String city, String airportCode) {
		String fieldId = (origin ? "fromAnotherCity" : "toAnotherCity") + legIndex;
		String placeholder = origin ? "From" : "To";
		String cityToken = city.trim().toLowerCase(Locale.ENGLISH);
		String codeSuffix = airportCode != null && !airportCode.isBlank() ? " (" + airportCode + ")" : "";
		ExtentManager.step("Choosing " + (origin ? "origin" : "destination") + " for multi-city leg " + (legIndex + 1)
				+ ": " + city + codeSuffix);

		for (int attempt = 1; attempt <= 2; attempt++) {
			utils.click(visibleElement(By.cssSelector("label[for='" + fieldId + "']")));
			By inputLocator = origin ? FROM_CITY_INPUT : TO_CITY_INPUT;
			WebElement cityInput = utils.waitForVisible(inputLocator);
			utils.type(cityInput, city);
			utils.sleep(400);

			String pickedText = pickSuggestion(city, airportCode);
			ExtentManager.step("Picked airport suggestion: " + pickedText);
			utils.sleep(1200);

			String selected = getMultiCityFieldValue(legIndex, origin);
			if (selected != null && selected.toLowerCase(Locale.ENGLISH).contains(cityToken)) {
				return this;
			}
			ExtentManager.warn("Multi-city leg " + (legIndex + 1) + " " + placeholder + " field shows '" + selected
					+ "' instead of " + city + codeSuffix + " - retrying selection (attempt " + attempt + " of 2)");
		}
		throw new IllegalStateException("Could not select multi-city leg " + (legIndex + 1) + " " + placeholder + " city "
				+ city + codeSuffix + " - field still shows '" + getMultiCityFieldValue(legIndex, origin) + "'");
	}

	public String getMultiCityFieldValue(int legIndex, boolean origin) {
		String fieldId = (origin ? "fromAnotherCity" : "toAnotherCity") + legIndex;
		WebElement field = visibleElement(By.id(fieldId));
		return field.getAttribute("value");
	}

	public boolean isMultiCityLegPresent(int legIndex) {
		try {
			WebElement from = visibleElement(By.id("fromAnotherCity" + legIndex));
			WebElement to = visibleElement(By.id("toAnotherCity" + legIndex));
			return from.isDisplayed() && to.isDisplayed();
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Number of distinct visible multi-city legs currently on the form. */
	public int getMultiCityLegCount() {
		Set<String> visibleIds = new HashSet<>();
		for (WebElement input : driver.findElements(By.cssSelector("input[id^='fromAnotherCity']"))) {
			try {
				if (input.isDisplayed()) {
					visibleIds.add(input.getAttribute("id"));
				}
			} catch (RuntimeException ignored) {
				// Element re-rendered.
			}
		}
		return visibleIds.size();
	}

	/**
	 * Clicks the visible "+ ADD ANOTHER CITY" button. MakeMyTrip renders a
	 * hidden carousel clone of the form as well, so only displayed buttons are
	 * considered.
	 */
	public FlightsHomePage addAnotherCity() {
		ExtentManager.step("Clicking '+ ADD ANOTHER CITY' to add a third multi-city leg");
		WebElement button = firstVisible(By.cssSelector("button[data-cy='addAnotherCity']"));
		if (button == null) {
			throw new IllegalStateException("No visible '+ ADD ANOTHER CITY' button in the multi-city form");
		}
		utils.click(button);
		utils.sleep(1000);
		return this;
	}

	/** Removes a multi-city leg (0-based index) using its remove-city icon. */
	public FlightsHomePage removeMultiCityLeg(int legIndex) {
		ExtentManager.step("Removing multi-city leg " + (legIndex + 1));
		utils.click(visibleElement(By.cssSelector("[data-cy='removeCity-" + legIndex + "']")));
		utils.sleep(1000);
		return this;
	}

	/** Selects the departure date for a multi-city leg (0-based index). */
	public FlightsHomePage selectMultiCityDate(int legIndex, LocalDate date) {
		ExtentManager.step("Selecting departure date for multi-city leg " + (legIndex + 1) + " in the calendar: "
				+ date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)));
		ensureMultiCityCalendarOpen(legIndex);
		selectDateInCalendar(date);
		return this;
	}

	private void ensureMultiCityCalendarOpen(int legIndex) {
		long deadline = System.currentTimeMillis() + 2500;
		while (System.currentTimeMillis() < deadline) {
			if (isCalendarOpen()) {
				return;
			}
			utils.sleep(150);
		}
		utils.click(visibleElement(By.cssSelector("label[for='anotherDeparture " + legIndex + "']")));
		utils.getWait().until(webDriver -> isCalendarOpen());
	}

	// ===================== DATES =====================

	public FlightsHomePage selectDepartureDate(LocalDate date) {
		ExtentManager.step("Selecting departure date in the calendar: "
				+ date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)));
		ensureCalendarOpen(false);
		selectDateInCalendar(date);
		return this;
	}

	public FlightsHomePage selectReturnDate(LocalDate date) {
		ExtentManager.step("Selecting return date in the calendar: "
				+ date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)));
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
			ExtentManager.step("Calendar: moving to the next month");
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
		ExtentManager.step("Opening the travellers panel");
		utils.click(driver.findElement(By.cssSelector("label[for='travellers']")));

		WebElement adultsList = utils.waitForVisible(By.cssSelector("li[data-cy='adults-1']"));
		utils.scrollIntoView(adultsList);

		selectCounter("adults", adults);
		selectCounter("children", children);
		selectCounter("infants", infants);

		ExtentManager.step("Applying travellers: " + adults + " adult(s), " + children + " child(ren), " + infants
				+ " infant(s)");
		utils.click(driver.findElement(By.cssSelector("button[data-cy='travellerApplyBtn']")));

		By cabinCard = By.cssSelector("div[data-cy='cabinClassCard-" + cabinClass.getCardIndex() + "']");
		utils.waitForClickable(cabinCard);
		ExtentManager.step("Selecting cabin class: " + cabinClass.getLabel());
		utils.click(driver.findElement(cabinCard));
		utils.sleep(400);

		utils.click(driver.findElement(By.cssSelector("button[data-cy='cabinClassDoneBtn']")));
		utils.sleep(800);
		ExtentManager.step("Travellers and cabin summary applied: " + getPassengerSummary());
		return this;
	}

	private void selectCounter(String category, int count) {
		ExtentManager.step("Setting " + category + " = " + count);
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

	// ===================== VALIDATION HELPERS =====================

	/** Opens the departure calendar without selecting a date. */
	public FlightsHomePage openDepartureCalendar() {
		if (!isCalendarOpen()) {
			utils.click(visibleElement(By.cssSelector("label[for='departure']")));
			utils.getWait().until(webDriver -> isCalendarOpen());
		}
		return this;
	}

	/**
	 * Checks whether the visible calendar cell for the given date is disabled
	 * (MakeMyTrip marks past dates and, in a round-trip return calendar, dates
	 * before the departure as disabled).
	 */
	public boolean isDateDisabledInOpenCalendar(LocalDate date) {
		WebElement cell = visibleCalendarCell(date);
		return isDisabled(cell);
	}

	/** Checks whether the visible calendar cell for the given date is selected. */
	public boolean isDateSelectedInOpenCalendar(LocalDate date) {
		String classes = visibleCalendarCell(date).getAttribute("class");
		return classes != null && classes.contains("DayPicker-Day--selected");
	}

	private WebElement visibleCalendarCell(LocalDate date) {
		String ariaLabel = date.format(DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH));
		By locator = By.cssSelector("div.DayPicker-Day[aria-label='" + ariaLabel + "']");
		long deadline = System.currentTimeMillis() + 4000;
		while (System.currentTimeMillis() < deadline) {
			WebElement fallback = null;
			for (WebElement cell : driver.findElements(locator)) {
				try {
					if (!cell.isDisplayed()) {
						continue;
					}
					if (!isOutsideMonth(cell)) {
						return cell;
					}
					fallback = cell;
				} catch (RuntimeException ignored) {
					// Cell re-rendered.
				}
			}
			if (fallback != null) {
				return fallback;
			}
			utils.sleep(150);
		}
		throw new IllegalStateException("Date cell '" + ariaLabel + "' is not visible in the open calendar");
	}

	/**
	 * Clicks the From city field, types a query and returns how many autosuggest
	 * rows are visible afterwards (without picking one).
	 */
	public int typeOriginCityQuery(String query) {
		ExtentManager.step("Typing '" + query + "' in the origin city field without choosing a suggestion");
		utils.click(visibleElement(By.cssSelector("label[for='fromCity']")));
		WebElement input = utils.waitForVisible(FROM_CITY_INPUT);
		utils.type(input, query);
		utils.sleep(1200);
		return countVisible(SUGGESTIONS);
	}

	public FlightsHomePage dismissAutosuggest() {
		try {
			driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
			utils.sleep(500);
		} catch (RuntimeException ignored) {
			// Nothing to dismiss.
		}
		return this;
	}

	/**
	 * Clicks SEARCH but expects client-side validation to keep the app on the
	 * landing page (used by negative tests such as same origin/destination).
	 */
	public FlightsHomePage submitSearchExpectingValidation() {
		ExtentManager.step("Clicking the SEARCH button and expecting client-side validation");
		utils.click(visibleElement(By.cssSelector("p[data-cy='submit']")));
		utils.sleep(900);
		return this;
	}

	/** Waits for and returns the "From & To airports cannot be the same" error text. */
	public String waitForSameCityError() {
		WebElement error = utils.waitForVisible(By.cssSelector("#errorMessage .fltErrorMsgText, .fltErrorSection .fltErrorMsgText"));
		return error.getText().replaceAll("\\s+", " ").trim();
	}

	/** Opens the travellers panel without applying changes. */
	public FlightsHomePage openTravellersPanel() {
		ExtentManager.step("Opening the travellers panel");
		utils.click(visibleElement(By.cssSelector("label[for='travellers']")));
		utils.sleep(800);
		return this;
	}

	/** Selects a traveller counter option (category = adults / children / infants). */
	public FlightsHomePage setTravellerCount(String category, int count) {
		ExtentManager.step("Setting " + category + " = " + count);
		utils.click(visibleElement(By.cssSelector("li[data-cy='" + category + "-" + count + "']")));
		utils.sleep(600);
		return this;
	}

	/** Waits for and returns the travellers panel validation message. */
	public String waitForTravellersPanelError() {
		WebElement error = utils.waitForVisible(By.cssSelector(".fltErrorSectionTraveller, .fltErrorSection"));
		return error.getText().replaceAll("\\s+", " ").trim();
	}

	// ===================== SEARCH =====================

	public String search() {
		ExtentManager.step("Clicking the SEARCH button and waiting for the /flight/search URL");
		WebElement searchButton = driver.findElement(By.cssSelector("p[data-cy='submit']"));
		utils.click(searchButton);
		utils.waitForUrlContains("/flight/search");
		utils.sleep(1000);
		String url = driver.getCurrentUrl();
		ExtentManager.step("Browser navigated to: " + url);
		return url;
	}

	private WebElement visibleElement(By locator) {
		WebElement element = firstVisible(locator);
		if (element == null) {
			throw new IllegalStateException("No visible element found for locator: " + locator);
		}
		return element;
	}

	private WebElement firstVisible(By locator) {
		for (WebElement element : driver.findElements(locator)) {
			try {
				if (element.isDisplayed()) {
					return element;
				}
			} catch (RuntimeException ignored) {
				// Element re-rendered.
			}
		}
		return null;
	}

	private int countVisible(By locator) {
		int visible = 0;
		for (WebElement element : driver.findElements(locator)) {
			try {
				if (element.isDisplayed()) {
					visible++;
				}
			} catch (RuntimeException ignored) {
				// Element re-rendered.
			}
		}
		return visible;
	}
}
