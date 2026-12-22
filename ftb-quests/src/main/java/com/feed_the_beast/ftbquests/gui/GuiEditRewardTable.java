package com.feed_the_beast.ftbquests.gui;

import com.feed_the_beast.ftblib.lib.config.ConfigGroup;
import com.feed_the_beast.ftblib.lib.config.ConfigInt;
import com.feed_the_beast.ftblib.lib.config.ConfigString;
import com.feed_the_beast.ftblib.lib.config.ConfigValue;
import com.feed_the_beast.ftblib.lib.config.IConfigCallback;
import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.SimpleTextButton;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.WidgetVerticalSpace;
import com.feed_the_beast.ftblib.lib.gui.misc.GuiButtonListBase;
import com.feed_the_beast.ftblib.lib.gui.misc.GuiEditConfig;
import com.feed_the_beast.ftblib.lib.gui.misc.GuiEditConfigValue;
import com.feed_the_beast.ftblib.lib.gui.misc.IConfigValueEditCallback;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.quest.loot.LootCrate;
import com.feed_the_beast.ftbquests.quest.loot.LootCratePreset;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable.WeightGroup;
import com.feed_the_beast.ftbquests.quest.loot.WeightedReward;
import com.feed_the_beast.ftbquests.quest.reward.MissingReward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * @author LatvianModder
 */
public class GuiEditRewardTable extends GuiButtonListBase
{
	private static final String GROUP = "ftbquests.reward_table.weight_group.";
	private static final String PRESET = "ftbquests.reward_table.loot_crate.preset";

	private class ButtonRewardTableSettings extends SimpleTextButton
	{
		private ButtonRewardTableSettings(Panel panel)
		{
			super(panel, I18n.format("gui.settings"), GuiIcons.SETTINGS);
			setHeight(12);
		}

		@Override
		public void onClicked(MouseButton button)
		{
			GuiHelper.playClickSound();
			ConfigGroup group = ConfigGroup.newGroup(FTBQuests.MOD_ID);
			rewardTable.getConfig(rewardTable.createSubGroup(group));
			new GuiEditConfig(group, IConfigCallback.DEFAULT).openGui();
		}
	}

	private class ButtonSaveRewardTable extends SimpleTextButton
	{
		private ButtonSaveRewardTable(Panel panel)
		{
			super(panel, I18n.format("gui.accept"), GuiIcons.ACCEPT);
			setHeight(12);
		}

		@Override
		public void onClicked(MouseButton button)
		{
			GuiHelper.playClickSound();
			closeGui();
			NBTTagCompound nbt = new NBTTagCompound();
			rewardTable.writeData(nbt);
			originalTable.readDataPreservingUnknown(nbt);
			callback.run();
		}
	}

	private class ButtonAddWeightedReward extends SimpleTextButton
	{
		private ButtonAddWeightedReward(Panel panel)
		{
			super(panel, I18n.format("gui.add"), GuiIcons.ADD);
			setHeight(12);
		}

		@Override
		public void onClicked(MouseButton button)
		{
			GuiHelper.playClickSound();
			List<ContextMenuItem> contextMenu = new ArrayList<>();

			if (rewardTable.file instanceof ClientQuestFile file && file.entryClipboard.hasTableReward())
			{
				contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.clipboard.paste_reward"), GuiIcons.ADD, () -> {
					WeightedReward copy = file.entryClipboard.pasteReward(rewardTable);
					if (copy != null)
					{
						rewardTable.rewards.add(copy);
						GuiEditRewardTable.this.refreshWidgets();
					}
				}));
				contextMenu.add(ContextMenuItem.SEPARATOR);
			}

			for (RewardType type : RewardType.getRegistry())
			{
				if (!type.getExcludeFromListRewards())
				{
					contextMenu.add(new ContextMenuItem(type.getDisplayName(), type.getIcon(), () -> {
						GuiHelper.playClickSound();
						type.getGuiProvider().openCreationGui(this, rewardTable.fakeQuest, reward -> {
							rewardTable.rewards.add(new WeightedReward(reward, 1));
							openGui();
						});
					}));
				}
			}

			getGui().openContextMenu(contextMenu);
		}
	}

	private class ButtonWeightedReward extends SimpleTextButton implements IConfigValueEditCallback
	{
		private final WeightedReward reward;

		private ButtonWeightedReward(Panel panel, WeightedReward r)
		{
			super(panel, rowTitle(r), r.reward.getIcon());
			reward = r;
		}

		@Override
		public void addMouseOverText(List<String> list)
		{
			super.addMouseOverText(list);
			reward.reward.addMouseOverText(list);
			int weight = reward.getWeight();
			list.add(I18n.format("ftbquests.reward_table.weight") + ": " + weight + TextFormatting.DARK_GRAY + " [" + WeightedReward.chanceString(weight, rewardTable.getTotalWeightLong(true)) + "]");
			if (reward.getWeightGroup() != null)
			{
				list.add(I18n.format(GROUP + "member_of", groupName(reward.getWeightGroup())));
			}
		}

		@Override
		public void onClicked(MouseButton button)
		{
			GuiHelper.playClickSound();
			List<ContextMenuItem> contextMenu = new ArrayList<>();
			contextMenu.add(new ContextMenuItem(I18n.format("selectServer.edit"), GuiIcons.SETTINGS, () -> {
				ConfigGroup group = ConfigGroup.newGroup(FTBQuests.MOD_ID);
				reward.reward.getConfig(reward.reward.createSubGroup(group));
				new GuiEditConfig(group, IConfigCallback.DEFAULT).openGui();
			}));

			if (rewardTable.file instanceof ClientQuestFile file && !(reward.reward instanceof MissingReward))
			{
				contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.clipboard.copy_reward"), GuiIcons.ADD,
						() -> file.entryClipboard.copyReward(reward)));
			}
			if (reward.getWeightGroup() == null)
			{
				contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.reward_table.set_weight"), GuiIcons.SETTINGS, () -> new GuiEditConfigValue("value", new ConfigInt(reward.getWeight(), 1, Integer.MAX_VALUE), this).openGui()));
			}
			contextMenu.add(new ContextMenuItem(I18n.format(GROUP + "assign"), GuiIcons.SECURITY_TEAM, () -> new GuiWeightGroups(reward).openGui()));
			contextMenu.add(new ContextMenuItem(I18n.format("selectServer.delete"), GuiIcons.REMOVE, () -> {
				rewardTable.rewards.remove(reward);
				GuiEditRewardTable.this.refreshWidgets();
			}).setYesNo(I18n.format("delete_item", reward.reward.getTitle())));
			GuiEditRewardTable.this.openContextMenu(contextMenu);
		}

		@Override
		public void onCallback(ConfigValue value, boolean set)
		{
			if (set)
			{
				reward.weight = value.getInt();
			}
			GuiEditRewardTable.this.openGui();
		}

		@Override
		@Nullable
		public Object getIngredientUnderMouse()
		{
			return reward.reward.getIngredient();
		}
	}

	private class GuiWeightGroups extends GuiButtonListBase
	{
		@Nullable private final WeightedReward row;

		private GuiWeightGroups(@Nullable WeightedReward row)
		{
			this.row = row;
			setTitle(I18n.format(row == null ? GROUP + "manage" : GROUP + "assign"));
			setBorder(1, 1, 1);
		}

		@Override
		public void addButtons(Panel panel)
		{
			addAction(panel, I18n.format(GROUP + "back"), GuiIcons.CANCEL, () -> closeGui());
			addAction(panel, I18n.format(GROUP + "new"), GuiIcons.ADD, () -> {
				WeightGroup group = rewardTable.addWeightGroup("", row == null ? 1 : row.getWeight());
				if (row == null) refreshWidgets();
				else assign(group);
			});
			if (row == null)
			{
				addAction(panel, I18n.format(GROUP + "equal_weights"), GuiIcons.DICE, () -> {
					rewardTable.groupEqualWeights();
					refreshWidgets();
				});
			}
			else if (row.getWeightGroup() != null)
			{
				addAction(panel, I18n.format(GROUP + "unassign"), GuiIcons.REMOVE, () -> assign(null));
			}

			panel.add(new WidgetVerticalSpace(panel, 1));
			for (WeightGroup group : rewardTable.getWeightGroups())
			{
				boolean selected = row != null && row.getWeightGroup() == group;
				addAction(panel, I18n.format(GROUP + "label", groupName(group), group.getWeight()), selected ? GuiIcons.ACCEPT : GuiIcons.SECURITY_TEAM, () -> {
					if (row == null) edit(group);
					else assign(group);
				});
			}
		}

		private void assign(@Nullable WeightGroup group)
		{
			rewardTable.setWeightGroup(row, group);
			closeGui();
		}

		private void edit(WeightGroup group)
		{
			openContextMenu(List.of(
					new ContextMenuItem(I18n.format(GROUP + "rename"), GuiIcons.SETTINGS, () ->
							new GuiEditConfigValue("name", new ConfigString(group.getName()), (value, set) -> {
								if (set) rewardTable.editWeightGroup(group, value.getString(), group.getWeight());
								openGui();
							}).openGui()),
					new ContextMenuItem(I18n.format(GROUP + "set_weight"), GuiIcons.SETTINGS, () ->
							new GuiEditConfigValue("weight", new ConfigInt(group.getWeight(), 1, Integer.MAX_VALUE), (value, set) -> {
								if (set) rewardTable.editWeightGroup(group, group.getName(), value.getInt());
								openGui();
							}).openGui()),
					new ContextMenuItem(I18n.format(GROUP + "dissolve"), GuiIcons.REMOVE, () -> {
						rewardTable.removeWeightGroup(group);
						refreshWidgets();
					}).setYesNo(I18n.format(GROUP + "dissolve.confirm", groupName(group)))));
		}

		@Override
		public Theme getTheme()
		{
			return GuiEditRewardTable.this.getTheme();
		}
	}

	private static String groupName(WeightGroup group)
	{
		return group.getName().isEmpty() ? I18n.format(GROUP + "default", group.getId()) : group.getName();
	}

	private static String rowTitle(WeightedReward row)
	{
		WeightGroup group = row.getWeightGroup();
		return group == null ? row.reward.getTitle() : row.reward.getTitle() + TextFormatting.RESET + TextFormatting.GRAY + " [" + groupName(group) + "]";
	}

	private static void addAction(Panel panel, String label, Icon icon, Runnable action)
	{
		SimpleTextButton button = new SimpleTextButton(panel, label, icon)
		{
			@Override public void onClicked(MouseButton button)
			{
				GuiHelper.playClickSound();
				action.run();
			}
		};
		button.setHeight(12);
		panel.add(button);
	}

	private void openPresets(LootCrate crate)
	{
		List<ContextMenuItem> menu = new ArrayList<>();
		for (LootCratePreset preset : LootCratePreset.values())
		{
			menu.add(new ContextMenuItem(I18n.format(preset.getTranslationKey()), preset.color, () -> preset.apply(crate))
			{
				@Override public void addMouseOverText(List<String> list)
				{
					list.add(I18n.format(PRESET + ".drops", preset.passive, preset.monster, preset.boss));
				}
			});
		}
		openContextMenu(menu);
	}

	private final RewardTable originalTable;
	private final RewardTable rewardTable;
	private final Runnable callback;

	public GuiEditRewardTable(RewardTable r, Runnable c)
	{
		originalTable = r;
		rewardTable = new RewardTable(originalTable.file);
		NBTTagCompound nbt = new NBTTagCompound();
		originalTable.writeData(nbt);
		rewardTable.readDataPreservingUnknown(nbt);
		callback = c;
		setTitle(I18n.format("ftbquests.reward_table"));
		setBorder(1, 1, 1);
	}

	@Override
	public void addButtons(Panel panel)
	{
		panel.add(new ButtonRewardTableSettings(panel));
		panel.add(new ButtonSaveRewardTable(panel));
		panel.add(new ButtonAddWeightedReward(panel));
		addAction(panel, I18n.format(GROUP + "manage"), GuiIcons.SECURITY_TEAM, () -> new GuiWeightGroups(null).openGui());
		if (rewardTable.lootCrate != null)
		{
			addAction(panel, I18n.format(PRESET), GuiIcons.COLOR_RGB, () -> openPresets(rewardTable.lootCrate));
		}
		panel.add(new WidgetVerticalSpace(panel, 1));

		for (WeightedReward r : rewardTable.rewards)
		{
			panel.add(new ButtonWeightedReward(panel, r));
		}
	}

	@Override
	public Theme getTheme()
	{
		return FTBQuestsTheme.INSTANCE;
	}
}
