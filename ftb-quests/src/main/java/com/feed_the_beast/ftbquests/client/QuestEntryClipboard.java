package com.feed_the_beast.ftbquests.client;

import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.loot.WeightedReward;
import com.feed_the_beast.ftbquests.quest.reward.MissingReward;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import com.feed_the_beast.ftbquests.quest.task.MissingTask;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

/** Definition snapshots scoped to one opened book. No progress, claims or object IDs are copied. */
public final class QuestEntryClipboard
{
	private record Entry(String type, NBTTagCompound data, int weight, boolean tableAllowed) {}
	private Entry task, reward;

	public void copyTask(Task source)
	{
		if (!(source instanceof MissingTask)) task = new Entry(source.getTypeForNBT(), snapshot(source), 1, false);
	}

	public void copyReward(Reward source)
	{
		if (!(source instanceof MissingReward)) reward = new Entry(source.getTypeForNBT(), snapshot(source), 1, !source.getType().getExcludeFromListRewards());
	}

	public void copyReward(WeightedReward source)
	{
		if (source.reward instanceof MissingReward) return;
		NBTTagCompound data = snapshot(source.reward);
		data.removeTag("weight");
		data.removeTag("weight_group");
		reward = new Entry(source.reward.getTypeForNBT(), data, source.getWeight(), !source.reward.getType().getExcludeFromListRewards());
	}

	private static NBTTagCompound snapshot(QuestObjectBase source)
	{
		NBTTagCompound data = new NBTTagCompound();
		source.writeData(data);
		return data.copy();
	}

	public boolean hasTask() { return task != null; }
	public boolean hasReward() { return reward != null; }
	public boolean hasTableReward() { return reward != null && reward.tableAllowed; }

	@Nullable
	public Task pasteTask(Quest destination)
	{
		if (task == null) return null;
		Task created = TaskType.createTask(destination, task.type);
		if (created == null || created instanceof MissingTask) return null;
		created.readDataPreservingUnknown(task.data.copy());
		return created;
	}

	@Nullable
	public Reward pasteReward(Quest destination)
	{
		if (reward == null) return null;
		Reward created = RewardType.createReward(destination, reward.type);
		if (created == null || created instanceof MissingReward) return null;
		created.readDataPreservingUnknown(reward.data.copy());
		return created;
	}

	@Nullable
	public WeightedReward pasteReward(RewardTable destination)
	{
		if (!hasTableReward()) return null;
		Reward created = pasteReward(destination.fakeQuest);
		return created == null ? null : new WeightedReward(created, reward.weight);
	}
}
