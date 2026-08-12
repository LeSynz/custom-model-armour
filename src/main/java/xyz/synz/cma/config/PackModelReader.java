package xyz.synz.cma.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import xyz.synz.cma.CustomModelArmour;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads the hat values straight out of the pack, so the pack stays the only place they're listed.
 *
 * Walks the range_dispatch entries in {@code assets/<namespace>/items/<path>.json}. An entry only
 * counts as a hat if its model differs from the fallback - range_dispatch matches "this number or
 * higher", so each block ends with a terminator pointing back at the vanilla model, and those
 * aren't hats.
 */
public final class PackModelReader {
	private static final Gson GSON = new Gson();

	private PackModelReader() {
	}

	/** @return the item's hat values, or null if the definition is missing or not understood. */
	public static @Nullable Set<Integer> readThresholds(final Path packPath, final Identifier itemId) {
		String entryPath = "assets/" + itemId.getNamespace() + "/items/" + itemId.getPath() + ".json";

		try {
			JsonObject root = readJson(packPath, entryPath);
			if (root == null) {
				CustomModelArmour.LOGGER.warn("No item definition at {} in {}", entryPath, packPath);
				return null;
			}
			return parseThresholds(root, entryPath);
		} catch (IOException e) {
			CustomModelArmour.LOGGER.error("Failed to read {} from {}", entryPath, packPath, e);
			return null;
		} catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) {
			CustomModelArmour.LOGGER.error("Malformed item definition {} in {}", entryPath, packPath, e);
			return null;
		}
	}

	/** Handles both a zipped pack and an unpacked folder. */
	private static @Nullable JsonObject readJson(final Path packPath, final String entryPath) throws IOException {
		if (Files.isDirectory(packPath)) {
			Path file = packPath.resolve(entryPath);
			if (!Files.isRegularFile(file)) {
				return null;
			}
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				return GSON.fromJson(reader, JsonObject.class);
			}
		}

		try (ZipFile zip = new ZipFile(packPath.toFile())) {
			ZipEntry entry = zip.getEntry(entryPath);
			if (entry == null) {
				return null;
			}
			try (InputStream in = zip.getInputStream(entry);
				 Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return GSON.fromJson(reader, JsonObject.class);
			}
		}
	}

	private static @Nullable Set<Integer> parseThresholds(final JsonObject root, final String entryPath) {
		JsonObject model = root.getAsJsonObject("model");
		if (model == null) {
			CustomModelArmour.LOGGER.warn("{} has no 'model' block", entryPath);
			return null;
		}

		if (!isType(model, "range_dispatch")) {
			CustomModelArmour.LOGGER.warn("{} is not a range_dispatch definition, skipping", entryPath);
			return null;
		}

		if (!"custom_model_data".equals(stripNamespace(asString(model.get("property"))))) {
			CustomModelArmour.LOGGER.warn("{} dispatches on '{}', not custom_model_data", entryPath, asString(model.get("property")));
			return null;
		}

		// No index means floats[0], which is what actually gets written to items.
		JsonElement index = model.get("index");
		if (index != null && index.getAsInt() != 0) {
			CustomModelArmour.LOGGER.warn("{} reads custom_model_data index {}, only index 0 is supported", entryPath, index.getAsInt());
			return null;
		}

		String fallback = modelIdOf(model.getAsJsonObject("fallback"));

		Set<Integer> thresholds = new LinkedHashSet<>();
		JsonElement entries = model.get("entries");
		if (entries == null) {
			return thresholds;
		}

		for (JsonElement element : entries.getAsJsonArray()) {
			JsonObject entry = element.getAsJsonObject();
			JsonElement threshold = entry.get("threshold");
			if (threshold == null) {
				continue;
			}

			// Nested models have no single id to compare, so assume they're real hats.
			String entryModel = modelIdOf(entry.getAsJsonObject("model"));
			if (entryModel != null && entryModel.equals(fallback)) {
				continue;
			}

			thresholds.add(Math.round(threshold.getAsFloat()));
		}

		return thresholds;
	}

	private static @Nullable String modelIdOf(final @Nullable JsonObject holder) {
		if (holder == null || !isType(holder, "model")) {
			return null;
		}
		return asString(holder.get("model"));
	}

	private static boolean isType(final JsonObject object, final String expected) {
		String type = stripNamespace(asString(object.get("type")));
		return expected.equals(type);
	}

	private static @Nullable String stripNamespace(final @Nullable String value) {
		if (value == null) {
			return null;
		}
		int colon = value.indexOf(':');
		return colon < 0 ? value : value.substring(colon + 1);
	}

	private static @Nullable String asString(final @Nullable JsonElement element) {
		return element == null || element.isJsonNull() ? null : element.getAsString();
	}
}
