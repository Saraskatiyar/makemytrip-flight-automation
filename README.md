# MakeMyTrip Flight Search Automation

A Selenium + Java + TestNG automation framework built with the Page Object Model (POM) to automate the **flight search flow on [makemytrip.com](https://www.makemytrip.com/flights/)**.

The framework drives the real MakeMyTrip flights landing page: closing the login/promo popup, choosing trip type (One Way, Round Trip, Multi City), picking cities from the live autosuggest, selecting calendar dates, adding/removing multi-city legs, setting travellers and cabin class, submitting the search, and verifying the generated `/flight/search` URL. It also verifies MakeMyTrip's client-side validation rules (same origin/destination, unknown city, past/pre-departure dates, infant-to-adult limits). A guided end-to-end test continues from the results page through fare selection to the traveller-details booking page and stops there (no payment, no real booking).

Because MakeMyTrip blocks automated browsers on the results/booking routes, those two pages are served as **clearly-labelled local demo fixtures** at the real MakeMyTrip URLs. A separate **offline fixture regression suite** (`-Pfixture`, headless, CI-friendly) tests those labelled fixture pages directly through Selenium's `NetworkInterceptor` — no live landing page is loaded. See [Live-site limitation](#live-site-limitation-important) and [FLOW.md](FLOW.md) for the full picture.

## Tech Stack

- **Language:** Java 17+
- **Automation:** Selenium WebDriver 4.55 (including `NetworkInterceptor` for the local demo fixture); Chrome default, Edge supported
- **Test Framework:** TestNG 7.8
- **Build Tool:** Maven (Maven Wrapper included – no global Maven install needed)
- **Design Pattern:** Page Object Model (POM)
- **Reporting:** Extent Reports (base64-embedded screenshots) + Surefire reports
- **Data-Driven Testing:** JSON test data via TestNG `@DataProvider`
- **Accessibility:** axe-core 4.10.3 (vendored in test resources) auditing the labelled fixture pages for WCAG A/AA rules

## Quick Start

From the project root (Windows):

```powershell
# Guided single-scenario live demo (~45 seconds, narrated, with orange highlights)
.\mvnw.cmd test -Pdemo

# Full live suite: search, validation/negative and guided booking scenarios (~6 minutes with demo pauses)
.\mvnw.cmd test

# Offline fixture regression suite: headless Chrome, deterministic, no live site needed (~12 seconds)
.\mvnw.cmd test -Pfixture

# Cross-browser offline fixture run: same suite in headless Microsoft Edge
.\mvnw.cmd test -Pfixture -Dbrowser=edge

# TestNG group subsets (live, visible Chrome)
.\mvnw.cmd test -Psmoke      # short smoke subset: swap, one-way, multi-city
.\mvnw.cmd test -Pnegative   # validation/negative scenarios only
```

macOS / Linux:

```bash
./mvnw test -Pdemo
./mvnw test
./mvnw test -Pfixture
./mvnw test -Pfixture -Dbrowser=edge
./mvnw test -Psmoke
./mvnw test -Pnegative
```

> **Use a visible Chrome window for live tests (default).** `headless=false` is the default. Do not force `-Dheadless=true` on live scenarios: MakeMyTrip does not render its flight widget to headless Chrome, so the landing page appears without the search form. The `-Pfixture` profile sets `headless=true` itself because it navigates directly to intercepted `/flight/search` pages and never loads the live site.
>
> **Do not close the Chrome window while a test is running.** The framework opens and closes Chrome itself for each scenario; closing it mid-run causes an `invalid session id` error.

If you already have Apache Maven installed (or use the Maven bundled with IntelliJ IDEA), the classic commands work too: `mvn test`, `mvn test -Pdemo`, `mvn test -Pfixture`, `mvn test -Psmoke`, `mvn test -Pnegative`. You can also import the project as a Maven project in IntelliJ/Eclipse and run `testng.xml`, `testng-demo.xml` or `testng-fixture.xml` directly with the TestNG plugin.

## What Is Automated

| Area | Details |
| --- | --- |
| Flights landing page | Opens `https://www.makemytrip.com/flights/` live, waits for the React widget, closes the login/promo modal if shown (no login is used) |
| Trip type | One Way, Round Trip, Multi City tabs |
| Origin / destination | Clicks the city field, types into the live autosuggest input, selects the suggestion matching the expected airport code |
| Swap cities | Swaps origin and destination |
| Multi-city | Adds/removes a third leg, fills the second leg's destination and picks departure dates for each leg |
| Date picker | Selects departure and return dates relative to today, navigating months when needed; verifies past and pre-departure dates are disabled |
| Travellers | Adults, children, infants selection and "Next"; verifies infants cannot outnumber adults |
| Cabin class | Economy, Premium Economy, Business, First |
| Search submission | Clicks SEARCH and waits for navigation to `/flight/search` |
| URL verification | Asserts itinerary (including two-leg multi-city `itinerary` values), trip type, passenger breakdown, cabin class and domestic flag in the query string |
| Validation / negative tests | Same origin/destination inline error, unknown city shows no autosuggest rows, disabled past/return-before-departure dates, infant > adult error |
| Results → fare → booking | Clearly-labelled local demo fixture pages served at the real `/flight/search` and `/flight/booking` URLs; the test stops on the traveller-details page and never enters payment details |
| Offline fixture regression | Headless `-Pfixture` suite directly loads intercepted `/flight/search?...` / `/flight/booking?...` fixture pages; verifies query parsing variants, multi-city legs, fare-panel toggling, booking summary arithmetic and disabled traveller fields |
| Accessibility audit | axe-core WCAG A/AA checks on the labelled results and booking fixtures: landmark/heading/button/label names, document title/lang and colour contrast; fixture muted-text colour was darkened to `#526174` to pass |
| Cross-browser | `-Dbrowser=edge` runs the offline fixture suite in headless Microsoft Edge; CI runs the fixture suite on Chrome and Edge |

## Test Scenarios

### Live scenarios (visible Chrome)

| Test | Group(s) | Data | What it verifies |
| --- | --- | --- | --- |
| `FlightSearchTest.testSwapCities` | `live`, `smoke` | Delhi → Mumbai | Swap control exchanges origin and destination values |
| `FlightSearchTest.testOneWayFlightSearch` | `live`, `smoke`, `regression` | Delhi → Mumbai (Economy, 1 adult), Bengaluru → Delhi (Economy, 1 adult) | One-way search URL contains the expected `itinerary=DEL-BOM-dd/MM/yyyy`, `tripType=O`, `paxType=A-1_C-0_I-0`, `cabinClass=E`, `intl=false`; results fixture renders 4 sample flight cards |
| `FlightSearchTest.testRoundTripFlightSearchWithTravellersAndBusinessClass` | `live`, `regression` | Delhi ⇄ Mumbai round trip, 2 adults + 1 child, Business | Travellers summary shows 3 travellers, cabin summary shows Business Class, URL contains `itinerary=DEL-BOM-…_BOM-DEL-…`, `tripType=R`, `paxType=A-2_C-1_I-0`, `cabinClass=B` |
| `FlightSearchTest.testMultiCityFlightSearch` | `live`, `smoke`, `regression` | Delhi → Bengaluru → Goa multi-city (`flightSearchData.json` → `multiCitySearches`), 1 adult, Economy | Adds a third leg and removes it again, fills the second leg destination (`Goa`/`GOI`), picks both leg dates, asserts `itinerary=DEL-BLR-…_BLR-GOI-…`, `tripType=M`, `paxType=A-1_C-0_I-0`, `cabinClass=E`, `intl=false` |
| `FlightValidationTest.testSameOriginAndDestinationShowsError` | `live`, `negative`, `regression` | From = To = Delhi | SEARCH is blocked with MakeMyTrip's inline error `From & To airports cannot be the same`; URL stays on `/flights` |
| `FlightValidationTest.testUnknownCityShowsNoSuggestions` | `live`, `negative`, `regression` | Origin query `Zzzzq` | No autosuggest rows are shown and the origin stays unchanged (`Delhi`) |
| `FlightValidationTest.testCalendarDisablesPastAndPreDepartureDates` | `live`, `negative`, `regression` | Round trip, departure `today + 12` days | Yesterday is disabled in the departure calendar; after selecting departure, the return calendar disables dates before departure and enables dates after it |
| `FlightValidationTest.testInfantsCannotExceedAdults` | `live`, `negative`, `regression` | 1 adult, 2 infants | Travellers panel shows `Number of infants cannot be more than adults` |
| `FlightBookingTest.testFlightSearchToBookingPage` | `live`, `e2e`, `regression` | Delhi → Mumbai one way (guided demo profile) | Live search → results fixture → View Fares → Book Now → traveller-details fixture; stops before payment. If the fixture is disabled and MakeMyTrip serves its `200-OK` placeholder, the test skips with an explicit reason and screenshot |

### Offline fixture regression scenarios (`-Pfixture`, headless)

These tests install the `NetworkInterceptor` fixture and navigate directly to `/flight/search?...` or via the fixture's own Book Now link to `/flight/booking?...`. They never load the live landing page, so they are deterministic and safe for CI.

| Test | Group(s) | What it verifies |
| --- | --- | --- |
| `FixtureFlowTest.testResultsFixtureRendersSearchSummary` | `fixture`, `smoke` | `DEMO FIXTURE` banner, real `/flight/search` URL preserved, route/date/trip type/cabin/pax parsed from the query string, 4 sample cards and 4 VIEW FARES buttons |
| `FixtureFlowTest.testResultsFixtureRendersMultiCityLegs` | `fixture`, `regression` | Two-leg multi-city itinerary renders `Legs:` with both legs and the correct traveller/cabin pill |
| `FixtureFlowTest.testResultsFixtureParsesQueryVariants` | `fixture`, `regression` | Data-driven round-trip (First Class, 3 adults, return leg) and one-way (Premium Economy, 2 adults + 2 children + 1 infant) query parsing |
| `FixtureFlowTest.testFarePanelToggleKeepsOnlyOnePanelOpen` | `fixture`, `regression` | VIEW FARES / HIDE FARES toggling; opening a second flight collapses the first; two fare options per flight |
| `FixtureFlowTest.testBookingFixtureCarriesFareSummaryAndBlocksSubmission` | `fixture`, `regression` | Book Now carries `fare`, `price` and `airline` into `/flight/booking`; summary shows route, date, pax, cabin, airline, fare type, base fare, taxes and total (₹5,699 + ₹798 = ₹6,497); all traveller inputs/buttons are disabled and the page states automation stops before payment |
| `AccessibilityTest.testResultsFixtureHasNoAccessibilityViolations` | `fixture`, `accessibility` | axe-core 4.10.3 audit of the results fixture: 16 WCAG A/AA rules pass, 0 violations |
| `AccessibilityTest.testBookingFixtureHasNoAccessibilityViolations` | `fixture`, `accessibility` | axe-core audit of the booking fixture (traveller details): 17 WCAG A/AA rules pass, 0 violations (2 items flagged for manual review by axe) |

### Groups and profiles

| Command | What runs | Browser |
| --- | --- | --- |
| `.\mvnw.cmd test` | All live tests: search, validation and booking | visible Chrome |
| `.\mvnw.cmd test -Pdemo` | Guided booking demo only | visible Chrome |
| `.\mvnw.cmd test -Psmoke` | Live `smoke` group: swap, one-way, multi-city | visible Chrome |
| `.\mvnw.cmd test -Pnegative` | Live `negative` group: the 4 validation tests | visible Chrome |
| `.\mvnw.cmd test -Pfixture` | Offline fixture regression + accessibility suite (8 tests) | headless Chrome |
| `.\mvnw.cmd test -Pfixture -Dbrowser=edge` | Same suite in a second browser engine | headless Edge |
| `.\mvnw.cmd test -Pfixture -Dgroups=accessibility` | Only the axe-core fixture audits | headless Chrome |
| `.\mvnw.cmd test -Dgroups=fixture` | Same group selection via TestNG `-Dgroups` (with the fixture suite) | visible unless headless set |

GitHub Actions workflow `.github/workflows/fixture-ci.yml` runs `./mvnw -B test -Pfixture -Dheadless=true -Dbrowser=<chrome|edge>` in a matrix on push/PR and uploads the Extent report, screenshots and Surefire reports per browser as `fixture-test-report-chrome` / `fixture-test-report-edge`.

Example search URLs produced by passing runs:

```text
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026&tripType=O&paxType=A-1_C-0_I-0&intl=false&cabinClass=E&lang=eng
https://www.makemytrip.com/flight/search?itinerary=DEL-BOM-31/12/2026_BOM-DEL-05/01/2027&tripType=R&paxType=A-2_C-1_I-0&intl=false&cabinClass=B&lang=eng
https://www.makemytrip.com/flight/search?itinerary=DEL-BLR-30/12/2026_BLR-GOI-04/01/2027&tripType=M&paxType=A-1_C-0_I-0&intl=false&cabinClass=E&lang=eng
```

Dates are calculated from the day the tests run (`+8`/`+10`/`+12`/`+13` days etc.), so the dates in the URL change over time.

## Live-Site Limitation (Important)

- Submitting the search correctly navigates to `https://www.makemytrip.com/flight/search?...`.
- MakeMyTrip (fronted by Akamai Bot Manager) then returns a tiny placeholder page whose body is just `200-OK` instead of the results page to automated browsers. This is an anti-bot response, not a broken locator or a bug in the search flow.
- **The project does not try to bypass bot protection.** Instead, `fixture/DemoSiteFixture` uses Selenium's `NetworkInterceptor` to intercept only the document request for `/flight/search` and `/flight/booking` and return a clearly-labelled local demo results page or traveller-details page. The real MakeMyTrip `/flight/search?...` URL stays in the address bar, and every fixture page shows a yellow **DEMO FIXTURE** banner. Sample airlines and prices are not real MakeMyTrip data.
- The results/fare locators in `FlightResultsPage` were designed and are tested against that labelled fixture DOM.
- The offline regression suite (`-Pfixture`) goes one step further: it installs the same interceptor and navigates directly to `/flight/search?...` / `/flight/booking?...`, so it runs entirely against the labelled local fixture pages (headless in CI) without making any live request. The live landing-page and validation tests remain separate in `testng.xml`.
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
| `browser` | `chrome` | Browser engine: `chrome` or `edge` (Edge is exercised by the offline fixture/accessibility suite) |
| `baseUrl` | `https://www.makemytrip.com/flights/` | Live landing page opened by `FlightsHomePage.open()` |
| `headless` | `false` | Headless Chrome/Edge (use only for the fixture suite; live MakeMyTrip does not render its widget headless) |
| `explicitWaitSeconds` | `25` | Explicit wait timeout for elements/URLs |
| `pageLoadTimeoutSeconds` | `60` | Page load timeout |
| `demoMode` | `true` | Adds short pauses and orange element highlighting in a visible browser |
| `highlightElements` | `true` | Outlines each element in orange before interacting with it |
| `actionPauseMillis` | `450` | Pause after each highlighted action |
| `holdOnSkipSeconds` | `5` | Keeps the browser open briefly on a skipped test so the reason is visible |
| `localResultsFixture` | `true` | Serves the labelled local demo results/booking pages on blocked routes |

**Configuration precedence:** JVM system properties (`-Dkey=value`) override `src/main/resources/config.properties`. Command-line overrides apply to `browser`, `baseUrl`, `headless`, `explicitWaitSeconds`, `pageLoadTimeoutSeconds`, `demoMode`, `highlightElements`, `actionPauseMillis`, `holdOnSkipSeconds` and `localResultsFixture`. Example fast run without highlights or pauses:

```powershell
.\mvnw.cmd test -DdemoMode=false
# or run the offline fixture suite in headless Edge:
.\mvnw.cmd test -Pfixture -Dbrowser=edge
```

The console prints numbered `[STEP]`, `[RESULT]`, `[PASS]` lines and `[SCREENSHOT]` paths for each scenario, so the flow is easy to follow in an interview demo.

## About Login

**This MakeMyTrip project does not log in and does not need a MakeMyTrip account.** It searches as a guest; the landing page's login/promo popup is simply closed (`FlightsHomePage.closeLoginModalIfPresent()`).

Login automation lives in the companion project **`selenium-testng-pom-framework`** (Automation Exercise practice site):

- Credentials come from `src/test/resources/loginData.local.json` (git-ignored and never committed) or from the `TEST_EMAIL` / `TEST_PASSWORD` environment variables.
- `LoginPage` enters the credentials and submits; `LoginTest` verifies the logged-in state.

## How the Flow Works

See [FLOW.md](FLOW.md) for a step-by-step flow diagram, the real-versus-fixture table, sample narrated console output, class map, and a short interview explanation.

For interview preparation, see [INTERVIEW_QA.md](INTERVIEW_QA.md) — a 48-question Q&A report covering the framework, live-vs-fixture approach, Selenium/TestNG details, validation, accessibility, cross-browser CI, limitations and improvement ideas.

## Project Structure

```
pom.xml                              Maven build + `demo`, `fixture`, `smoke`, `negative` profiles
mvnw / mvnw.cmd                      Maven Wrapper (no global Maven required)
FLOW.md                              End-to-end flow, live-vs-fixture and build documentation
INTERVIEW_QA.md                      Interview preparation report with 48 project Q&As
.github/workflows/fixture-ci.yml     GitHub Actions: headless fixture suite + report artifacts
src/main/java
├── exceptions/                      SiteBlockedException (anti-bot placeholder detection)
├── fixture/                         DemoSiteFixture (serves labelled local results/booking pages)
├── pages/                           FlightsHomePage, FlightResultsPage, BookingPage, TripType, CabinClass
└── utils/                           DriverFactory, ElementUtils, ConfigReader, ExtentManager, Demo
src/main/resources
├── config.properties                baseUrl, browser, headless, timeouts, demo settings
└── fixture/                         flight-results.html, flight-booking.html (labelled demo pages)
src/test/java
├── dataproviders/                   FlightDataProvider (one-way, round-trip, multi-city JSON scenarios)
├── listeners/                       TestListener (banners, screenshots, Extent report), RetryAnalyzer
└── tests/                           BaseTest, FlightSearchTest, FlightValidationTest,
                                     FlightBookingTest, FixtureFlowTest, AccessibilityTest
src/test/resources
├── flightSearchData.json            One-way, round-trip and multi-city search data
├── axe.min.js                       Vendored axe-core 4.10.3 for offline accessibility audits
├── simplelogger.properties          SLF4J simple logger config (warn level, keeps logs clean)
├── testng.xml                       Full live TestNG suite (search + validation + booking)
├── testng-demo.xml                  Guided demo suite (FlightBookingTest only)
└── testng-fixture.xml               Offline fixture regression + accessibility suite
```

The DriverFactory selects Chrome or Edge via `browser` (`-Dbrowser=edge`); Selenium Manager resolves the matching driver automatically.

## Prerequisites

- JDK 17 or newer
- Google Chrome (default); Microsoft Edge is optional for the `-Dbrowser=edge` fixture cross-browser run
- Internet access for the live scenarios (the landing page, search form and generated URL are live)
- No internet or MakeMyTrip access is needed for the offline fixture suite (`-Pfixture`); axe-core is vendored locally
- No global Maven installation required – use `mvnw.cmd` (Windows) or `./mvnw` (macOS/Linux)

## Reports and Screenshots

After a run:

- **Extent Report:** `test-output/ExtentReport.html` (self-contained; screenshots are base64-embedded)
- **Surefire report:** `target/surefire-reports/TestSuite.txt` and `TEST-TestSuite.xml`
- **Milestone/failure screenshots:** `screenshots/`
- **CI artifacts:** the `Fixture Regression CI` workflow runs the fixture/accessibility suite on Chrome and Edge and uploads per-browser Extent reports, screenshots and Surefire reports as `fixture-test-report-chrome` / `fixture-test-report-edge`

## Design Notes

- **Thread-safe driver:** `DriverFactory` uses `ThreadLocal<WebDriver>` and supports Chrome plus Edge via `browser`/`-Dbrowser=edge`.
- **Resilient interactions:** `ElementUtils` combines explicit waits, scroll-into-view, a click retry loop for carousel/ad overlays, and a JS-click fallback.
- **Dynamic locators:** City selection waits for an autosuggest suggestion matching the city/airport code, retries once if the field still shows a different city, and re-locates rows because the list re-renders. Multi-city helpers handle MakeMyTrip's hidden carousel clone by only interacting with displayed controls.
- **Narrated demo:** `Demo` highlights elements in orange; `ExtentManager` numbers steps and embeds screenshots; `TestListener` prints test banners, per-test results, and the final summary.
- **TestNG groups/profiles:** tests carry `live`, `smoke`, `regression`, `negative`, `e2e`, `fixture` and `accessibility` groups; Maven profiles (`demo`, `fixture`, `smoke`, `negative`) select suites or groups.
- **Offline regression suite:** `FixtureFlowTest` uses the same `DemoSiteFixture` interceptor but navigates directly to `/flight/search?...`, making the fixture assertions fast, headless and CI-safe.
- **Accessibility audits:** `AccessibilityTest` injects vendored axe-core 4.10.3 and runs WCAG 2.0/2.1 A/AA rules on the results and traveller-details fixtures; it caught muted text below AA contrast, which was darkened to `#526174` in both fixture pages.
- **Clean logging:** `slf4j-simple` is a test-scope binding (warn level via `simplelogger.properties`), removing the SLF4J `StaticLoggerBinder` warning while keeping console output focused on test narration.
- **Retry policy:** `RetryAnalyzer` retries a transient UI timeout once, but never retries deliberate skips or assertion failures.
- **Screenshots on skip/failure:** `TestListener` captures the browser state and attaches it to the Extent report.
- **Configuration overrides:** system properties take precedence over `config.properties` — `-Dbrowser=edge`, `-DbaseUrl=...`, `-Dheadless=true`, `-DexplicitWaitSeconds=30`, `-DpageLoadTimeoutSeconds=90`, `-DdemoMode=false`, `-DlocalResultsFixture=false`, `-DreportPath=...`.

## Notes

- MakeMyTrip is a live commercial site; DOM structure and class names can change over time.
- The results/booking pages shown during runs are local demo fixtures with sample data and a visible DEMO FIXTURE banner; only the landing page, search form interactions, validation messages and generated `/flight/search` URL are live MakeMyTrip.
- Validation messages and multi-city behaviour were verified against the live site in December 2026; if MakeMyTrip changes its wording or form structure, update the assertions in `FlightValidationTest` / `FlightSearchTest`.
- The offline fixture suite has been run in Chrome and Microsoft Edge (headless). The live landing-page tests are designed for visible Chrome, because that is the browser profile used during development.
- This project is intended for educational/portfolio use. Respect MakeMyTrip's terms of service and do not use it to make real bookings or scrape data at scale.
