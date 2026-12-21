package utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ConfigReader {
	private final Properties properties = new Properties();

	public ConfigReader() {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream("config.properties")) {
			if (input == null) {
				throw new IllegalStateException("config.properties not found on classpath");
			}
			properties.load(input);
		} catch (IOException e) {
			throw new IllegalStateException("Failed to load config.properties", e);
		}
	}

	public String getProperty(String key) {
		return properties.getProperty(key);
	}

	public String getProperty(String key, String defaultValue) {
		return properties.getProperty(key, defaultValue);
	}

	/**
	 * System properties (e.g. -Dheadless=true) take precedence over config.properties.
	 */
	public String getPropertyWithOverride(String key, String defaultValue) {
		return System.getProperty(key, getProperty(key, defaultValue));
	}

	public int getIntProperty(String key, int defaultValue) {
		String value = getPropertyWithOverride(key, String.valueOf(defaultValue));
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}
}
