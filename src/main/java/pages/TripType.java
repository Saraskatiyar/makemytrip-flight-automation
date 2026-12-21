package pages;

public enum TripType {
	ONE_WAY("One Way", "oneWayTrip", "O"),
	ROUND_TRIP("Round Trip", "roundTrip", "R"),
	MULTI_CITY("Multi City", "mulitiCityTrip", "M");

	private final String label;
	private final String dataCy;
	private final String urlCode;

	TripType(String label, String dataCy, String urlCode) {
		this.label = label;
		this.dataCy = dataCy;
		this.urlCode = urlCode;
	}

	public String getLabel() {
		return label;
	}

	public String getDataCy() {
		return dataCy;
	}

	public String getUrlCode() {
		return urlCode;
	}
}
