package xyz.synz.cma.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import org.jspecify.annotations.Nullable;
import xyz.synz.cma.CustomModelArmour;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the mod is allowed to touch. Values come from the pack itself, so the config only says
 * which items to look at and where the pack is.
 */
public final class CmaConfig {
	private static final String FILE_NAME = "custom-model-armour.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static volatile Map<Item, Set<Integer>> eligible = Map.of();

	private CmaConfig() {
	}

	/** @return a short summary for the log and /cma reload. */
	public static String load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
		Data data = readOrCreate(path);
		return apply(data);
	}

	private static Data readOrCreate(final Path path) {
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				Data data = GSON.fromJson(reader, Data.class);
				return data != null ? data : Data.defaults();
			} catch (IOException e) {
				CustomModelArmour.LOGGER.error("Failed to read {}, falling back to defaults", FILE_NAME, e);
				return Data.defaults();
			}
		}

		Data data = Data.defaults();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			CustomModelArmour.LOGGER.error("Failed to write default {}", FILE_NAME, e);
		}
		return data;
	}

	private static String apply(final Data data) {
		Path packPath = resolvePackPath(data.resourcePack);
		boolean packReadable = packPath != null && Files.exists(packPath);
		if (packPath != null && !packReadable) {
			CustomModelArmour.LOGGER.error("Resource pack not found at {} - no values can be derived from it", packPath);
		}

		Map<Item, Set<Integer>> resolved = new HashMap<>();
		for (String id : data.items) {
			Identifier identifier = Identifier.parse(id);
			Item item = resolveItem(identifier);
			if (item == null) {
				continue;
			}

			Set<Integer> values = new LinkedHashSet<>(data.extraCustomModelData);
			if (packReadable) {
				Set<Integer> fromPack = PackModelReader.readThresholds(packPath, identifier);
				if (fromPack != null) {
					values.addAll(fromPack);
					CustomModelArmour.LOGGER.info("{}: {} value(s) from pack", id, fromPack.size());
				}
			}

			if (values.isEmpty()) {
				CustomModelArmour.LOGGER.warn("{}: no eligible custom_model_data values - worn models will not be upgraded", id);
			}
			resolved.put(item, Set.copyOf(values));
		}

		eligible = Map.copyOf(resolved);

		String summary = "%d item(s), %d total custom_model_data value(s)"
			.formatted(eligible.size(), eligible.values().stream().mapToInt(Set::size).sum());
		CustomModelArmour.LOGGER.info("Loaded config: {}", summary);
		return summary;
	}

	private static @Nullable Path resolvePackPath(final @Nullable String configured) {
		if (configured == null || configured.isBlank()) {
			CustomModelArmour.LOGGER.warn("No 'resourcePack' configured - falling back to extraCustomModelData only");
			return null;
		}

		Path path = Path.of(configured);
		return path.isAbsolute() ? path : FabricLoader.getInstance().getGameDir().resolve(path);
	}

	private static @Nullable Item resolveItem(final Identifier identifier) {
		Item item = BuiltInRegistries.ITEM.getValue(identifier);
		if (item == null || item == Items.AIR) {
			CustomModelArmour.LOGGER.warn("Unknown item '{}' in {}, ignoring", identifier, FILE_NAME);
			return null;
		}
		return item;
	}

	/** True if this is a configured item carrying a value the pack maps to a hat. */
	public static boolean isEligible(final ItemStack stack) {
		Set<Integer> values = eligible.get(stack.getItem());
		if (values == null || values.isEmpty()) {
			return false;
		}

		CustomModelData customModelData = stack.get(DataComponents.CUSTOM_MODEL_DATA);
		if (customModelData == null) {
			return false;
		}

		Float value = customModelData.getFloat(0);
		return value != null && values.contains(Math.round(value));
	}

	private static final class Data {
		/** The pack, as a .zip or a folder. Relative paths are from the server directory. */
		String resourcePack = "resourcepack/server-hats.zip";

		/** Items to upgrade for players who have the pack. */
		List<String> items = List.of("minecraft:netherite_helmet");

		/** Extra values on top of the pack's. Only needed if the pack can't be read. */
		List<Integer> extraCustomModelData = List.of();

		static Data defaults() {
			return new Data();
		}
	}
}
