package com.feed_the_beast.ftbquests.quest.theme;

import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import net.minecraft.nbt.NBTTagCompound;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public record BookThemeSettings(String defaultId, boolean locked)
{
	public static final BookThemeSettings INHERIT = new BookThemeSettings("", false);
	private static final int MAX_ID_LENGTH = 512;
	private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9][a-z0-9_-]*");

	public BookThemeSettings
	{
		if (defaultId.isEmpty() ? locked : !validId(defaultId))
		{
			throw new IllegalArgumentException("Invalid quest book theme settings");
		}
	}

	private static boolean validId(String id)
	{
		return id.length() <= MAX_ID_LENGTH && ID.matcher(id).matches();
	}

	public static BookThemeSettings readData(NBTTagCompound nbt)
	{
		String id = nbt.getString("default_theme").trim();
		boolean locked = nbt.getBoolean("theme_locked");
		return validId(id) ? new BookThemeSettings(id, locked) : INHERIT;
	}

	public void writeData(NBTTagCompound nbt)
	{
		if (defaultId.isEmpty()) nbt.removeTag("default_theme");
		else nbt.setString("default_theme", defaultId);
		if (locked) nbt.setBoolean("theme_locked", true);
		else nbt.removeTag("theme_locked");
	}

	public static BookThemeSettings readNetData(DataIn data)
	{
		int length = data.readVarInt();
		if (length < 0 || length > MAX_ID_LENGTH) throw new IllegalArgumentException("Invalid quest book theme ID length");
		byte[] bytes = new byte[length];
		data.readBytes(bytes);
		return new BookThemeSettings(new String(bytes, StandardCharsets.UTF_8), data.readBoolean());
	}

	public void writeNetData(DataOut data)
	{
		data.writeString(defaultId);
		data.writeBoolean(locked);
	}
}
