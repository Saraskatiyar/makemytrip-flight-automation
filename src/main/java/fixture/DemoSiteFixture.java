package fixture;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.devtools.NetworkInterceptor;
import org.openqa.selenium.remote.http.Contents;
import org.openqa.selenium.remote.http.HttpHandler;
import org.openqa.selenium.remote.http.HttpMethod;
import org.openqa.selenium.remote.http.HttpResponse;

import utils.ConfigReader;

/**
 * Serves clearly-labelled local demo pages for routes that MakeMyTrip blocks
 * for automated browsers (Akamai returns a bare "200-OK" placeholder on
 * /flight/search).
 *
 * <p>Selenium's built-in {@link NetworkInterceptor} intercepts only the
 * document request for /flight/search and /flight/booking, while the real
 * MakeMyTrip landing page, search form and resulting query-string URL remain
 * live. Each local page carries a visible "DEMO FIXTURE" banner so it is never
 * confused with real MakeMyTrip results. No bot protection is bypassed; the
 * blocked response is simply replaced with sample pages so the rest of the
 * Page Object flow (results -> fares -> traveller details) can be demonstrated
 * and tested deterministically.</p>
 *
 * <p>Disable with {@code -DlocalResultsFixture=false} to let the real site
 * respond (the booking test then detects the anti-bot placeholder and skips).</p>
 */
public final class DemoSiteFixture {

	private static final String RESULTS_HTML = load("fixture/flight-results.html");
	private static final String BOOKING_HTML = load("fixture/flight-booking.html");

	private DemoSiteFixture() {
	}

	public static boolean isEnabled() {
		ConfigReader config = new ConfigReader();
		return Boolean.parseBoolean(config.getPropertyWithOverride("localResultsFixture", "true"));
	}

	public static NetworkInterceptor install(WebDriver driver) {
		HttpHandler handler = request -> {
			if (!HttpMethod.GET.equals(request.getMethod())) {
				return NetworkInterceptor.PROCEED_WITH_REQUEST;
			}
			String path = pathOf(request.getUri());
			if (path.endsWith("/flight/search")) {
				System.out.println("  [FIXTURE] Serving local demo results page for " + path
						+ " (live MakeMyTrip blocks automated browsers on this route)");
				return html(RESULTS_HTML);
			}
			if (path.endsWith("/flight/booking") || path.endsWith("/flight/review")) {
				System.out.println("  [FIXTURE] Serving local demo traveller-details page for " + path);
				return html(BOOKING_HTML);
			}
			return NetworkInterceptor.PROCEED_WITH_REQUEST;
		};
		return new NetworkInterceptor(driver, handler);
	}

	private static String pathOf(String uri) {
		int query = uri.indexOf('?');
		return query >= 0 ? uri.substring(0, query) : uri;
	}

	private static HttpResponse html(String body) {
		HttpResponse response = new HttpResponse();
		response.setStatus(200);
		response.addHeader("Content-Type", "text/html; charset=utf-8");
		response.setContent(Contents.utf8String(body));
		return response;
	}

	private static String load(String resource) {
		try (InputStream input = DemoSiteFixture.class.getClassLoader().getResourceAsStream(resource)) {
			if (input == null) {
				throw new IllegalStateException("Fixture resource not found on classpath: " + resource);
			}
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read fixture resource: " + resource, e);
		}
	}
}
