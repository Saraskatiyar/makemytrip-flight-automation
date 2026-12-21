package utils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.MediaEntityBuilder;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;

/**
 * Owns the single Extent Reports instance and exposes simple console + report
 * logging helpers, so every test narrates step-by-step what is happening on
 * screen (both in the terminal and in test-output/ExtentReport.html).
 */
public final class ExtentManager {

	private static ExtentReports extent;
	private static String reportPath;
	private static final ThreadLocal<ExtentTest> currentTest = new ThreadLocal<>();
	private static final ThreadLocal<Integer> stepCounter = new ThreadLocal<>();

	private ExtentManager() {
	}

	public static synchronized ExtentReports getInstance() {
		if (extent == null) {
			reportPath = System.getProperty("reportPath",
					System.getProperty("user.dir") + File.separator + "test-output" + File.separator + "ExtentReport.html");
			ExtentSparkReporter reporter = new ExtentSparkReporter(reportPath);
			reporter.config().setReportName("MakeMyTrip Flight Search Automation");
			reporter.config().setDocumentTitle("Test Results");

			extent = new ExtentReports();
			extent.attachReporter(reporter);
			extent.setSystemInfo("Application", "MakeMyTrip Flights (live site)");
			extent.setSystemInfo("Base URL", "https://www.makemytrip.com/flights/");
			extent.setSystemInfo("Automation", "Selenium WebDriver + TestNG + Page Object Model");
			extent.setSystemInfo("Demo mode",
					Demo.isEnabled() ? "ON - visible Chrome, highlighted elements, short pauses" : "OFF - fast run");
		}
		return extent;
	}

	public static String getReportPath() {
		getInstance();
		return reportPath;
	}

	// ===================== TEST LIFECYCLE =====================

	public static void startTest(String name, String description) {
		ExtentTest test = getInstance().createTest(name);
		if (description != null && !description.isBlank()) {
			test.info("Goal: " + description);
		}
		currentTest.set(test);
		stepCounter.set(0);
	}

	public static ExtentTest getTest() {
		return currentTest.get();
	}

	public static void clearTest() {
		currentTest.remove();
		stepCounter.remove();
	}

	public static void flush() {
		getInstance().flush();
	}

	// ===================== STEP / RESULT LOGGING =====================

	/** Logs a numbered UI step to both the console and the Extent report. */
	public static void step(String message) {
		int number = stepCounter.get() == null ? 1 : stepCounter.get() + 1;
		stepCounter.set(number);
		System.out.println("  [STEP " + number + "] " + message);
		ExtentTest test = currentTest.get();
		if (test != null) {
			test.info("STEP " + number + ": " + message);
		}
	}

	/** Logs an important observation/result to the console and Extent report. */
	public static void result(String message) {
		System.out.println("  [RESULT] " + message);
		ExtentTest test = currentTest.get();
		if (test != null) {
			test.info("RESULT: " + message);
		}
	}

	public static void pass(String message) {
		System.out.println("  [PASS] " + message);
		ExtentTest test = currentTest.get();
		if (test != null) {
			test.log(Status.PASS, message);
		}
	}

	public static void warn(String message) {
		System.out.println("  [WARN] " + message);
		ExtentTest test = currentTest.get();
		if (test != null) {
			test.warning(message);
		}
	}

	// ===================== SCREENSHOTS =====================

	/**
	 * Captures the current browser window into screenshots/ and attaches it to
	 * the running Extent test under the given label.
	 */
	public static void attachScreenshot(WebDriver driver, String label) {
		if (driver == null) {
			return;
		}
		try {
			File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
			String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS").format(new Date());
			String folder = System.getProperty("user.dir") + File.separator + "screenshots" + File.separator;
			File screenshotsDir = new File(folder);
			if (!screenshotsDir.exists()) {
				screenshotsDir.mkdirs();
			}
			String safeLabel = label.replaceAll("[^a-zA-Z0-9-_]", "_");
			if (safeLabel.length() > 60) {
				safeLabel = safeLabel.substring(0, 60);
			}
			File destination = new File(folder + safeLabel + "_" + timestamp + ".png");
			Files.copy(src.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
			System.out.println("  [SCREENSHOT] " + label + " -> screenshots/" + destination.getName());

			ExtentTest test = currentTest.get();
			if (test != null) {
				// Embed as base64 so the HTML report is self-contained and shareable.
				String base64 = Base64.getEncoder().encodeToString(Files.readAllBytes(destination.toPath()));
				test.info(label, MediaEntityBuilder.createScreenCaptureFromBase64String(base64, label).build());
			}
		} catch (Exception e) {
			warn("Could not capture screenshot '" + label + "': " + e.getMessage());
		}
	}
}
