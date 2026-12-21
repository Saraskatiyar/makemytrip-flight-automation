# How the MakeMyTrip Flight Automation Flow Works

This document explains, in plain English, what happens when the project runs — which parts talk to the real MakeMyTrip site, which parts are a clearly-labelled local demo fixture, and how to explain the flow in an interview.

## 1. The Big Picture

```text
testng.xml
  └── FlightSearchTest / FlightBookingTest   (both extend BaseTest)
        |
        |  @BeforeMethod: DriverFactory starts a fresh visible Chrome
        |
        ├── 1. FlightsHomePage.open()
        |        Opens https://www.makemytrip.com/flights/ (LIVE site)
        |        Closes the login/promo popup if shown (no login is used)
        |
        ├── 2. Fill the search form on the LIVE site
        |        Trip type -> From city -> To city -> Dates
        |        -> Travellers & cabin class (round-trip scenario)
        |        Each action is logged as [STEP n] and the element is outlined in orange
        |
        ├── 3. home.search()
        |        Clicks SEARCH and waits for the real /flight/search URL
        |        Example:
        |        /flight/search?itinerary=DEL-BOM-31/12/2026&tripType=O
        |                       &paxType=A-1_C-0_I-0&intl=false&cabinClass=E&lang=eng
        |        Tests assert itinerary, trip type, passengers, cabin and intl flag
        |
        ├── 4. FlightResultsPage.waitForOutcome()
        |        MakeMyTrip serves a bare "200-OK" anti-bot page to automated browsers
        |        on /flight/search. So the framework intercepts ONLY that document
        |        request (Selenium NetworkInterceptor) and returns a clearly-labelled
        |        local demo results page at the SAME real /flight/search URL.
        |        (No bot protection is bypassed; the blocked response is replaced.)
        |
        ├── 5. Results -> Fares (demo fixture page)
        |        FlightResultsPage.openFareOptionsForFirstFlight() clicks VIEW FARES
        |        FlightResultsPage.selectFirstFare() clicks BOOK NOW
        |
        ├── 6. Booking page (demo fixture page)
        |        BookingPage.waitForBookingPage() waits for /flight/booking
        |        Automation STOPS on the Traveller Details page:
        |        no traveller details are submitted, no payment, no ticket booked
        |
        |  @AfterMethod: closes Chrome
        |  TestListener + ExtentManager: console narration + Extent report + screenshots
        |
        └── FlightBookingTest stops here (and would auto-skip if the fixture is
            turned off with -DlocalResultsFixture=false and the real 200-OK page appears)
```

## 2. What Is Real vs What Is a Local Fixture

| Part of the flow | Source | Notes |
| --- | --- | --- |
| Flights landing page, popup close, trip type, city autosuggest, date picker, travellers, cabin class, SEARCH click | **Live makemytrip.com** | Filled and submitted in real Chrome |
| `/flight/search?...` URL created by MakeMyTrip | **Live** | Verified by assertions (itinerary, trip type, pax, cabin, intl) |
| Results page, fare options, traveller-details booking page | **Clearly-labelled local demo fixture** | Served by `fixture/DemoSiteFixture` only when the browser requests `/flight/search` or `/flight/booking`. A yellow "DEMO FIXTURE" banner is visible on the page. Sample airlines/prices are not real MakeMyTrip data. |
| Real MakeMyTrip results/booking | **Blocked by MakeMyTrip/Akamai** | Real site returns a 6-byte `200-OK` placeholder to automated browsers on that route. |

Nothing is submitted on the booking page, and no payment or real booking ever happens.

If you want to see the real site behaviour instead of the fixture (for example, to show the anti-bot detection), run:

```powershell
.\mvnw.cmd test -Pdemo -DlocalResultsFixture=false
```

Then `FlightBookingTest` detects the `200-OK` placeholder and skips with an explicit reason and screenshot instead of failing falsely.

## 3. What You See When the Demo Runs

Command:

```powershell
.\mvnw.cmd test -Pdemo
```

Expected console (shortened):

```text
================================================================================
  TEST 1: testFlightSearchToBookingPage
  Goal  : Search a one-way Delhi to Mumbai flight, choose a fare and reach the booking page without making a payment
================================================================================
  [RESULT] Scenario: One-way Delhi -> Mumbai on Thu, 31 Dec 2026
  [STEP 1] Opening MakeMyTrip flights landing page: https://www.makemytrip.com/flights/
  [STEP 2] Closed the login/promo popup (no MakeMyTrip account or login is used)
  [RESULT] Landing page ready - flight search widget is visible
  [SCREENSHOT] Stage 1 - MakeMyTrip landing page -> screenshots/...
  [STEP 3] Selecting trip type: One Way
  [STEP 4] Choosing From city: Delhi (DEL)
  [STEP 5] Picked airport suggestion: DEL New Delhi, India ...
  [STEP 6] Origin selected: New Delhi
  [STEP 7] Choosing To city: Mumbai (BOM)
  [STEP 8] Picked airport suggestion: BOM Mumbai, India ...
  [STEP 9] Destination selected: Mumbai
  [STEP 10] Selecting departure date in the calendar: Thu, 31 Dec 2026
  [SCREENSHOT] Stage 2 - Search form filled (Delhi to Mumbai) -> screenshots/...
  [STEP 11] Clicking the SEARCH button and waiting for the /flight/search URL
  [FIXTURE] Serving local demo results page for https://www.makemytrip.com/flight/search ...
  [STEP 12] Browser navigated to: https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-...
  [PASS] Search submitted and browser navigated to /flight/search
  [STEP 13] Inspecting the /flight/search response: looking for flight cards or the anti-bot placeholder
  [RESULT] Stage 3: MakeMyTrip blocks automated browsers on the results route, so the framework served its clearly-labelled local demo results page at the real /flight/search URL.
  [SCREENSHOT] Stage 3 - Local demo results fixture at real search URL -> screenshots/...
  [PASS] Stage 3 - results page loaded (4 visible flight card(s), local demo fixture)
  [STEP 14] Clicking 'View Fares' on the first flight in the results list
  [SCREENSHOT] Stage 4 - Fare options expanded for the first flight -> screenshots/...
  [STEP 15] Clicking 'Book Now' on the first fare option
  [FIXTURE] Serving local demo traveller-details page for https://www.makemytrip.com/flight/booking
  [STEP 16] Waiting for the traveller-details booking page (flow stops on this page - no payment)
  [SCREENSHOT] Stage 5 - Traveller details booking page (STOP here) -> screenshots/...
  [PASS] Stage 5 - reached the traveller-details booking page. Stopping here - no payment details entered and no ticket purchased.
  [RESULT] Note: the results/booking pages in this run are clearly-labelled local demo fixtures; the live search form and the /flight/search navigation were real.
  >>> RESULT: PASSED - testFlightSearchToBookingPage
```

In the browser, the visible Chrome window outlines each element in orange before interacting with it, pauses briefly (demo mode), shows the live MakeMyTrip search form, then the demo results page, expanded fare options, and finally the traveller-details booking page. Each stage is screenshotted into `screenshots/` and embedded in `test-output/ExtentReport.html`.

## 4. About Login

- **This MakeMyTrip project does not log in and does not need a MakeMyTrip account.** It searches flights as a guest. The MakeMyTrip landing page sometimes shows a login/promo popup, and `FlightsHomePage.closeLoginModalIfPresent()` simply closes it.
- If an interviewer asks about login automation, point to the other project (`selenium-testng-pom-framework`), which tests login against the Automation Exercise practice site:
  - Credentials are read from `src/test/resources/loginData.local.json` (git-ignored, never committed) or `TEST_EMAIL` / `TEST_PASSWORD` environment variables.
  - `LoginPage` enters the email/password and submits; `LoginTest` verifies the logged-in state.

## 5. Maven and Project Layout (Traditional Setup)

The project is a standard Maven + TestNG Selenium project:

```text
pom.xml                       Maven build file: Selenium 4.55, TestNG 7.8, ExtentReports, Jackson
src/main/java/...             Page objects, utilities, demo fixture server
src/main/resources/...        config.properties + local fixture HTML pages
src/test/java/...             BaseTest, tests, listeners, data provider
src/test/resources/...        testng.xml, testng-demo.xml, flightSearchData.json
test-output/ExtentReport.html Generated report (git-ignored)
screenshots/                  Generated milestone/failure screenshots (git-ignored)
```

- **Maven is not installed globally on this machine, so the project includes the Maven Wrapper (`mvnw` / `mvnw.cmd`).** The wrapper downloads and runs Maven 3.9.9 automatically; no separate Maven install is needed.
- If you install Apache Maven (or use the Maven bundled with IntelliJ IDEA), the classic commands work too:
  ```powershell
  mvn test
  mvn test -Pdemo
  ```
- In IntelliJ IDEA / Eclipse: import as a Maven project, then run `src/test/resources/testng.xml` (or `testng-demo.xml`) with the TestNG plugin.

## 6. Class Map

| Class | Responsibility |
| --- | --- |
| `tests.BaseTest` | Starts Chrome before each test, lazily installs the local results fixture before search, closes Chrome after each test |
| `tests.FlightSearchTest` | Swap cities, one-way search URL checks, round-trip with travellers/Business URL checks |
| `tests.FlightBookingTest` | Guided end-to-end flow: search -> results -> fares -> traveller details (stops before payment) |
| `pages.FlightsHomePage` | Live landing page and search form interactions (trip type, city autosuggest, dates, travellers, cabin, search) |
| `pages.FlightResultsPage` | Results page detection, anti-bot detection, View Fares / Book Now interactions |
| `pages.BookingPage` | Detects the traveller-details booking page; never submits anything |
| `fixture.DemoSiteFixture` | Serves the clearly-labelled local results/booking fixture pages when MakeMyTrip blocks `/flight/search` |
| `dataproviders.FlightDataProvider` | Loads test scenarios from `flightSearchData.json` |
| `listeners.TestListener` | Prints test banners/results, attaches failure/skip screenshots, flushes the Extent report |
| `utils.ExtentManager` | Numbered step/result/pass logging to console + Extent report, base64 screenshots |
| `utils.DriverFactory` | Creates the Chrome session (`ThreadLocal<WebDriver>`) |
| `utils.Demo` | Orange element highlighting and short demo pauses when Chrome is visible and `demoMode=true` |
| `utils.ElementUtils` | Explicit waits, retrying clicks with scroll/highlight, JS-click fallback |

## 7. Short Interview Explanation

> "This is a Selenium + Java + TestNG framework using the Page Object Model against the real MakeMyTrip flights page. It fills the live search form — trip type, city autosuggest with airport-code matching, calendar dates, travellers and cabin class — and verifies the generated `/flight/search` URL for itinerary, trip type, passenger breakdown and cabin class. While testing live I found MakeMyTrip's Akamai protection returns a bare `200-OK` page to automated browsers on the results route. Rather than bypass it, I intercept only that document request and serve a clearly-labelled local demo results and booking fixture, so the full results → fares → traveller-details flow can be demonstrated deterministically. The test stops on the traveller-details page — no payment is automated and no booking is made. Demo mode highlights each element and prints numbered steps to both the console and the Extent report."

## 8. Troubleshooting

- **Don't close the Chrome window while tests are running.** The framework opens and closes Chrome itself for each scenario; closing it mid-run causes an `invalid session id` / `no such window` error and a failed/retried test.
- **Run with visible Chrome (default).** MakeMyTrip does not render the flight search widget in headless Chrome, so `-Dheadless=true` will time out waiting for the search form.
- **The suite takes about 2–3 minutes with demo pauses.** For a shorter run: `.\mvnw.cmd test -DdemoMode=false` (no highlights/pauses) or `.\mvnw.cmd test -Pdemo` (single guided scenario, about 40–45 seconds).
- **Extent report:** open `test-output/ExtentReport.html` (screenshots are embedded, so the single HTML file is self-contained).
