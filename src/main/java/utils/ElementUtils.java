package utils;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class ElementUtils {

	private final WebDriver driver;
	private final WebDriverWait wait;

	public ElementUtils(WebDriver driver) {
		this.driver = driver;
		ConfigReader config = new ConfigReader();
		this.wait = new WebDriverWait(driver,
				Duration.ofSeconds(config.getIntProperty("explicitWaitSeconds", 25)));
	}

	public WebDriverWait getWait() {
		return wait;
	}

	public WebElement waitForVisible(By locator) {
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	public WebElement waitForVisible(WebElement element) {
		return wait.until(ExpectedConditions.visibilityOf(element));
	}

	public WebElement waitForClickable(By locator) {
		return wait.until(ExpectedConditions.elementToBeClickable(locator));
	}

	public WebElement waitForClickable(WebElement element) {
		return wait.until(ExpectedConditions.elementToBeClickable(element));
	}

	public void waitForUrlContains(String value) {
		wait.until(ExpectedConditions.urlContains(value));
	}

	public WebElement waitForPresence(By locator) {
		return wait.until(ExpectedConditions.presenceOfElementLocated(locator));
	}

	public void waitForInvisibility(By locator) {
		wait.until(ExpectedConditions.invisibilityOfElementLocated(locator));
	}

	/**
	 * Clicks an element with a small retry loop to absorb transient overlays
	 * (carousel animations, ads, sticky headers) and falls back to a JS click.
	 */
	public void click(WebElement element) {
		RuntimeException lastError = null;
		for (int attempt = 1; attempt <= 3; attempt++) {
			try {
				waitForClickable(element);
				scrollIntoView(element);
				Demo.highlight(driver, element);
				Demo.pause();
				element.click();
				return;
			} catch (RuntimeException e) {
				lastError = e;
				sleep(600);
			}
		}
		try {
			jsClick(element);
		} catch (RuntimeException jsError) {
			throw lastError != null ? lastError : jsError;
		}
	}

	public void click(By locator) {
		click(waitForPresence(locator));
	}

	public void jsClick(WebElement element) {
		((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
	}

	public void type(WebElement element, String value) {
		waitForVisible(element);
		Demo.highlight(driver, element);
		Demo.pause();
		element.clear();
		element.sendKeys(value);
	}

	public String getText(WebElement element) {
		waitForVisible(element);
		return element.getText().trim();
	}

	public boolean isDisplayed(By locator) {
		try {
			return driver.findElement(locator).isDisplayed();
		} catch (RuntimeException e) {
			return false;
		}
	}

	public boolean isDisplayed(WebElement element) {
		try {
			return element.isDisplayed();
		} catch (RuntimeException e) {
			return false;
		}
	}

	public void scrollIntoView(WebElement element) {
		try {
			((JavascriptExecutor) driver).executeScript(
					"arguments[0].scrollIntoView({block:'center', inline:'nearest'});", element);
		} catch (RuntimeException ignored) {
			// Element may have been re-rendered; the click retry will handle it.
		}
	}

	public void scrollToTop() {
		((JavascriptExecutor) driver).executeScript("window.scrollTo(0, 0);");
	}

	public void waitForPageLoad() {
		wait.until(webDriver -> "complete".equals(
				((JavascriptExecutor) webDriver).executeScript("return document.readyState")));
	}

	public void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
