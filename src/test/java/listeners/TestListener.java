package listeners;

import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;

import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;

import utils.Demo;
import utils.DriverFactory;
import utils.ExtentManager;

/**
 * Prints a readable story of each test to the console and records it in the
 * Extent report, together with screenshots on failure and skip.
 */
public class TestListener implements ITestListener {

	private static final AtomicInteger TEST_NUMBER = new AtomicInteger();

	@Override
	public void onStart(ITestContext context) {
		System.out.println();
		System.out.println("MakeMyTrip Flight Search Automation - suite: " + context.getName());
		System.out.println("Demo mode: " + (Demo.isEnabled()
				? "ON (visible Chrome, elements outlined in orange before each action, short pauses)"
				: "OFF (fast run - use visible Chrome without -DdemoMode=false to see highlights)"));
	}

	@Override
	public void onTestStart(ITestResult result) {
		String name = buildTestName(result);
		String description = result.getMethod().getDescription();
		int number = TEST_NUMBER.incrementAndGet();
		System.out.println();
		System.out.println("================================================================================");
		System.out.println("  TEST " + number + ": " + name);
		if (description != null && !description.isBlank()) {
			System.out.println("  Goal  : " + description);
		}
		System.out.println("  What happens next: Chrome opens, fills the search form step by step, then checks the result.");
		System.out.println("================================================================================");
		ExtentManager.startTest(name, description);
	}

	@Override
	public void onTestSuccess(ITestResult result) {
		ExtentTest test = ExtentManager.getTest();
		if (test != null) {
			test.log(Status.PASS, "Test passed");
		}
		System.out.println("  >>> RESULT: PASSED - " + buildTestName(result));
		ExtentManager.clearTest();
	}

	@Override
	public void onTestFailure(ITestResult result) {
		String name = buildTestName(result);
		Throwable failure = result.getThrowable();
		String reason = failure != null && failure.getMessage() != null ? failure.getMessage() : "Unknown error";
		System.out.println("  >>> RESULT: FAILED - " + name);
		System.out.println("  Reason: " + reason);
		ExtentTest test = ExtentManager.getTest();
		if (test != null) {
			test.log(Status.FAIL, "Test failed: " + reason);
		}
		ExtentManager.attachScreenshot(DriverFactory.getDriver(), "Failure screenshot");
		ExtentManager.clearTest();
	}

	@Override
	public void onTestSkipped(ITestResult result) {
		String name = buildTestName(result);
		Throwable reasonThrowable = result.getThrowable();
		String reason = reasonThrowable != null && reasonThrowable.getMessage() != null
				? reasonThrowable.getMessage()
				: "No reason provided";
		System.out.println("  >>> RESULT: SKIPPED - " + name);
		System.out.println("  Reason: " + reason);
		ExtentTest test = ExtentManager.getTest();
		if (test != null) {
			test.log(Status.SKIP, "Test skipped: " + reason);
		}
		ExtentManager.attachScreenshot(DriverFactory.getDriver(), "Browser state when the test was skipped");
		if (Demo.isEnabled()) {
			int seconds = Demo.holdOnSkipSeconds();
			if (seconds > 0) {
				System.out.println("  Holding the Chrome window open for " + seconds
						+ "s so you can see the final page (screenshot saved under screenshots/).");
			}
		}
		Demo.holdOnSkip();
		ExtentManager.clearTest();
	}

	@Override
	public void onFinish(ITestContext context) {
		ExtentManager.getInstance().flush();
		ExtentManager.clearTest();
		System.out.println();
		System.out.println("================================================================================");
		System.out.println("  SUMMARY: " + context.getPassedTests().size() + " passed, "
				+ context.getFailedTests().size() + " failed, "
				+ context.getSkippedTests().size() + " skipped");
		System.out.println("  Report : " + ExtentManager.getReportPath());
		System.out.println("  Screens: " + new File(System.getProperty("user.dir"), "screenshots").getAbsolutePath());
		System.out.println("================================================================================");
	}

	private String buildTestName(ITestResult result) {
		StringBuilder name = new StringBuilder(result.getMethod().getMethodName());
		Object[] params = result.getParameters();
		if (params != null && params.length > 0) {
			Object first = params[0];
			if (first instanceof java.util.Map<?, ?> map && map.get("testName") != null) {
				name.append(" - ").append(map.get("testName"));
			} else if (first != null) {
				name.append(" [").append(first).append("]");
			}
		}
		return name.toString();
	}
}
