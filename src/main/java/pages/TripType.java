package pages;

public enum TripType {
	ONE_WAY("oneWayTrip", "O"),
	ROUND_TRIP("roundTrip", "R"),
	MULTI_CITY("mulitiCityTrip", "M");

	private final String dataCy;
	private final String urlCode;

	TripType(String dataCy, String urlCode) {
		this.dataCy = dataCy;
		this.urlCode = urlCode;
	}

	public String getDataCy() {
		return dataCy;
	}

	public String getUrlCode() {
		return urlCode;
	}
}
