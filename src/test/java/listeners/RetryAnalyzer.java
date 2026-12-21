package listeners;

import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;
import org.testng.SkipException;

/**
 * Retries a failed test once to absorb transient widget animations and slow
 * loads on the live MakeMyTrip site. Deliberate skips (for example, when the
 * live site serves its anti-bot placeholder) are never retried.
 */
public class RetryAnalyzer implements IRetryAnalyzer {

	private static final int MAX_RETRY = 1;
	private int retryCount = 0;

	@Override
	public boolean retry(ITestResult result) {
		Throwable failure = result.getThrowable();
		if (failure instanceof SkipException || failure instanceof AssertionError) {
			return false;
		}
		if (retryCount < MAX_RETRY) {
			retryCount++;
			System.out.println("Retrying test '" + result.getMethod().getMethodName() + "' - attempt "
					+ (retryCount + 1));
			return true;
		}
		return false;
	}
}
