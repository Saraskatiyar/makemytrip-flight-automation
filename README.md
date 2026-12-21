# MakeMyTrip Flight Search Automation

A Selenium + Java + TestNG automation framework built with the Page Object Model (POM) to automate the **flight search flow on [makemytrip.com](https://www.makemytrip.com/flights/)**.

The framework drives the real MakeMyTrip flights page: trip type, city autosuggest, date picker, travellers, cabin class, and search submission. A booking-flow test is also included that continues from the results page through fare selection to the traveller-details booking page (stopping before payment). See [Live-site limitation](#live-site-limitation-important) below.

## Tech Stack

- **Language:** Java 17
- **Automation:** Selenium WebDriver 4.55
- **Test Framework:** TestNG 7.8
- **Build Tool:** Maven (Maven Wrapper included – no global Maven install needed)
- **Design Pattern:** Page Object Model (POM)
- **Reporting:** Extent Reports (with failure/skip screenshots) + Surefire reports
- **Data-Driven Testing:** JSON test data via TestNG `@DataProvider`

## What Is Automated

| Area | Details |
| --- | --- |
| Flights landing page | Opens `https://www.makemytrip.com/flights/`, waits for the React widget, closes the login/promo modal |
| Trip type | One Way, Round Trip, Multi City tabs |
| Origin / destination | Clicks the city field, types into the autosuggest input, selects the matching airport suggestion |
| Swap cities | Swaps origin and destination |
| Date picker | Selects departure and return dates relative to today, navigating months when needed |
| Travellers | Adults, children, infants selection and "Next" |
| Cabin class | Economy, Premium Economy, Business, First |
| Search submission | Clicks SEARCH and waits for navigation to `/flight/search` |
| URL verification | Asserts itinerary, trip type, passenger breakdown, cabin class and domestic flag in the query string |
| Results → booking | Best-effort results/fare/booking page objects; test stops on the traveller-details booking page and never enters payment details |

## Project Structure

```
pom.xml
mvnw / mvnw.cmd                 Maven Wrapper
src/main/java
├── exceptions/                 SiteBlockedException (anti-bot placeholder detection)
├── pages/                      FlightsHomePage, FlightResultsPage, BookingPage, TripType, CabinClass
└── utils/                      DriverFactory, ElementUtils, ConfigReader, ExtentManager
src/main/resources
└── config.properties           baseUrl, browser, headless, timeouts
src/test/java
├── dataproviders/              FlightDataProvider (loads JSON scenarios)
├── listeners/                  TestListener (Extent Reports + screenshots), RetryAnalyzer
└── tests/                      BaseTest, FlightSearchTest, FlightBookingTest
src/test/resources
├── flightSearchData.json       One-way and round-trip search data
└── testng.xml                  TestNG suite
```

## Prerequisites

- JDK 17 or newer
- Google Chrome
- Internet access (tests run against the live MakeMyTrip site)
- No global Maven installation required – use `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux)

## Run the Tests

From the project root:

```powershell
# Windows (runner uses the Maven Wrapper)
.\mvnw.cmd test
```

```bash
# macOS / Linux
./mvnw test
```

> **Use a visible Chrome window (default).** `headless=false` is the default. Do not force `-Dheadless=true`: MakeMyTrip does not render its flight widget to headless Chrome, so the landing page appears without the search form.

The suite takes roughly 90 seconds because each scenario drives the live site in a fresh browser session.

## Test Scenarios

| Test | Data | What it verifies |
| --- | --- | --- |
| `FlightSearchTest.testOneWayFlightSearch` | Delhi → Mumbai (Economy, 1 adult), Bengaluru → Delhi (Economy, 1 adult) | One-way search URL contains the expected `itinerary=DEL-BOM-dd/MM/yyyy`, `tripType=O`, `paxType=A-1_C-0_I-0`, `cabinClass=E`, `intl=false` |
| `FlightSearchTest.testRoundTripFlightSearchWithTravellersAndBusinessClass` | Delhi ⇄ Mumbai round trip, 2 adults + 1 child, Business | Travellers summary shows 3 travellers, cabin summary shows Business Class, URL contains `itinerary=DEL-BOM-…_BOM-DEL-…`, `tripType=R`, `paxType=A-2_C-1_I-0`, `cabinClass=B` |
| `FlightSearchTest.testSwapCities` | Delhi → Mumbai | Swap control exchanges origin and destination values |
| `FlightBookingTest.testFlightSearchToBookingPage` | Delhi → Mumbai one way | Continues results → View Fares → Book Now → booking page; **auto-skips** when MakeMyTrip serves its anti-bot placeholder |

Example search URLs produced by the passing runs:

```text
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-1_C-0_I-0&intl=false&cabinClass=E&lang=eng
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026_BOM-DEL-05/01/2027&tripType=R&paxType=A-2_C-1_I-0&intl=false&cabinClass=B&lang=eng
```

Dates are calculated from the day the tests run (`+10` days for departure etc.), so the dates in the URL change over time.

## Live-Site Limitation (Important)

The flight search **form** is fully automated and verified live. The **results/booking pages are not reachable from automated browsers** on this site:

- Submitting the search correctly navigates to `https://www.makemytrip.com/flight/search?...`.
- MakeMyTrip (fronted by Akamai Bot Manager) then returns a tiny placeholder page whose body is just `200-OK` instead of the results page. This happens for Selenium/ChromeDriver, Chrome attached over CDP, and even direct navigation in a fresh Chrome profile.
- This is an anti-bot response, not a broken locator or a bug in the search flow. The framework detects it (`FlightResultsPage.isBotChallengePage()`), logs the outcome, and `FlightBookingTest` skips with an explicit reason and an attached screenshot. The project deliberately does **not** attempt to bypass bot protection.
- If the real results page is served, `FlightBookingTest` proceeds through flight/fare selection to the booking page. The results/fare locators in `FlightResultsPage` are best-effort text/class locators because the page could not be live-verified behind the block.

No payment step is automated: the flow stops on the traveller-details page and no ticket is purchased.

## Reports and Screenshots

After a run:

- **Extent Report:** `test-output/ExtentReport.html`
- **Surefire report:** `target/surefire-reports/TestSuite.txt` and `TEST-TestSuite.xml`
- **Failure/skip screenshots:** `screenshots/`

## Design Notes

- **Thread-safe driver:** `DriverFactory` uses `ThreadLocal<WebDriver>`, so tests are ready for parallel execution.
- **Resilient interactions:** `ElementUtils` combines explicit waits, scroll-into-view, a click retry loop for carousel/ad overlays, and a JS-click fallback.
- **Dynamic locators:** City selection waits for an autosuggest suggestion containing the requested city; date selection matches `aria-label` values and navigates months.
- **Retry policy:** `RetryAnalyzer` retries a transient UI timeout once, but never retries deliberate skips or assertion failures.
- **Screenshots on skip/failure:** `TestListener` captures the browser state, which is how the `200-OK` anti-bot placeholder is documented in the Extent report.
- **Configuration overrides:** `-DexplicitWaitSeconds=30`, `-DpageLoadTimeoutSeconds=90`, `-DreportPath=...` can be passed on the Maven command line. (`DriverFactory` still supports `-Dheadless=true`, but MakeMyTrip does not render the search widget in headless Chrome.)

## Notes

- MakeMyTrip is a live commercial site; DOM structure and class names can change over time.
- This project is intended for educational/portfolio use. Respect MakeMyTrip's terms of service and do not use it to make real bookings or scrape data at scale.
