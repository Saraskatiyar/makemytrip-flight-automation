package listeners;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;

import utils.DriverFactory;
import utils.ExtentManager;

public class TestListener implements ITestListener {

	private static final ExtentReports extent = ExtentManager.getInstance();
	private static final ThreadLocal<ExtentTest> testThread = new ThreadLocal<>();
	private static final ThreadLocal<String> testNameThread = new ThreadLocal<>();

	@Override
	public void onTestStart(ITestResult result) {
		String name = buildTestName(result);
		System.out.println("onTestStart: " + name);
		ExtentTest test = extent.createTest(name);
		if (result.getMethod().getDescription() != null) {
			test.info(result.getMethod().getDescription());
		}
		testThread.set(test);
		testNameThread.set(name);
	}

	@Override
	public void onTestSuccess(ITestResult result) {
		ExtentTest test = testThread.get();
		if (test != null) {
			test.log(Status.PASS, "Test Passed");
		}
	}

	@Override
	public void onTestFailure(ITestResult result) {
		System.out.println("onTestFailure: " + result.getMethod().getMethodName());
		ExtentTest test = testThread.get();
		if (test == null) {
			return;
		}
		test.log(Status.FAIL, "Test Failed: " + result.getThrowable());
		attachScreenshot(test, result);
	}

	@Override
	public void onTestSkipped(ITestResult result) {
		System.out.println("onTestSkipped: " + buildTestName(result));
		ExtentTest test = testThread.get();
		if (test == null) {
			return;
		}
		Throwable reason = result.getThrowable();
		test.log(Status.SKIP, "Test Skipped: " + (reason != null ? reason.getMessage() : "No reason provided"));
		attachScreenshot(test, result);
	}

	@Override
	public void onFinish(ITestContext context) {
		System.out.println("onFinish: flushing Extent report");
		extent.flush();
	}

	private void attachScreenshot(ExtentTest test, ITestResult result) {
		try {
			WebDriver driver = DriverFactory.getDriver();
			if (driver == null) {
				return;
			}
			File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
			String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
			String folder = System.getProperty("user.dir") + File.separator + "screenshots" + File.separator;
			File screenshotsDir = new File(folder);
			if (!screenshotsDir.exists()) {
				screenshotsDir.mkdirs();
			}
			String safeName = testNameThread.get() != null
					? testNameThread.get().replaceAll("[^a-zA-Z0-9-_]", "_")
					: result.getMethod().getMethodName();
			File destination = new File(folder + safeName + "_" + timestamp + ".png");
			Files.copy(src.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
			test.addScreenCaptureFromPath(destination.getAbsolutePath(), "Failure screenshot");
		} catch (Exception e) {
			test.warning("Could not capture failure screenshot: " + e.getMessage());
		}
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
