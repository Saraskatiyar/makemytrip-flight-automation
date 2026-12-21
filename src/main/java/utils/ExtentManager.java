package utils;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;

public class ExtentManager {

	private static ExtentReports extent;

	public static synchronized ExtentReports getInstance() {
		if (extent == null) {
			String reportPath = System.getProperty("reportPath",
					System.getProperty("user.dir") + "/test-output/ExtentReport.html");
			ExtentSparkReporter reporter = new ExtentSparkReporter(reportPath);
			reporter.config().setReportName("MakeMyTrip Flight Search Automation");
			reporter.config().setDocumentTitle("Test Results");

			extent = new ExtentReports();
			extent.attachReporter(reporter);
			extent.setSystemInfo("Application", "MakeMyTrip Flights");
			extent.setSystemInfo("Base URL", "https://www.makemytrip.com/flights/");
			extent.setSystemInfo("Automation", "Selenium WebDriver + TestNG + POM");
		}
		return extent;
	}
}
