package com.feed_the_beast.ftbquests.client;

import com.feed_the_beast.ftbquests.quest.QuestData;
import com.feed_the_beast.ftbquests.quest.QuestFile;
import com.feed_the_beast.ftbquests.quest.RepeatCooldown;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.ITextComponent;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author LatvianModder
 */
public class ClientQuestData extends QuestData
{
	private final int teamUID;
	private final String teamID;
	private final ITextComponent displayName;
	private final Int2LongOpenHashMap repeatReadyNanos = new Int2LongOpenHashMap();

	public ClientQuestData(int uid, String id, ITextComponent n)
	{
		teamUID = uid;
		teamID = id;
		displayName = n;
	}

	@Override
	public int getTeamUID()
	{
		return teamUID;
	}

	@Override
	public String getTeamID()
	{
		return teamID;
	}

	@Override
	public ITextComponent getDisplayName()
	{
		return displayName;
	}

	@Override
	public QuestFile getFile()
	{
		return ClientQuestFile.INSTANCE;
	}

	@Override
	public List<EntityPlayer> getOnlineMembers()
	{
		if (this == ClientQuestFile.INSTANCE.self)
		{
			return Collections.singletonList(Minecraft.getMinecraft().player);
		}

		return Collections.emptyList();
	}

	public boolean isRewardClaimedSelf(Reward reward)
	{
		return isRewardClaimed(Minecraft.getMinecraft().player.getUniqueID(), reward);
	}

	public void syncRepeatCooldowns(Int2LongMap remaining, boolean snapshot)
	{
		if (snapshot) repeatReadyNanos.clear();
		long now = System.nanoTime();
		for (Int2LongMap.Entry entry : remaining.int2LongEntrySet())
		{
			long millis = entry.getLongValue();
			if (millis < 0) clearRepeatCooldown(entry.getIntKey());
			else repeatReadyNanos.put(entry.getIntKey(), now + TimeUnit.MILLISECONDS.toNanos(Math.min(millis, RepeatCooldown.MAX_SECONDS * 1_000L)));
		}
	}

	public long repeatCooldownRemaining(int questId)
	{
		if (!repeatReadyNanos.containsKey(questId)) return -1;
		return Math.max(0, TimeUnit.NANOSECONDS.toMillis(repeatReadyNanos.get(questId) - System.nanoTime()));
	}

	@Override
	public void clearRepeatCooldown(int questId)
	{
		repeatReadyNanos.remove(questId);
	}
}
