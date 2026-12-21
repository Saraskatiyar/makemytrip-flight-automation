package utils;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

public class DriverFactory {

	private static final ThreadLocal<WebDriver> driver = new ThreadLocal<>();

	public static void initDriver() {
		ConfigReader config = new ConfigReader();
		String browser = config.getProperty("browser", "chrome");

		if (!browser.equalsIgnoreCase("chrome")) {
			throw new IllegalArgumentException("Unsupported browser: " + browser + ". This framework supports Chrome.");
		}

		ChromeOptions options = new ChromeOptions();
		options.addArguments("--remote-allow-origins=*");
		options.addArguments("--window-size=1440,1100");
		options.addArguments("--disable-notifications");
		options.addArguments("--disable-blink-features=AutomationControlled");
		options.setExperimentalOption("excludeSwitches", List.of("enable-automation"));

		boolean headless = Boolean.parseBoolean(config.getPropertyWithOverride("headless", "false"));
		if (headless) {
			options.addArguments("--headless=new");
			options.addArguments("--disable-gpu");
			options.addArguments("--no-sandbox");
		}

		WebDriver webDriver = new ChromeDriver(options);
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
