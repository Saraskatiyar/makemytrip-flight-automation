package dataproviders;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import org.testng.annotations.DataProvider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Loads flight search scenarios from src/test/resources/flightSearchData.json.
 */
public class FlightDataProvider {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	@DataProvider(name = "oneWaySearchData")
	public static Object[][] oneWaySearchData() {
		return rowsFor("oneWaySearches");
	}

	@DataProvider(name = "roundTripSearchData")
	public static Object[][] roundTripSearchData() {
		return rowsFor("roundTripSearches");
	}

	@DataProvider(name = "multiCitySearchData")
	public static Object[][] multiCitySearchData() {
		return rowsFor("multiCitySearches");
	}

	private static Object[][] rowsFor(String key) {
		try (InputStream input = FlightDataProvider.class.getClassLoader()
				.getResourceAsStream("flightSearchData.json")) {
			if (input == null) {
				throw new IllegalStateException("flightSearchData.json not found on classpath");
			}
			JsonNode root = MAPPER.readTree(input);
			JsonNode array = root.get(key);
			if (array == null || !array.isArray()) {
				throw new IllegalStateException("Missing array '" + key + "' in flightSearchData.json");
			}
			List<Map<String, Object>> rows = MAPPER.convertValue(array, new TypeReference<List<Map<String, Object>>>() {
			});
			Object[][] data = new Object[rows.size()][1];
			for (int i = 0; i < rows.size(); i++) {
				data[i][0] = rows.get(i);
			}
			return data;
		} catch (IOException e) {
			throw new IllegalStateException("Failed to read flightSearchData.json", e);
		}
	}
}
