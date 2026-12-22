package com.feed_the_beast.ftbquests.quest.loot;

import com.feed_the_beast.ftblib.lib.client.ClientUtils;
import com.feed_the_beast.ftblib.lib.config.ConfigGroup;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.icon.IconAnimation;
import com.feed_the_beast.ftblib.lib.icon.ItemIcon;
import com.feed_the_beast.ftblib.lib.io.Bits;
import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftbquests.gui.GuiEditRewardTable;
import com.feed_the_beast.ftbquests.gui.GuiRewardTables;
import com.feed_the_beast.ftbquests.gui.tree.GuiQuestTree;
import com.feed_the_beast.ftbquests.integration.jei.FTBQuestsJEIHelper;
import com.feed_the_beast.ftbquests.net.edit.MessageEditObject;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestFile;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.QuestObjectType;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import com.feed_the_beast.ftbquests.util.SNBTTagCompound;
import com.feed_the_beast.ftbquests.util.TrackedNBT;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * @author LatvianModder
 */
public final class RewardTable extends QuestObjectBase
{
	private static final String WEIGHT_GROUPS = "weight_groups";
	private static final int HAS_WEIGHT_GROUPS = 8;

	/** Identified only within this table. A group supplies one weight per member, not one shared ticket. */
	public static final class WeightGroup
	{
		private final int id;
		private String name;
		private int weight;
		private NBTTagCompound extensionData = new NBTTagCompound();

		private WeightGroup(int id, String name, int weight)
		{
			this.id = id;
			configure(name, weight);
		}

		private void configure(String name, int weight)
		{
			this.name = name.trim();
			this.weight = Math.max(1, weight);
		}

		public int getId() { return id; }
		public String getName() { return name; }
		public int getWeight() { return weight; }

		private NBTTagCompound writeData()
		{
			NBTTagCompound nbt = new SNBTTagCompound();
			TrackedNBT.mergeMissing(nbt, extensionData);
			nbt.setInteger("id", id);
			if (!name.isEmpty()) nbt.setString("name", name);
			nbt.setInteger("weight", weight);
			return nbt;
		}
	}

	public final QuestFile file;
	public final List<WeightedReward> rewards;
	private final Map<Integer, WeightGroup> weightGroups = new LinkedHashMap<>();
	public final Quest fakeQuest;
	public int emptyWeight;
	public int lootSize;
	public boolean hideTooltip;
	public boolean useTitle;
	public LootCrate lootCrate;

	public RewardTable(QuestFile f)
	{
		file = f;
		rewards = new ArrayList<>();
		fakeQuest = new Quest(new Chapter(file));
		emptyWeight = 0;
		lootSize = 1;
		hideTooltip = false;
		useTitle = false;
		lootCrate = null;
	}

	@Override
	public QuestObjectType getObjectType()
	{
		return QuestObjectType.REWARD_TABLE;
	}

	@Override
	public QuestFile getQuestFile()
	{
		return file;
	}

	public Collection<WeightGroup> getWeightGroups()
	{
		return Collections.unmodifiableCollection(weightGroups.values());
	}

	public WeightGroup addWeightGroup(String name, int weight)
	{
		int id = 1;
		while (weightGroups.containsKey(id)) id++;
		WeightGroup group = new WeightGroup(id, name, weight);
		weightGroups.put(id, group);
		return group;
	}

	public void editWeightGroup(WeightGroup group, String name, int weight)
	{
		checkWeightGroup(group);
		group.configure(name, weight);
	}

	public void setWeightGroup(WeightedReward row, @Nullable WeightGroup group)
	{
		if (!rewards.contains(row)) throw new IllegalArgumentException("Reward row belongs to a different table");
		if (group != null) checkWeightGroup(group);
		row.setWeightGroup(group);
	}

	public void removeWeightGroup(WeightGroup group)
	{
		checkWeightGroup(group);
		for (WeightedReward row : rewards)
		{
			if (row.getWeightGroup() == group) row.setWeightGroup(null);
		}
		weightGroups.remove(group.id);
	}

	/** An opt-in organization pass. Existing groups, row order and odds stay unchanged. */
	public void groupEqualWeights()
	{
		Map<Integer, List<WeightedReward>> loose = new LinkedHashMap<>();
		for (WeightedReward row : rewards)
		{
			if (row.getWeightGroup() == null) loose.computeIfAbsent(row.getWeight(), w -> new ArrayList<>()).add(row);
		}
		loose.forEach((weight, rows) -> {
			if (rows.size() < 2) return;
			WeightGroup group = addWeightGroup("", weight);
			for (WeightedReward row : rows) row.setWeightGroup(group);
		});
	}

	private void checkWeightGroup(WeightGroup group)
	{
		if (weightGroups.get(group.id) != group) throw new IllegalArgumentException("Weight group belongs to a different table");
	}

	/** Legacy int API. Use {@link #getTotalWeightLong(boolean)} for large tables. */
	public int getTotalWeight(boolean includeEmpty)
	{
		return (int) Math.min(Integer.MAX_VALUE, getTotalWeightLong(includeEmpty));
	}

	public long getTotalWeightLong(boolean includeEmpty)
	{
		long w = includeEmpty ? Math.max(0, emptyWeight) : 0;

		for (WeightedReward r : rewards)
		{
			w += r.getWeight();
		}

		return w;
	}

	/** Picks one row, or null for the empty outcome. Keep legacy RNG draws for int-sized tables. */
	@Nullable
	public WeightedReward roll(Random random, boolean includeEmpty)
	{
		return roll(random, includeEmpty, getTotalWeightLong(includeEmpty));
	}

	/** Reuse the total from this table and empty policy when drawing a batch. */
	@Nullable
	public WeightedReward roll(Random random, boolean includeEmpty, long total)
	{
		if (total <= 0) return null;
		long ticket = total <= Integer.MAX_VALUE ? random.nextInt((int) total) : random.nextLong(total);
		ticket -= includeEmpty ? Math.max(0, emptyWeight) : 0;
		if (ticket < 0) return null;

		for (WeightedReward row : rewards)
		{
			ticket -= row.getWeight();
			if (ticket < 0) return row;
		}
		return null;
	}

	private void writeWeightGroups(NBTTagCompound nbt)
	{
		if (weightGroups.isEmpty()) return;
		NBTTagList list = new NBTTagList();
		for (WeightGroup group : weightGroups.values()) list.appendTag(group.writeData());
		nbt.setTag(WEIGHT_GROUPS, list);
	}

	private void readWeightGroups(@Nullable NBTTagCompound nbt)
	{
		weightGroups.clear();
		if (nbt == null) return;
		NBTTagList list = nbt.getTagList(WEIGHT_GROUPS, Constants.NBT.TAG_COMPOUND);
		for (int i = 0; i < list.tagCount(); i++)
		{
			TrackedNBT entry = new TrackedNBT(list.getCompoundTagAt(i));
			int id = entry.getInteger("id");
			if (id <= 0 || weightGroups.containsKey(id)) continue;
			WeightGroup group = new WeightGroup(id, entry.getString("name"), entry.getInteger("weight"));
			group.extensionData = entry.unknown();
			weightGroups.put(id, group);
		}
	}

	@Override
	public void writeData(NBTTagCompound nbt)
	{
		super.writeData(nbt);

		if (emptyWeight > 0)
		{
			nbt.setInteger("empty_weight", emptyWeight);
		}

		nbt.setInteger("loot_size", lootSize);

		if (hideTooltip)
		{
			nbt.setBoolean("hide_tooltip", true);
		}

		if (useTitle)
		{
			nbt.setBoolean("use_title", true);
		}

		NBTTagList list = new NBTTagList();

		for (WeightedReward reward : rewards)
		{
			NBTTagCompound nbt1 = new SNBTTagCompound();
			reward.writeData(nbt1);
			list.appendTag(nbt1);
		}

		nbt.setTag("rewards", list);
		writeWeightGroups(nbt);

		if (lootCrate != null)
		{
			NBTTagCompound nbt1 = new SNBTTagCompound();
			lootCrate.writeData(nbt1);
			nbt.setTag("loot_crate", nbt1);
		}
	}

	@Override
	public void readData(NBTTagCompound nbt)
	{
		super.readData(nbt);
		emptyWeight = nbt.getInteger("empty_weight");
		lootSize = nbt.getInteger("loot_size");
		hideTooltip = nbt.getBoolean("hide_tooltip");
		useTitle = nbt.getBoolean("use_title");

		readWeightGroups(nbt);
		rewards.clear();
		NBTTagList list = nbt.getTagList("rewards", Constants.NBT.TAG_COMPOUND);

		for (int i = 0; i < list.tagCount(); i++)
		{
			NBTTagCompound nbt1 = list.getCompoundTagAt(i);
			WeightedReward reward = WeightedReward.readData(fakeQuest, nbt1);

			if (reward != null)
			{
				reward.setWeightGroup(weightGroups.get(nbt1.getInteger("weight_group")));
				rewards.add(reward);
			}
		}

		lootCrate = null;

		if (nbt.hasKey("loot_crate"))
		{
			lootCrate = new LootCrate(this);
			lootCrate.readData(nbt.getCompoundTag("loot_crate"));
		}
	}

	@Override
	public void writeNetData(DataOut data)
	{
		super.writeNetData(data);
		data.writeVarInt(emptyWeight);
		data.writeVarInt(lootSize);
		int flags = 0;
		flags = Bits.setFlag(flags, 1, hideTooltip);
		flags = Bits.setFlag(flags, 2, useTitle);
		flags = Bits.setFlag(flags, 4, lootCrate != null);
		boolean grouped = !weightGroups.isEmpty();
		flags = Bits.setFlag(flags, HAS_WEIGHT_GROUPS, grouped);
		data.writeVarInt(flags);
		if (grouped)
		{
			NBTTagCompound nbt = new NBTTagCompound();
			writeWeightGroups(nbt);
			data.writeNBT(nbt);
		}
		data.writeVarInt(rewards.size());

		for (WeightedReward reward : rewards)
		{
			data.writeVarInt(RewardType.getRegistry().getID(reward.reward.getType()));
			reward.reward.writeNetData(data);
			data.writeVarInt(reward.getWeight());
			if (grouped) data.writeVarInt(reward.getWeightGroupId());
		}

		if (lootCrate != null)
		{
			lootCrate.writeNetData(data);
		}
	}

	@Override
	public void readNetData(DataIn data)
	{
		super.readNetData(data);
		emptyWeight = data.readVarInt();
		lootSize = data.readVarInt();
		int flags = data.readVarInt();
		hideTooltip = Bits.getFlag(flags, 1);
		useTitle = Bits.getFlag(flags, 2);
		boolean hasCrate = Bits.getFlag(flags, 4);
		boolean grouped = Bits.getFlag(flags, HAS_WEIGHT_GROUPS);
		readWeightGroups(grouped ? data.readNBT() : null);
		rewards.clear();
		int s = data.readVarInt();

		for (int i = 0; i < s; i++)
		{
			RewardType type = RewardType.getRegistry().getValue(data.readVarInt());
			Reward reward = type.provider.create(fakeQuest);
			reward.readNetData(data);
			int w = data.readVarInt();
			WeightedReward row = new WeightedReward(reward, w);
			if (grouped) row.setWeightGroup(weightGroups.get(data.readVarInt()));
			rewards.add(row);
		}

		lootCrate = null;

		if (hasCrate)
		{
			lootCrate = new LootCrate(this);
			lootCrate.readNetData(data);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void getConfig(ConfigGroup config)
	{
		super.getConfig(config);
		config.addInt("empty_weight", () -> emptyWeight, v -> emptyWeight = v, 0, 0, Integer.MAX_VALUE);
		config.addInt("loot_size", () -> lootSize, v -> lootSize = v, 1, 1, Integer.MAX_VALUE);
		config.addBool("hide_tooltip", () -> hideTooltip, v -> hideTooltip = v, false);
		config.addBool("use_title", () -> useTitle, v -> useTitle = v, false);

		if (lootCrate != null)
		{
			ConfigGroup lc = config.getGroup("loot_crate");
			lc.setDisplayName(new TextComponentTranslation("item.ftbquests.lootcrate.name"));
			lootCrate.getConfig(lc);
		}
	}

	@Override
	public void clearCachedData()
	{
		super.clearCachedData();

		for (WeightedReward reward : rewards)
		{
			reward.reward.clearCachedData();
		}
	}

	@Override
	public void deleteSelf()
	{
		file.rewardTables.remove(this);
		super.deleteSelf();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void editedFromGUI()
	{
		GuiQuestTree gui = ClientUtils.getCurrentGuiAs(GuiQuestTree.class);

		if (gui != null && gui.getViewedQuest() != null)
		{
			gui.viewQuestPanel.refreshWidgets();
		}
		else
		{
			GuiRewardTables gui1 = ClientUtils.getCurrentGuiAs(GuiRewardTables.class);

			if (gui1 != null)
			{
				gui1.refreshWidgets();
			}
		}
	}

	@Override
	public void onCreated()
	{
		file.rewardTables.add(this);
	}

	@Override
	public File getFile()
	{
		return new File(file.getFolder(), "reward_tables/" + getCodeString(this) + ".snbt");
	}

	@Override
	public Icon getAltIcon()
	{
		if (lootCrate != null)
		{
			return ItemIcon.getItemIcon(lootCrate.createStack());
		}

		if (rewards.isEmpty())
		{
			return GuiIcons.DICE;
		}

		List<Icon> icons = new ArrayList<>();

		for (WeightedReward reward : rewards)
		{
			icons.add(reward.reward.getIcon());
		}

		return IconAnimation.fromList(icons, false);
	}

	@Override
	public String getAltTitle()
	{
		if (rewards.size() == 1)
		{
			return rewards.get(0).reward.getTitle();
		}

		return I18n.format("ftbquests.reward_table");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void onEditButtonClicked()
	{
		new GuiEditRewardTable(this, () -> MessageEditObject.send(this)).openGui();
	}

	public void addMouseOverText(List<String> list, boolean includeWeight, boolean includeEmpty)
	{
		if (hideTooltip)
		{
			return;
		}

		long totalWeight = getTotalWeightLong(includeEmpty);

		if (includeWeight && includeEmpty && emptyWeight > 0)
		{
			list.add(TextFormatting.GRAY + "- " + I18n.format("ftbquests.reward_table.nothing") + TextFormatting.DARK_GRAY + " [" + WeightedReward.chanceString(emptyWeight, totalWeight) + "]");
		}

		List<WeightedReward> rewards1;

		if (rewards.size() > 1)
		{
			rewards1 = new ArrayList<>(rewards);
			rewards1.sort(null);
		}
		else
		{
			rewards1 = rewards;
		}

		for (int i = 0; i < rewards1.size(); i++)
		{
			if (i == 10)
			{
				list.add(TextFormatting.GRAY + "- " + I18n.format("ftbquests.reward_table.and_more", rewards1.size() - 10));
				return;
			}

			WeightedReward r = rewards1.get(i);

			if (includeWeight)
			{
				list.add(TextFormatting.GRAY + "- " + r.reward.getTitle() + TextFormatting.DARK_GRAY + " [" + WeightedReward.chanceString(r.getWeight(), totalWeight) + "]");
			}
			else
			{
				list.add(TextFormatting.GRAY + "- " + r.reward.getTitle());
			}
		}
	}

	@Override
	public int refreshJEI()
	{
		return FTBQuestsJEIHelper.LOOTCRATES;
	}
}
