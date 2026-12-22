package com.feed_the_beast.ftbquests.quest.loot;

import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.reward.FTBQuestsRewards;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

/**
 * @author LatvianModder
 */
public class WeightedReward implements Comparable<WeightedReward>
{
	public final Reward reward;
	/** Standalone weight. Use {@link #getWeight()} for rolls and display. */
	public int weight;
	private RewardTable.WeightGroup group;

	public WeightedReward(Reward r, int w)
	{
		reward = r;
		weight = Math.max(w, 1);
	}

	public int getWeight()
	{
		return group == null ? Math.max(weight, 1) : group.getWeight();
	}

	@Nullable
	public RewardTable.WeightGroup getWeightGroup()
	{
		return group;
	}

	void setWeightGroup(@Nullable RewardTable.WeightGroup newGroup)
	{
		weight = getWeight(); // Leaving a group does not change the row's odds.
		group = newGroup;
	}

	int getWeightGroupId()
	{
		return group == null ? 0 : group.getId();
	}

	void writeData(NBTTagCompound nbt)
	{
		reward.writeData(nbt);
		if (reward.getType() != FTBQuestsRewards.ITEM) nbt.setString("type", reward.getTypeForNBT());
		// Flatten the effective value as a fallback for older readers or missing group definitions.
		nbt.removeTag("weight");
		nbt.removeTag("weight_group");
		if (getWeight() > 1) nbt.setInteger("weight", getWeight());
		if (group != null) nbt.setInteger("weight_group", group.getId());
	}

	@Nullable
	public static WeightedReward readData(Quest parent, NBTTagCompound row)
	{
		Reward reward = RewardType.createReward(parent, row.getString("type"));
		if (reward == null) return null;

		NBTTagCompound definition = row.copy();
		// These keys belong to the table row, not to the reward's extension data.
		definition.removeTag("weight");
		definition.removeTag("weight_group");
		reward.readDataPreservingUnknown(definition);
		return new WeightedReward(reward, row.getInteger("weight"));
	}

	public static String chanceString(int weight, int totalWeight)
	{
		return chanceString(weight, (long) totalWeight);
	}

	public static String chanceString(int weight, long totalWeight)
	{
		if (totalWeight <= 0)
		{
			return "??%";
		}
		else if (weight <= 0)
		{
			return "0%";
		}
		else if (weight >= totalWeight)
		{
			return "100%";
		}

		long percentage = weight * 100L;

		if (percentage % totalWeight != 0)
		{
			double chanced = (double) percentage / totalWeight;
			if (chanced < 0.01D)
			{
				return "<0.01%";
			}

			return String.format("%.2f%%", chanced);
		}

		return (percentage / totalWeight) + "%";
	}

	@Override
	public int compareTo(WeightedReward o)
	{
		return Integer.compare(getWeight(), o.getWeight());
	}
}
