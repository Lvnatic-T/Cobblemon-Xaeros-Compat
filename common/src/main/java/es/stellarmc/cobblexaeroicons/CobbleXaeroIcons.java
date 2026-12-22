package es.stellarmc.cobblexaeroicons;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Client entrypoint for CobbleXaeroIcons.
 */
public final class CobbleXaeroIcons {
	/** Mod identifier used for config paths and resource lookups. */
	public static final String MOD_ID = "cobblexaeroicons";

	/** Shared logger for CobbleXaeroIcons. */
	public static final Logger LOGGER = LoggerFactory.getLogger("CobbleXaeroIcons");

	private static final String WIKI_FILE_NAME = "WIKI.md";
	private static final String WIKI_RESOURCE_PATH = "/" + WIKI_FILE_NAME;

	/**
	 * Exports the bundled wiki to the mod config directory,
	 * and starts the optional development runner when enabled.
	 */
	public static void initialize(Path configDir) {
		exportWiki(configDir);
		if (Boolean.getBoolean("cobblexaeroicons.devrun")) {
			try {
				Class.forName("es.stellarmc.cobblexaeroicons.dev.DevRun").getMethod("start").invoke(null);
			} catch (ReflectiveOperationException exception) {
				LOGGER.warn("Dev run not available in this build", exception);
			}
		}
		LOGGER.info("CobbleXaeroIcons ready");
	}

	/**
	 * Copies the bundled {@code WIKI.md} resource into {@code config/cobblexaeroicons/WIKI.md}
	 * so players and resource pack authors can consult it locally.
	 */
	private static void exportWiki(Path configDir) {
		Path modConfigDirectory = configDir.resolve(MOD_ID);
		Path destinationFile = modConfigDirectory.resolve(WIKI_FILE_NAME);
		try (InputStream resourceStream = CobbleXaeroIcons.class.getResourceAsStream(WIKI_RESOURCE_PATH)) {
			if (resourceStream == null) {
				LOGGER.warn("Bundled {} resource was not found", WIKI_FILE_NAME);
				return;
			}
			Files.createDirectories(modConfigDirectory);
			Files.copy(resourceStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			LOGGER.error("Failed to export {} to {}", WIKI_FILE_NAME, destinationFile, exception);
		}
	}
}
