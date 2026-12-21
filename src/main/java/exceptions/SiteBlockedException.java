package exceptions;

/**
 * Thrown when MakeMyTrip answers an automated browser with its anti-bot
 * placeholder page (a 6-byte "200-OK" body served by Akamai) instead of the
 * real flight results or booking page.
 */
public class SiteBlockedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SiteBlockedException(String message) {
		super(message);
	}
}
