package com.feed_the_beast.ftbquests.quest.theme;

import com.feed_the_beast.ftblib.lib.io.DataReader;
import com.feed_the_beast.ftblib.lib.util.JsonUtils;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.client.VisualConfig;
import com.feed_the_beast.ftbquests.quest.QuestObjectType;
import com.feed_the_beast.ftbquests.quest.QuestShape;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import com.feed_the_beast.ftbquests.quest.theme.selector.AllSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.AndSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.IDSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.NotSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.TagSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.ThemeSelector;
import com.feed_the_beast.ftbquests.quest.theme.selector.TypeSelector;
import com.google.gson.JsonElement;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.resource.IResourceType;
import net.minecraftforge.client.resource.ISelectiveResourceReloadListener;
import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * @author LatvianModder
 */
public class ThemeLoader implements ISelectiveResourceReloadListener
{
	public static final String CLASSIC = "ftbquests:classic";
	public static final IResourceType TYPE = new IResourceType() {};
	private static final ResourceLocation LEGACY = new ResourceLocation(FTBQuests.MOD_ID, "ftb_quests_theme.txt");
	private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9][a-z0-9_-]*");
	private static final Pattern SHAPE_PATH = Pattern.compile("[a-z0-9_./-]+");
	private static final Pattern SPACE = Pattern.compile("\\s");
	private static final Map<String, Map<ThemeSelector, SelectorProperties>> THEMES = new LinkedHashMap<>();
	private static Map<ThemeSelector, SelectorProperties> base = Map.of();
	private static SelectorProperties bundledDefaults = new SelectorProperties(AllSelector.INSTANCE);
	private static String active = CLASSIC;

	@Override
	public void onResourceManagerReload(IResourceManager manager, Predicate<IResourceType> predicate)
	{
		if (predicate.test(TYPE)) loadTheme(manager);
	}

	public static void loadTheme(IResourceManager manager)
	{
		// Keep the packaged defaults available if a higher priority theme contains a typo.
		Map<ThemeSelector, SelectorProperties> bundled = new LinkedHashMap<>();
		try (var stream = ThemeLoader.class.getResourceAsStream("/assets/ftbquests/ftb_quests_theme.txt"))
		{
			if (stream != null) parse(bundled, DataReader.get(stream).stringList());
		}
		catch (Exception ex)
		{
			FTBQuests.LOGGER.warn("Could not read the bundled FTB Quests theme", ex);
		}
		bundledDefaults = bundled.computeIfAbsent(AllSelector.INSTANCE, SelectorProperties::new);
		base = new LinkedHashMap<>();
		merge(base, bundled);
		loadRules(manager, LEGACY, base);

		THEMES.clear();
		THEMES.put(CLASSIC, Map.of());
		for (String namespace : manager.getResourceDomains().stream().sorted().toList())
		{
			ResourceLocation index = new ResourceLocation(namespace, "ftbquests_themes.json");
			for (IResource resource : resources(manager, index))
			{
				try (resource; var reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))
				{
					JsonElement manifest = JsonUtils.parse(reader);
					if (!manifest.isJsonArray()) throw new IOException("Expected an array of theme names");
					for (JsonElement entry : manifest.getAsJsonArray())
					{
						if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) continue;
						String name = entry.getAsString();
						String id = namespace + ':' + name;
						if (!ID_PATTERN.matcher(name).matches() || THEMES.containsKey(id)) continue;
						Map<ThemeSelector, SelectorProperties> rules = new LinkedHashMap<>();
						loadRules(manager, new ResourceLocation(namespace, "ftbquests/themes/" + name + ".txt"), rules);
						if (!rules.isEmpty()) THEMES.put(id, rules);
					}
				}
				catch (Exception ex)
				{
					FTBQuests.LOGGER.warn("Could not read FTB Quests theme index {}", index, ex);
				}
			}
		}
		loadLocalThemes(Loader.instance().getConfigDir().toPath().resolve("ftbquests/themes"));
		applySelection(true);
	}

	private static List<IResource> resources(IResourceManager manager, ResourceLocation path)
	{
		try
		{
			return manager.getAllResources(path);
		}
		catch (FileNotFoundException ignored)
		{
			return List.of();
		}
		catch (IOException ex)
		{
			FTBQuests.LOGGER.warn("Could not list FTB Quests theme resources at {}", path, ex);
			return List.of();
		}
	}

	private static void loadRules(IResourceManager manager, ResourceLocation path, Map<ThemeSelector, SelectorProperties> rules)
	{
		for (IResource resource : resources(manager, path))
		{
			try (resource)
			{
				parse(rules, DataReader.get(resource).stringList());
			}
			catch (Exception ex)
			{
				FTBQuests.LOGGER.warn("Could not read FTB Quests theme {}", path, ex);
			}
		}
	}

	private static void loadLocalThemes(Path folder)
	{
		if (!Files.isDirectory(folder)) return;
		try (var files = Files.list(folder))
		{
			for (Path file : files.filter(Files::isRegularFile).sorted().toList())
			{
				String filename = file.getFileName().toString();
				if (!filename.endsWith(".txt")) continue;
				String name = filename.substring(0, filename.length() - 4);
				if (!ID_PATTERN.matcher(name).matches()) continue;
				try
				{
					Map<ThemeSelector, SelectorProperties> rules = new LinkedHashMap<>();
					parse(rules, Files.readAllLines(file));
					if (!rules.isEmpty()) THEMES.put("local:" + name, rules);
				}
				catch (IOException ex)
				{
					FTBQuests.LOGGER.warn("Could not read FTB Quests theme {}", file, ex);
				}
			}
		}
		catch (IOException | java.io.UncheckedIOException ex)
		{
			FTBQuests.LOGGER.warn("Could not list FTB Quests themes in {}", folder, ex);
		}
	}

	public static List<String> getThemeIds()
	{
		return List.copyOf(THEMES.keySet());
	}

	public static String getActiveId()
	{
		return active;
	}

	public static String getDefaultId()
	{
		String id = ClientQuestFile.exists() ? ClientQuestFile.INSTANCE.bookTheme.defaultId() : "";
		if (id.isEmpty()) return getConfiguredDefaultId();
		return THEMES.containsKey(id) ? id : CLASSIC;
	}

	public static String getConfiguredDefaultId()
	{
		String configured = normalize(VisualConfig.defaultTheme, FTBQuests.MOD_ID);
		return THEMES.containsKey(configured) ? configured : CLASSIC;
	}

	public static boolean isLocked()
	{
		return ClientQuestFile.exists() && ClientQuestFile.INSTANCE.bookTheme.locked();
	}

	public static String getDisplayName(String id)
	{
		String defaultName = id.startsWith(FTBQuests.MOD_ID + ':') ? "ftbquests.theme." + id.substring(id.indexOf(':') + 1) : id;
		Map<ThemeSelector, SelectorProperties> rules = THEMES.get(id);
		SelectorProperties defaults = rules == null ? null : rules.get(AllSelector.INSTANCE);
		return defaults == null ? defaultName : defaults.properties.getOrDefault("theme_name", defaultName);
	}

	public static void applySelection()
	{
		applySelection(false);
	}

	private static void applySelection(boolean reloaded)
	{
		String preferred = normalize(VisualConfig.theme, FTBQuests.MOD_ID);
		String id = !isLocked() && THEMES.containsKey(preferred) ? preferred : getDefaultId();
		if (reloaded || !id.equals(active))
		{
			active = id;
			publish(createTheme(id));
		}
	}

	public static QuestTheme createTheme(String selected)
	{
		Map<ThemeSelector, SelectorProperties> rules = new LinkedHashMap<>();
		merge(rules, base);
		ArrayDeque<Map<ThemeSelector, SelectorProperties>> layers = new ArrayDeque<>();
		Set<String> visited = new HashSet<>();
		String id = selected;
		while (THEMES.containsKey(id))
		{
			if (!visited.add(id))
			{
				FTBQuests.LOGGER.warn("FTB Quests theme {} has an inheritance cycle at {}", selected, id);
				layers.clear();
				layers.push(THEMES.get(selected));
				break;
			}
			Map<ThemeSelector, SelectorProperties> layer = THEMES.get(id);
			layers.push(layer);
			SelectorProperties defaults = layer.get(AllSelector.INSTANCE);
			if (defaults == null || !defaults.properties.containsKey("theme_parent")) break;
			id = normalize(defaults.properties.get("theme_parent"), id.substring(0, id.indexOf(':')));
			if (!THEMES.containsKey(id)) FTBQuests.LOGGER.warn("Unknown parent theme {} for {}", id, selected);
		}
		for (var layer : layers) merge(rules, layer);
		QuestTheme theme = new QuestTheme();
		theme.defaults = rules.computeIfAbsent(AllSelector.INSTANCE, SelectorProperties::new);
		theme.fallback = bundledDefaults;
		rules.remove(AllSelector.INSTANCE);
		theme.selectors.addAll(rules.values());
		theme.selectors.sort(null);
		return theme;
	}

	private static String normalize(String id, String namespace)
	{
		String trimmed = id.trim();
		return trimmed.isEmpty() || trimmed.indexOf(':') >= 0 ? trimmed : namespace + ':' + trimmed;
	}

	private static void merge(Map<ThemeSelector, SelectorProperties> target, Map<ThemeSelector, SelectorProperties> source)
	{
		for (SelectorProperties rule : source.values())
		{
			target.computeIfAbsent(rule.selector, SelectorProperties::new).properties.putAll(rule.properties);
		}
	}

	private static void publish(QuestTheme theme)
	{
		QuestTheme.instance = theme;
		QuestTheme.currentObject = null;

		LinkedHashSet<String> shapes = new LinkedHashSet<>(List.of("circle", "square", "rsquare"));
		for (String name : theme.get(ThemeProperties.EXTRA_QUEST_SHAPES).split(","))
		{
			String shape = name.trim();
			if (SHAPE_PATH.matcher(shape).matches()) shapes.add(shape);
		}
		QuestShape.reload(new ArrayList<>(shapes));
		if (ClientQuestFile.exists()) ClientQuestFile.INSTANCE.refreshTheme();
	}

	static void parse(Map<ThemeSelector, SelectorProperties> rules, List<String> lines)
	{
		List<SelectorProperties> current = new ArrayList<>();
		for (String input : lines)
		{
			String line = input.trim();
			if (line.isEmpty() || line.startsWith("//")) continue;

			if (line.charAt(0) == '[')
			{
				current.clear();
				int end = line.indexOf(']');
				if (end < 2) continue;
				for (String alternative : line.substring(1, end).split("\\|"))
				{
					AndSelector and = new AndSelector();
					for (String term : alternative.split("&", -1))
					{
						ThemeSelector selector = parseSelector(SPACE.matcher(term).replaceAll(""));
						if (selector == null)
						{
							and.selectors.clear();
							break;
						}
						and.selectors.add(selector);
					}
					if (!and.selectors.isEmpty())
					{
						ThemeSelector selector = and.selectors.size() == 1 ? and.selectors.get(0) : and;
						current.add(rules.computeIfAbsent(selector, SelectorProperties::new));
					}
				}
			}
			else if (!current.isEmpty())
			{
				int separator = line.indexOf(':');
				if (separator <= 0) continue;
				String key = line.substring(0, separator).trim();
				String value = line.substring(separator + 1).trim();
				if (!value.isEmpty())
				{
					for (SelectorProperties rule : current) rule.properties.put(key, value);
				}
			}
		}
	}

	@Nullable
	private static ThemeSelector parseSelector(String selector)
	{
		if (selector.isEmpty()) return null;
		if (selector.equals("*")) return AllSelector.INSTANCE;
		if (selector.startsWith("!"))
		{
			ThemeSelector nested = parseSelector(selector.substring(1));
			return nested == null ? null : new NotSelector(nested);
		}
		if (QuestObjectType.NAME_MAP.map.containsKey(selector)) return new TypeSelector(QuestObjectType.NAME_MAP.get(selector));
		if (selector.startsWith("#")) return selector.length() == 1 ? null : new TagSelector(selector.substring(1));

		try
		{
			return new IDSelector(Integer.parseUnsignedInt(selector, 16));
		}
		catch (NumberFormatException ignored)
		{
			return null;
		}
	}
}
