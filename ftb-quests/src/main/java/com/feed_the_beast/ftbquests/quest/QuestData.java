package com.feed_the_beast.ftbquests.quest;

import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskData;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.ITextComponent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * @author LatvianModder
 */
public abstract class QuestData
{
	public final Int2ObjectOpenHashMap<TaskData> taskData;
	public final Map<UUID, IntOpenHashSet> claimedPlayerRewards;
	public final IntOpenHashSet claimedTeamRewards;
	public Int2ByteOpenHashMap progressCache;
	public Int2ByteOpenHashMap areDependenciesCompleteCache;
	public final IntOpenHashSet completedQuests = new IntOpenHashSet();
	public final Int2ObjectOpenHashMap<net.minecraft.nbt.NBTTagCompound> taskStates = new Int2ObjectOpenHashMap<>();
	public net.minecraft.nbt.NBTTagCompound getTaskState(int id)
	{
		return taskStates.computeIfAbsent(id, key -> new net.minecraft.nbt.NBTTagCompound());
	}

	protected QuestData()
	{
		taskData = new Int2ObjectOpenHashMap<>();
		claimedPlayerRewards = new HashMap<>();
		claimedTeamRewards = new IntOpenHashSet();
		progressCache = null;
		areDependenciesCompleteCache = null;
	}

	public abstract int getTeamUID();

	public abstract String getTeamID();

	public abstract ITextComponent getDisplayName();

	public abstract QuestFile getFile();

	public abstract List<? extends EntityPlayer> getOnlineMembers();

	public void markDirty()
	{
	}

	public TaskData getTaskData(Task task)
	{
		TaskData data = taskData.get(task.id);

		if (data == null)
		{
			data = task.createData(this);
			taskData.put(task.id, data);
		}

		return data;
	}

	@Override
	public String toString()
	{
		return getTeamID();
	}

	public void removeTask(Task task)
	{
		taskData.remove(task.id);
	}

	public void createTaskData(Task task)
	{
		taskData.put(task.id, task.createData(this));
	}

	public boolean isRewardClaimed(UUID player, Reward reward)
	{
		if (reward.isTeamReward() || (reward.quest.hasRepeatCooldown() && claimedTeamRewards.contains(reward.id)))
		{
			return claimedTeamRewards.contains(reward.id);
		}

		IntOpenHashSet rewards = claimedPlayerRewards.get(player);
		return rewards != null && rewards.contains(reward.id);
	}

	public void unclaimRewards(Collection<Reward> rewards)
	{
		for (Reward reward : rewards)
		{
			// A reward can have records in both scopes after its settings were edited.
			claimedTeamRewards.rem(reward.id);
			Iterator<IntOpenHashSet> iterator = claimedPlayerRewards.values().iterator();

			while (iterator.hasNext())
			{
				IntOpenHashSet set = iterator.next();
				if (set != null && set.rem(reward.id) && set.isEmpty())
				{
					iterator.remove();
				}
			}
			clearRepeatCooldown(reward.quest.id);
		}

		markDirty();
	}

	public boolean setRewardClaimed(UUID player, Reward reward)
	{
		if (!reward.isAvailable() || isRewardClaimed(player, reward)) return false;
		if (reward.isTeamReward())
		{
			if (claimedTeamRewards.add(reward.id))
			{
				reward.quest.checkRepeatableQuests(this, player);
				return true;
			}
		}
		else
		{
			IntOpenHashSet set = claimedPlayerRewards.get(player);

			if (set == null)
			{
				set = new IntOpenHashSet();
			}

			if (set.add(reward.id))
			{
				if (set.size() == 1)
				{
					claimedPlayerRewards.put(player, set);
				}

				reward.quest.checkRepeatableQuests(this, player);
				return true;
			}
		}

		return false;
	}

	public void clearRepeatCooldown(int questId)
	{
	}

	public void checkAutoCompletion(Quest quest)
	{
	}
}
