package utils;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/**
 * Controls how visible and slow the browser run is for live demos.
 *
 * <p>When Chrome is visible and {@code demoMode=true} (the default), the
 * framework briefly outlines each element it is about to interact with and
 * pauses so a viewer can follow what is happening on screen. Set
 * {@code -DdemoMode=false} for a fast run, or {@code -Dheadless=true} (which
 * always disables demo visibility).</p>
 */
public final class Demo {

	private static final ConfigReader CONFIG = new ConfigReader();

	private Demo() {
	}

	public static boolean isEnabled() {
		boolean headless = Boolean.parseBoolean(CONFIG.getPropertyWithOverride("headless", "false"));
		boolean demoMode = Boolean.parseBoolean(CONFIG.getPropertyWithOverride("demoMode", "true"));
		return demoMode && !headless;
	}

	/** Brief pause before a UI action so the viewer can follow along. */
	public static void pause() {
		if (!isEnabled()) {
			return;
		}
		sleep(CONFIG.getIntProperty("actionPauseMillis", 450));
	}

	/** Fixed pause in milliseconds, only when demo mode is active. */
	public static void pause(long millis) {
		if (!isEnabled()) {
			return;
		}
		sleep(millis);
	}

	/** Pause after a skip so the viewer can look at the browser state. */
	public static void holdOnSkip() {
		if (!isEnabled()) {
			return;
		}
		int seconds = CONFIG.getIntProperty("holdOnSkipSeconds", 5);
		if (seconds > 0) {
			sleep(seconds * 1000L);
		}
	}

	public static int holdOnSkipSeconds() {
		return CONFIG.getIntProperty("holdOnSkipSeconds", 5);
	}

	/**
	 * Draws a temporary orange outline around the element and scrolls it into
	 * view. Cosmetic only - failures are ignored.
	 */
	public static void highlight(WebDriver driver, WebElement element) {
		if (!isEnabled()
				|| !Boolean.parseBoolean(CONFIG.getPropertyWithOverride("highlightElements", "true"))) {
			return;
		}
		try {
			((JavascriptExecutor) driver).executeScript(
					"var el = arguments[0];"
							+ "el.scrollIntoView({block: 'center', inline: 'nearest'});"
							+ "var prevOutline = el.style.outline;"
							+ "var prevOffset = el.style.outlineOffset;"
							+ "el.style.outline = '3px solid #ff5722';"
							+ "el.style.outlineOffset = '2px';"
							+ "setTimeout(function() {"
							+ "  el.style.outline = prevOutline;"
							+ "  el.style.outlineOffset = prevOffset;"
							+ "}, 900);",
					element);
		} catch (RuntimeException ignored) {
			// Highlighting is cosmetic only.
		}
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
