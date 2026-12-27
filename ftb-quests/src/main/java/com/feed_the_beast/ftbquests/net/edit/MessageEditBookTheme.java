package com.feed_the_beast.ftbquests.net.edit;

import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftblib.lib.net.MessageToServer;
import com.feed_the_beast.ftblib.lib.net.NetworkWrapper;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.theme.BookThemeSettings;
import com.feed_the_beast.ftbquests.util.EditHistory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;

public final class MessageEditBookTheme extends MessageToServer
{
	private BookThemeSettings expected;
	private BookThemeSettings settings;

	public MessageEditBookTheme()
	{
	}

	public MessageEditBookTheme(BookThemeSettings expected, BookThemeSettings settings)
	{
		this.expected = expected;
		this.settings = settings;
	}

	@Override public NetworkWrapper getWrapper() { return FTBQuestsEditNetHandler.EDIT; }

	@Override
	public void writeData(DataOut data)
	{
		expected.writeNetData(data);
		settings.writeNetData(data);
	}

	@Override
	public void readData(DataIn data)
	{
		expected = BookThemeSettings.readNetData(data);
		settings = BookThemeSettings.readNetData(data);
	}

	@Override
	public void onMessage(EntityPlayerMP player)
	{
		ServerQuestFile file = ServerQuestFile.INSTANCE;
		if (file == null || !FTBQuests.canEdit(player)) return;
		if (file.bookTheme.equals(settings)) return;
		if (!file.bookTheme.equals(expected))
		{
			new MessageEditObjectResponse(file).sendTo(player);
			player.sendMessage(new TextComponentTranslation("ftbquests.theme.edit_conflict"));
			return;
		}
		NBTTagCompound before = EditHistory.snapshot(file);
		file.bookTheme = settings;
		EditHistory.record(file, file, before);
		file.save();
		new MessageEditObjectResponse(file).sendToAll();
	}
}
