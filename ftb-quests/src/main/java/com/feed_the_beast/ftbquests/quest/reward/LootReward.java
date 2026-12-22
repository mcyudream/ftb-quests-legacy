package com.feed_the_beast.ftbquests.quest.reward;

import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.loot.WeightedReward;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * @author LatvianModder
 */
public class LootReward extends RandomReward
{
	public LootReward(Quest quest)
	{
		super(quest);
	}

	@Override
	public RewardType getType()
	{
		return FTBQuestsRewards.LOOT;
	}

	@Override
	public void claim(EntityPlayerMP player, boolean notify)
	{
		RewardTable target = getTable();
		if (target == null)
		{
			return;
		}

		long totalWeight = target.getTotalWeightLong(true);
		if (totalWeight <= 0) return;

		for (int i = 0; i < target.lootSize; i++)
		{
			WeightedReward reward = target.roll(player.world.rand, true, totalWeight);
			if (reward != null)
			{
				com.feed_the_beast.ftbquests.util.RewardOpening.claim(player, target, reward, notify);
			}
		}
	}

	@Override
	public boolean automatedClaimPre(TileEntity tileEntity, List<ItemStack> items, Random random, UUID playerId, @Nullable EntityPlayerMP player)
	{
		return false;
	}

	@Override
	public void automatedClaimPost(TileEntity tileEntity, UUID playerId, @Nullable EntityPlayerMP player)
	{
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void addMouseOverText(List<String> list)
	{
		if (getTable() != null)
		{
			getTable().addMouseOverText(list, true, true);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void onButtonClicked(boolean canClick)
	{
		super.onButtonClicked(canClick);
	}

	@Override
	public boolean getExcludeFromClaimAll()
	{
		return true;
	}
}
