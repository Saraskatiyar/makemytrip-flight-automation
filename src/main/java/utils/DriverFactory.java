package utils;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;

public class DriverFactory {

	private static final ThreadLocal<WebDriver> driver = new ThreadLocal<>();

	public static void initDriver() {
		ConfigReader config = new ConfigReader();
		// System property (-Dbrowser=edge) overrides config.properties.
		String browser = config.getPropertyWithOverride("browser", "chrome").trim();
		boolean headless = Boolean.parseBoolean(config.getPropertyWithOverride("headless", "false"));

		WebDriver webDriver;
		if (browser.equalsIgnoreCase("chrome")) {
			ChromeOptions options = new ChromeOptions();
			options.addArguments("--remote-allow-origins=*");
			options.addArguments("--window-size=1440,1100");
			options.addArguments("--disable-notifications");
			options.addArguments("--disable-blink-features=AutomationControlled");
			options.setExperimentalOption("excludeSwitches", List.of("enable-automation"));
			if (headless) {
				options.addArguments("--headless=new", "--disable-gpu", "--no-sandbox");
			}
			webDriver = new ChromeDriver(options);
		} else if (browser.equalsIgnoreCase("edge") || browser.equalsIgnoreCase("msedge")) {
			EdgeOptions options = new EdgeOptions();
			options.addArguments("--remote-allow-origins=*");
			options.addArguments("--window-size=1440,1100");
			options.addArguments("--disable-notifications");
			options.addArguments("--disable-blink-features=AutomationControlled");
			options.setExperimentalOption("excludeSwitches", List.of("enable-automation"));
			if (headless) {
				options.addArguments("--headless=new", "--disable-gpu", "--no-sandbox");
			}
			webDriver = new EdgeDriver(options);
		} else {
			throw new IllegalArgumentException(
					"Unsupported browser: " + browser + ". Supported values: chrome, edge.");
		}

		webDriver.manage().timeouts().pageLoadTimeout(
				Duration.ofSeconds(config.getIntProperty("pageLoadTimeoutSeconds", 60)));
		driver.set(webDriver);
	}

	public static WebDriver getDriver() {
		return driver.get();
	}

	public static void quitDriver() {
		WebDriver current = driver.get();
		if (current != null) {
			try {
				current.quit();
			} finally {
				driver.remove();
			}
		}
	}
}
