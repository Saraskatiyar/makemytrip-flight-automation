package pages;

public enum CabinClass {
	ECONOMY(0, "Economy/Premium Economy", "Economy/ Premium Economy", "E"),
	PREMIUM_ECONOMY(1, "Premium Economy", "Premium Economy", "PE"),
	BUSINESS(2, "Business Class", "Business Class", "B"),
	FIRST(3, "First Class", "First Class", "F");

	private final int cardIndex;
	private final String label;
	private final String summaryText;
	private final String urlCode;

	CabinClass(int cardIndex, String label, String summaryText, String urlCode) {
		this.cardIndex = cardIndex;
		this.label = label;
		this.summaryText = summaryText;
		this.urlCode = urlCode;
	}

	public int getCardIndex() {
		return cardIndex;
	}

	public String getLabel() {
		return label;
	}

	public String getSummaryText() {
		return summaryText;
	}

	public String getUrlCode() {
		return urlCode;
	}
}
