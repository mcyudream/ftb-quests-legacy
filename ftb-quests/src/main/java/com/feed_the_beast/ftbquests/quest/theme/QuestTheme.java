package com.feed_the_beast.ftbquests.quest.theme;

import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperty;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * @author LatvianModder
 */
public class QuestTheme
{
	public static QuestTheme instance;
	public static QuestObjectBase currentObject;
	private static final Pattern VARIABLE = Pattern.compile("\\{\\{([a-zA-Z0-9_.-]+)}}");
	private static final int MAX_VALUE_LENGTH = 16384;

	private static class QuestObjectPropertyKey
	{
		private final String property;
		private final int object;

		private QuestObjectPropertyKey(String p, int o)
		{
			property = p;
			object = o;
		}

		@Override
		public int hashCode()
		{
			return property.hashCode() * 31 + object;
		}

		@Override
		public boolean equals(Object o)
		{
			if (o instanceof QuestObjectPropertyKey)
			{
				QuestObjectPropertyKey key = (QuestObjectPropertyKey) o;
				return object == key.object && property.equals(key.property);
			}

			return false;
		}
	}

	public final List<SelectorProperties> selectors;
	private final Map<QuestObjectPropertyKey, Object> cache;
	private final Map<String, Object> defaultCache;
	private final Set<String> invalidValues = new HashSet<>();
	public SelectorProperties defaults;
	SelectorProperties fallback;

	public QuestTheme()
	{
		selectors = new ArrayList<>();
		cache = new HashMap<>();
		defaultCache = new HashMap<>();
	}

	public void clearCache()
	{
		cache.clear();
		defaultCache.clear();
	}

	@SuppressWarnings("unchecked")
	public <T> T get(ThemeProperty<T> property)
	{
		T cachedValue = (T) defaultCache.get(property.name);

		if (cachedValue != null)
		{
			return cachedValue;
		}

		T value = read(property, defaults.properties.get(property.name), defaults.properties);
		if (value == null && fallback != null)
		{
			value = read(property, fallback.properties.get(property.name), fallback.properties);
		}
		if (value == null) throw new IllegalStateException("Theme property " + property.name + " needs a default value");
		defaultCache.put(property.name, value);
		return value;
	}

	@SuppressWarnings("unchecked")
	public <T> T get(ThemeProperty<T> property, @Nullable QuestObjectBase object)
	{
		if (object == null)
		{
			object = currentObject;
		}

		if (object == null)
		{
			return get(property);
		}

		QuestObjectPropertyKey key = new QuestObjectPropertyKey(property.name, object.id);
		T cachedValue = (T) cache.get(key);

		if (cachedValue != null)
		{
			return cachedValue;
		}

		QuestObjectBase o = object;

		do
		{
			for (SelectorProperties selectorProperties : selectors)
			{
				if (selectorProperties.selector.matches(o))
				{
					T value = read(property, selectorProperties.properties.get(property.name), defaults.properties);
					if (value != null)
					{
						cache.put(key, value);
						return value;
					}
				}
			}

			o = o.getQuestFile().getBase(o.getParentID());
		}
		while (o != null);

		T value = get(property);
		cache.put(key, value);
		return value;
	}

	public String replaceVariables(String value, int iteration)
	{
		return replaceVariables(value, iteration, defaults.properties);
	}

	@Nullable
	private <T> T read(ThemeProperty<T> property, @Nullable String raw, Map<String, String> variables)
	{
		if (raw == null) return null;
		try
		{
			String value = replaceVariables(raw, 0, variables);
			if (value.length() <= MAX_VALUE_LENGTH && !VARIABLE.matcher(value).find())
			{
				T parsed = property.parse(value);
				if (parsed != null) return parsed;
			}
		}
		catch (IllegalArgumentException ignored)
		{
		}
		if (invalidValues.add(property.name)) FTBQuests.LOGGER.warn("Invalid FTB Quests theme value for {}", property.name);
		return null;
	}

	private static String replaceVariables(String value, int iteration, Map<String, String> variables)
	{
		for (int depth = iteration; depth < 30 && value.length() <= MAX_VALUE_LENGTH; depth++)
		{
			var matcher = VARIABLE.matcher(value);
			if (!matcher.find()) return value;
			StringBuilder expanded = new StringBuilder();
			int end = 0;
			do
			{
				String replacement = variables.getOrDefault(matcher.group(1), matcher.group());
				if (expanded.length() + matcher.start() - end + replacement.length() > MAX_VALUE_LENGTH) return value;
				expanded.append(value, end, matcher.start()).append(replacement);
				end = matcher.end();
			}
			while (matcher.find());
			expanded.append(value, end, value.length());
			String next = expanded.toString();
			if (value.equals(next)) return value;
			value = next;
		}
		return value;
	}
}
