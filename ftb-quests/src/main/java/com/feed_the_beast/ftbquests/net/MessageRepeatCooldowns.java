package com.feed_the_beast.ftbquests.net;

import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftblib.lib.net.MessageToClient;
import com.feed_the_beast.ftblib.lib.net.NetworkWrapper;
import com.feed_the_beast.ftbquests.client.ClientQuestData;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Private countdown display for the recipient. This packet does not alter task or claim state. */
public final class MessageRepeatCooldowns extends MessageToClient
{
	private int team;
	private boolean snapshot;
	private Int2LongMap remaining;

	public MessageRepeatCooldowns() {}

	public MessageRepeatCooldowns(int team, int quest, long millis)
	{
		this.team = team;
		remaining = new Int2LongOpenHashMap(1);
		remaining.put(quest, millis);
	}

	public MessageRepeatCooldowns(int team, Int2LongMap remaining)
	{
		this.team = team;
		this.remaining = remaining;
		snapshot = true;
	}

	@Override
	public NetworkWrapper getWrapper() { return FTBQuestsNetHandler.GENERAL; }

	@Override
	public void writeData(DataOut data)
	{
		data.writeInt(team);
		data.writeBoolean(snapshot);
		data.writeVarInt(remaining.size());
		for (Int2LongMap.Entry entry : remaining.int2LongEntrySet())
		{
			data.writeInt(entry.getIntKey());
			data.writeVarLong(entry.getLongValue());
		}
	}

	@Override
	public void readData(DataIn data)
	{
		team = data.readInt();
		snapshot = data.readBoolean();
		remaining = new Int2LongOpenHashMap();
		int count = data.readVarInt();
		for (int i = 0; i < count; i++) remaining.put(data.readInt(), data.readVarLong());
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void onMessage()
	{
		if (!ClientQuestFile.exists()) return;
		ClientQuestData self = ClientQuestFile.INSTANCE.self;
		if (self != null && self.getTeamUID() == team) self.syncRepeatCooldowns(remaining, snapshot);
	}
}
