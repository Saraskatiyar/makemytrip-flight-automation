# MakeMyTrip Flight Search Automation

A Selenium + Java + TestNG automation framework built with the Page Object Model (POM) to automate the **flight search flow on [makemytrip.com](https://www.makemytrip.com/flights/)**.

The framework drives the real MakeMyTrip flights landing page: closing the login/promo popup, choosing trip type, picking cities from the live autosuggest, selecting calendar dates, setting travellers and cabin class, submitting the search, and verifying the generated `/flight/search` URL. A guided end-to-end test continues from the results page through fare selection to the traveller-details booking page and stops there (no payment, no real booking).

Because MakeMyTrip blocks automated browsers on the results/booking routes, those two pages are served as **clearly-labelled local demo fixtures** at the real MakeMyTrip URLs. See [Live-site limitation](#live-site-limitation-important) and [FLOW.md](FLOW.md) for the full picture.

## Tech Stack

- **Language:** Java 17+
- **Automation:** Selenium WebDriver 4.55 (including `NetworkInterceptor` for the local demo fixture)
- **Test Framework:** TestNG 7.8
- **Build Tool:** Maven (Maven Wrapper included – no global Maven install needed)
- **Design Pattern:** Page Object Model (POM)
- **Reporting:** Extent Reports (base64-embedded screenshots) + Surefire reports
- **Data-Driven Testing:** JSON test data via TestNG `@DataProvider`

## Quick Start

From the project root (Windows):

```powershell
# Guided single-scenario demo (~45 seconds, narrated, with orange highlights)
.\mvnw.cmd test -Pdemo

# Full suite (5 scenarios, ~2-3 minutes with demo pauses)
.\mvnw.cmd test
```

macOS / Linux:

```bash
./mvnw test -Pdemo
./mvnw test
```

> **Use a visible Chrome window (default).** `headless=false` is the default. Do not force `-Dheadless=true`: MakeMyTrip does not render its flight widget to headless Chrome, so the landing page appears without the search form.
>
> **Do not close the Chrome window while a test is running.** The framework opens and closes Chrome itself for each scenario; closing it mid-run causes an `invalid session id` error.

If you already have Apache Maven installed (or use the Maven bundled with IntelliJ IDEA), the classic commands work too: `mvn test` and `mvn test -Pdemo`. You can also import the project as a Maven project in IntelliJ/Eclipse and run `src/test/resources/testng.xml` or `testng-demo.xml` directly with the TestNG plugin.

## What Is Automated

| Area | Details |
| --- | --- |
| Flights landing page | Opens `https://www.makemytrip.com/flights/` live, waits for the React widget, closes the login/promo modal if shown (no login is used) |
| Trip type | One Way, Round Trip, Multi City tabs |
| Origin / destination | Clicks the city field, types into the live autosuggest input, selects the suggestion matching the expected airport code |
| Swap cities | Swaps origin and destination |
| Date picker | Selects departure and return dates relative to today, navigating months when needed |
| Travellers | Adults, children, infants selection and "Next" |
| Cabin class | Economy, Premium Economy, Business, First |
| Search submission | Clicks SEARCH and waits for navigation to `/flight/search` |
| URL verification | Asserts itinerary, trip type, passenger breakdown, cabin class and domestic flag in the query string |
| Results → fare → booking | Clearly-labelled local demo fixture pages served at the real `/flight/search` and `/flight/booking` URLs; the test stops on the traveller-details page and never enters payment details |

## Test Scenarios

| Test | Data | What it verifies |
| --- | --- | --- |
| `FlightSearchTest.testSwapCities` | Delhi → Mumbai | Swap control exchanges origin and destination values |
| `FlightSearchTest.testOneWayFlightSearch` | Delhi → Mumbai (Economy, 1 adult), Bengaluru → Delhi (Economy, 1 adult) | One-way search URL contains the expected `itinerary=DEL-BOM-dd/MM/yyyy`, `tripType=O`, `paxType=A-1_C-0_I-0`, `cabinClass=E`, `intl=false`; results fixture renders 4 sample flight cards |
| `FlightSearchTest.testRoundTripFlightSearchWithTravellersAndBusinessClass` | Delhi ⇄ Mumbai round trip, 2 adults + 1 child, Business | Travellers summary shows 3 travellers, cabin summary shows Business Class, URL contains `itinerary=DEL-BOM-…_BOM-DEL-…`, `tripType=R`, `paxType=A-2_C-1_I-0`, `cabinClass=B` |
| `FlightBookingTest.testFlightSearchToBookingPage` | Delhi → Mumbai one way (guided demo profile) | Live search → results fixture → View Fares → Book Now → traveller-details fixture; stops before payment. If the fixture is disabled and MakeMyTrip serves its `200-OK` placeholder, the test skips with an explicit reason and screenshot |

Example search URLs produced by passing runs:

```text
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-1_C-0_I-0&intl=false&cabinClass=E&lang=eng
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026_BOM-DEL-05/01/2027&tripType=R&paxType=A-2_C-1_I-0&intl=false&cabinClass=B&lang=eng
```

Dates are calculated from the day the tests run (`+10` days for departure etc.), so the dates in the URL change over time.

## Live-Site Limitation (Important)

- Submitting the search correctly navigates to `https://www.makemytrip.com/flight/search?...`.
- MakeMyTrip (fronted by Akamai Bot Manager) then returns a tiny placeholder page whose body is just `200-OK` instead of the results page to automated browsers. This is an anti-bot response, not a broken locator or a bug in the search flow.
- **The project does not try to bypass bot protection.** Instead, `fixture/DemoSiteFixture` uses Selenium's `NetworkInterceptor` to intercept only the document request for `/flight/search` and `/flight/booking` and return a clearly-labelled local demo results page or traveller-details page. The real MakeMyTrip `/flight/search?...` URL stays in the address bar, and every fixture page shows a yellow **DEMO FIXTURE** banner. Sample airlines and prices are not real MakeMyTrip data.
- The results/fare locators in `FlightResultsPage` were designed and are tested against that labelled fixture DOM.
- If you want to see the real site response and anti-bot detection instead, run with the fixture disabled:
  ```powershell
  .\mvnw.cmd test -Pdemo -DlocalResultsFixture=false
  ```
  `FlightBookingTest` then detects the `200-OK` placeholder, attaches a screenshot, and skips with an explicit reason.

No payment step is automated: the flow stops on the traveller-details page and no ticket is purchased. The booking fixture's form fields are disabled.

## Demo Mode and Narration

Demo settings live in `src/main/resources/config.properties` and can be overridden on the command line:

| Property | Default | Purpose |
| --- | --- | --- |
| `demoMode` | `true` | Adds short pauses and orange element highlighting in visible Chrome |
| `highlightElements` | `true` | Outlines each element in orange before interacting with it |
| `actionPauseMillis` | `450` | Pause after each highlighted action |
| `holdOnSkipSeconds` | `5` | Keeps the browser open briefly on a skipped test so the reason is visible |
| `localResultsFixture` | `true` | Serves the labelled local demo results/booking pages on blocked routes |

Example fast run without highlights or pauses:

```powershell
.\mvnw.cmd test -DdemoMode=false
```

The console prints numbered `[STEP]`, `[RESULT]`, `[PASS]` lines and `[SCREENSHOT]` paths for each scenario, so the flow is easy to follow in an interview demo.

## About Login

**This MakeMyTrip project does not log in and does not need a MakeMyTrip account.** It searches as a guest; the landing page's login/promo popup is simply closed (`FlightsHomePage.closeLoginModalIfPresent()`).

Login automation lives in the companion project **`selenium-testng-pom-framework`** (Automation Exercise practice site):

- Credentials come from `src/test/resources/loginData.local.json` (git-ignored and never committed) or from the `TEST_EMAIL` / `TEST_PASSWORD` environment variables.
- `LoginPage` enters the credentials and submits; `LoginTest` verifies the logged-in state.

## How the Flow Works

See [FLOW.md](FLOW.md) for a step-by-step flow diagram, the real-versus-fixture table, sample narrated console output, class map, and a short interview explanation.

## Project Structure

```
pom.xml                              Maven build + `demo` profile (single guided scenario)
mvnw / mvnw.cmd                      Maven Wrapper (no global Maven required)
FLOW.md                              End-to-end flow, login and build documentation
src/main/java
├── exceptions/                      SiteBlockedException (anti-bot placeholder detection)
├── fixture/                         DemoSiteFixture (serves labelled local results/booking pages)
├── pages/                           FlightsHomePage, FlightResultsPage, BookingPage, TripType, CabinClass
└── utils/                           DriverFactory, ElementUtils, ConfigReader, ExtentManager, Demo
src/main/resources
├── config.properties                baseUrl, browser, headless, timeouts, demo settings
└── fixture/                         flight-results.html, flight-booking.html (labelled demo pages)
src/test/java
├── dataproviders/                   FlightDataProvider (loads JSON scenarios)
├── listeners/                       TestListener (banners, screenshots, Extent report), RetryAnalyzer
└── tests/                           BaseTest, FlightSearchTest, FlightBookingTest
src/test/resources
├── flightSearchData.json            One-way and round-trip search data
├── testng.xml                       Full TestNG suite
└── testng-demo.xml                  Guided demo suite (FlightBookingTest only)
```

## Prerequisites

- JDK 17 or newer
- Google Chrome
- Internet access (the landing page, search form and generated URL are live)
- No global Maven installation required – use `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux)

## Reports and Screenshots

After a run:

- **Extent Report:** `test-output/ExtentReport.html` (self-contained; screenshots are base64-embedded)
- **Surefire report:** `target/surefire-reports/TestSuite.txt` and `TEST-TestSuite.xml`
- **Milestone/failure screenshots:** `screenshots/`

## Design Notes

- **Thread-safe driver:** `DriverFactory` uses `ThreadLocal<WebDriver>`, so tests are ready for parallel execution.
- **Resilient interactions:** `ElementUtils` combines explicit waits, scroll-into-view, a click retry loop for carousel/ad overlays, and a JS-click fallback.
- **Dynamic locators:** City selection waits for an autosuggest suggestion matching the city/airport code, retries once if the field still shows a different city, and re-locates rows because the list re-renders.
- **Narrated demo:** `Demo` highlights elements in orange; `ExtentManager` numbers steps and embeds screenshots; `TestListener` prints test banners, per-test results, and the final summary.
- **Retry policy:** `RetryAnalyzer` retries a transient UI timeout once, but never retries deliberate skips or assertion failures.
- **Screenshots on skip/failure:** `TestListener` captures the browser state and attaches it to the Extent report.
- **Configuration overrides:** `-DexplicitWaitSeconds=30`, `-DpageLoadTimeoutSeconds=90`, `-DdemoMode=false`, `-DlocalResultsFixture=false`, `-DreportPath=...`.

## Notes

- MakeMyTrip is a live commercial site; DOM structure and class names can change over time.
- The results/booking pages shown during runs are local demo fixtures with sample data and a visible DEMO FIXTURE banner; only the landing page, search form interactions and generated `/flight/search` URL are live MakeMyTrip.
- This project is intended for educational/portfolio use. Respect MakeMyTrip's terms of service and do not use it to make real bookings or scrape data at scale.
