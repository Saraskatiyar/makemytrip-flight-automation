# How the MakeMyTrip Flight Automation Flow Works

This document explains, in plain English, what happens when the project runs — which parts talk to the real MakeMyTrip site, which parts are a clearly-labelled local demo fixture, and how to explain the flow in an interview.

## 1. The Big Picture

```text
testng.xml (live, visible Chrome)
  └── FlightSearchTest / FlightValidationTest / FlightBookingTest (all extend BaseTest)
        |
        |  @BeforeMethod: DriverFactory starts a fresh visible Chrome
        |
        ├── 1. FlightsHomePage.open()
        |        Opens https://www.makemytrip.com/flights/ (LIVE site)
        |        Closes the login/promo popup if shown (no login is used)
        |
        ├── 2. Fill the search form on the LIVE site
        |        Trip type -> From city -> To city -> Dates
        |        -> Travellers & cabin class
        |        Round-trip adds travellers/cabin; multi-city adds/removes a
        |        third leg and fills both legs' cities and dates.
        |        Each action is logged as [STEP n] and the element is outlined in orange
        |
        ├── 2b. Validation scenarios (FlightValidationTest; no results page needed)
        |        Same origin/destination -> inline error "From & To airports
        |          cannot be the same", URL stays on /flights
        |        Unknown city query -> 0 autosuggest rows, origin unchanged
        |        Past/pre-departure dates -> disabled calendar cells
        |        Infants > adults -> "Number of infants cannot be more than adults"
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

testng-fixture.xml (-Pfixture, headless, no live site)
  └── FixtureFlowTest (extends BaseTest)
        |
        ├── openFixturePage(pathAndQuery)
        |        Installs the same NetworkInterceptor and navigates directly to
        |        https://www.makemytrip.com/flight/search?... or the fixture's
        |        OWN "Book Now" link (/flight/booking?...)
        |        The real MakeMyTrip URL stays in the address bar; the intercept
        |        returns the clearly-labelled local DEMO FIXTURE page.
        |
        ├── FixtureFlowTest asserts query parsing (route/date/trip type/pax/
        |   cabin, single and round-trip), multi-city Legs line, fare-panel
        |   single-open toggle, booking fare summary arithmetic and disabled
        |   traveller controls.
        |
        └── AccessibilityTest injects vendored axe-core 4.10.3 and audits both
            fixture pages against WCAG 2.0/2.1 A/AA rules (colour contrast,
            labels/names, headings, landmarks); expects 0 violations.
            The same suite runs on Chrome and Microsoft Edge via -Dbrowser=edge.
```

## 2. What Is Real vs What Is a Local Fixture

| Part of the flow | Source | Notes |
| --- | --- | --- |
| Flights landing page, popup close, trip type, city autosuggest, date picker, travellers, cabin class, multi-city add/remove, SEARCH click | **Live makemytrip.com** | Filled and submitted in real Chrome |
| `/flight/search?...` URL created by MakeMyTrip | **Live** | Verified by assertions (itinerary, trip type, pax, cabin, intl) — including two-leg multi-city (`tripType=M`) |
| Client-side validation messages (same city, unknown city, disabled dates, infant > adult) | **Live makemytrip.com** | Verified by `FlightValidationTest`; messages/wording can change if MakeMyTrip updates its site |
| Results page, fare options, traveller-details booking page | **Clearly-labelled local demo fixture** | Served by `fixture/DemoSiteFixture` only when the browser requests `/flight/search` or `/flight/booking`. A yellow "DEMO FIXTURE" banner is visible on the page. Sample airlines/prices are not real MakeMyTrip data. |
| Offline fixture regression suite (`-Pfixture`) | **Clearly-labelled local demo fixture only** | `FixtureFlowTest` navigates directly to `/flight/search?...` with the interceptor installed; no live MakeMyTrip request is made, so it runs headless in CI. |
| Real MakeMyTrip results/booking | **Blocked by MakeMyTrip/Akamai** | Real site returns a 6-byte `200-OK` placeholder to automated browsers on that route. |

Nothing is submitted on the booking page, and no payment or real booking ever happens.

If you want to see the real site behaviour instead of the fixture (for example, to show the anti-bot detection), run:

```powershell
.\mvnw.cmd test -Pdemo -DlocalResultsFixture=false
```

Then `FlightBookingTest` detects the `200-OK` placeholder and skips with an explicit reason and screenshot instead of failing falsely.

To test only the labelled fixture pages (headless, deterministic, no live landing page):

```powershell
.\mvnw.cmd test -Pfixture                    # headless Chrome
.\mvnw.cmd test -Pfixture -Dbrowser=edge     # headless Microsoft Edge
```

The `fixture` Maven profile runs `testng-fixture.xml` (`FixtureFlowTest` + `AccessibilityTest`) with `headless=true`. The GitHub Actions workflow `.github/workflows/fixture-ci.yml` runs the suite in a Chrome/Edge matrix and uploads `test-output/ExtentReport.html`, `screenshots/` and `target/surefire-reports/` as `fixture-test-report-chrome` / `fixture-test-report-edge`.

`AccessibilityTest` uses axe-core 4.10.3 (vendored in `src/test/resources/axe.min.js`, MPL 2.0) with WCAG 2.0/2.1 A/AA tags. It runs entirely offline: the axe script is injected into the intercepted fixture page and `axe.run(document, ...)` is awaited through Selenium's async script support. During development it flagged muted grey text (`#6c7a89`) below AA contrast on both fixtures; those colours were darkened to `#526174` and both audits now report 0 violations (results: 16 rules passed; booking: 17 rules passed with 2 axe "needs review" items for manual judgement).

## 2b. Live Scenarios at a Glance

- `FlightSearchTest` (`live`, `smoke`, `regression`): swap cities; data-driven one-way searches; round-trip with travellers + Business; multi-city (`Delhi → Bengaluru → Goa`) that adds/removes a third leg, fills the second leg and asserts `itinerary=DEL-BLR-…_BLR-GOI-…&tripType=M`.
- `FlightValidationTest` (`live`, `negative`, `regression`): same origin/destination inline error; unknown city shows no suggestions; past and return-before-departure dates disabled; infants cannot outnumber adults.
- `FlightBookingTest` (`live`, `e2e`, `regression`): guided search → results → fares → traveller details (stops before payment).
- Run subsets with `.\mvnw.cmd test -Psmoke` or `.\mvnw.cmd test -Pnegative`.

## 2c. Cross-Browser, Accessibility and Config

- **Browser selection:** `browser` in `config.properties` defaults to `chrome`; `-Dbrowser=edge` switches to Microsoft Edge. `DriverFactory` creates `ChromeDriver` or `EdgeDriver` with matching options and headless flags. The offline fixture + accessibility suite has been run on headless Chrome and headless Edge (8/8 tests in each); live scenarios target visible Chrome.
- **Configuration precedence:** `ConfigReader.getPropertyWithOverride` / `getIntProperty` read the JVM system property first and fall back to `config.properties`, so `-Dbrowser`, `-DbaseUrl`, `-Dheadless`, `-DdemoMode`, `-DlocalResultsFixture`, `-DexplicitWaitSeconds`, `-DpageLoadTimeoutSeconds` etc. override the file without editing it.
- **Logging:** `org.slf4j:slf4j-simple:1.7.36` is a test-scope dependency configured at `warn` level in `src/test/resources/simplelogger.properties`, which removes the SLF4J `StaticLoggerBinder` warning while keeping console output focused on the framework's own `[STEP]`/`[RESULT]`/`[PASS]` narration.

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
pom.xml                       Maven build file: Selenium 4.55, TestNG 7.8, ExtentReports, Jackson,
                              slf4j-simple (test); profiles: demo, fixture, smoke, negative
.github/workflows/            fixture-ci.yml: headless fixture suite on Chrome + Edge (matrix)
                              with uploaded report artifacts
src/main/java/...             Page objects, utilities, demo fixture server
src/main/resources/...        config.properties + local fixture HTML pages
src/test/java/...             BaseTest, tests (FlightSearchTest, FlightValidationTest,
                              FlightBookingTest, FixtureFlowTest, AccessibilityTest),
                              listeners, data provider
src/test/resources/...        testng.xml, testng-demo.xml, testng-fixture.xml,
                              flightSearchData.json, axe.min.js, simplelogger.properties
test-output/ExtentReport.html Generated report (git-ignored)
screenshots/                  Generated milestone/failure screenshots (git-ignored)
```

- **Maven is not installed globally on this machine, so the project includes the Maven Wrapper (`mvnw` / `mvnw.cmd`).** The wrapper downloads and runs Maven 3.9.9 automatically; no separate Maven install is needed.
- If you install Apache Maven (or use the Maven bundled with IntelliJ IDEA), the classic commands work too:
  ```powershell
  mvn test
  mvn test -Pdemo
  mvn test -Pfixture
  mvn test -Psmoke
  mvn test -Pnegative
  ```
- In IntelliJ IDEA / Eclipse: import as a Maven project, then run `src/test/resources/testng.xml` (or `testng-demo.xml`) with the TestNG plugin.

## 6. Class Map

| Class | Responsibility |
| --- | --- |
| `tests.BaseTest` | Starts Chrome before each test, lazily installs the local results fixture before search (or immediately via `openFixturePage`), closes Chrome after each test |
| `tests.FlightSearchTest` | Swap cities, one-way search URL checks, round-trip with travellers/Business URL checks, multi-city two-leg search + add/remove third leg |
| `tests.FlightValidationTest` | Live client-side validation: same origin/destination, unknown city, past/pre-departure dates, infant > adult limit |
| `tests.FixtureFlowTest` | Offline regression suite for the labelled fixture pages: query parsing variants, multi-city legs, fare toggle, booking summary + disabled fields (no payment) |
| `tests.AccessibilityTest` | Offline axe-core WCAG A/AA audits of the results and booking fixture pages (0 violations) |
| `tests.FlightBookingTest` | Guided end-to-end flow: search -> results -> fares -> traveller details (stops before payment) |
| `pages.FlightsHomePage` | Live landing page and search form interactions (trip type, city autosuggest, dates, travellers, cabin, multi-city legs, search, validation helpers) |
| `pages.FlightResultsPage` | Results page detection, anti-bot detection, View Fares / Book Now interactions |
| `pages.BookingPage` | Detects the traveller-details booking page; never submits anything |
| `fixture.DemoSiteFixture` | Serves the clearly-labelled local results/booking fixture pages when MakeMyTrip blocks `/flight/search` |
| `dataproviders.FlightDataProvider` | Loads test scenarios from `flightSearchData.json` |
| `listeners.TestListener` | Prints test banners/results, attaches failure/skip screenshots, flushes the Extent report |
| `utils.ExtentManager` | Numbered step/result/pass logging to console + Extent report, base64 screenshots |
| `utils.DriverFactory` | Creates the Chrome or Edge session (`ThreadLocal<WebDriver>`), honours `-Dbrowser` and `-Dheadless` |
| `utils.Demo` | Orange element highlighting and short demo pauses when Chrome is visible and `demoMode=true` |
| `utils.ElementUtils` | Explicit waits, retrying clicks with scroll/highlight, JS-click fallback |

## 7. Short Interview Explanation

> "This is a Selenium + Java + TestNG framework using the Page Object Model against the real MakeMyTrip flights page. It fills the live search form — trip type, city autosuggest with airport-code matching, calendar dates, travellers and cabin class, including multi-city legs — and verifies the generated `/flight/search` URL for itinerary, trip type, passenger breakdown and cabin class. It also verifies MakeMyTrip's own client-side validation: the same-city error, unknown city with no suggestions, disabled past/pre-departure dates and the infant-vs-adult limit. While testing live I found MakeMyTrip's Akamai protection returns a bare `200-OK` page to automated browsers on the results route. Rather than bypass it, I intercept only that document request and serve a clearly-labelled local demo results and booking fixture, so the full results → fares → traveller-details flow can be demonstrated deterministically. A separate headless `-Pfixture` suite tests those labelled fixture pages directly through the same interceptor — no live site needed — and runs in GitHub Actions on both Chrome and Edge, uploading the Extent report, screenshots and Surefire results. That suite also runs an offline axe-core WCAG A/AA accessibility audit on both fixture pages and fixed a colour-contrast issue it found. The flow stops on the traveller-details page — no payment is automated and no booking is made. Demo mode highlights each element and prints numbered steps to both the console and the Extent report."

## 8. Interview Preparation

See [INTERVIEW_QA.md](INTERVIEW_QA.md) for a longer Q&A report (48 questions) covering the project pitch, framework, live-vs-fixture approach, Selenium/TestNG techniques, accessibility, CI, trade-offs and follow-up improvements.

## 9. Troubleshooting

- **Don't close the Chrome window while tests are running.** The framework opens and closes Chrome itself for each scenario; closing it mid-run causes an `invalid session id` / `no such window` error and a failed/retried test.
- **Run with visible Chrome (default).** MakeMyTrip does not render the flight search widget in headless Chrome, so `-Dheadless=true` will time out waiting for the search form.
- **The full live suite takes about 6 minutes with demo pauses** (10 scenarios). For shorter runs: `.\mvnw.cmd test -DdemoMode=false` (no highlights/pauses), `.\mvnw.cmd test -Pdemo` (single guided scenario, about 40–45 seconds), `.\mvnw.cmd test -Psmoke` (3 live smoke scenarios) or `.\mvnw.cmd test -Pnegative` (4 validation scenarios). For a deterministic, headless, offline run use `.\mvnw.cmd test -Pfixture` (about 12 seconds; add `-Dbrowser=edge` for Edge).
- **Extent report:** open `test-output/ExtentReport.html` (screenshots are embedded, so the single HTML file is self-contained).
