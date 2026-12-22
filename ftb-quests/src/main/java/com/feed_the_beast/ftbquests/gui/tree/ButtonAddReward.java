package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.net.edit.MessageCreateObject;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.reward.FTBQuestsRewards;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.List;

/**
 * @author LatvianModder
 */
public class ButtonAddReward extends Button
{
	private final Quest quest;

	public ButtonAddReward(Panel panel, Quest q)
	{
		super(panel, I18n.format("gui.add"), ThemeProperties.ADD_ICON.get());
		quest = q;
		setSize(18, 18);
	}

	@Override
	public void onClicked(MouseButton button)
	{
		GuiHelper.playClickSound();
		List<ContextMenuItem> contextMenu = new ArrayList<>();

		if (quest.getQuestFile() instanceof ClientQuestFile file && file.entryClipboard.hasReward())
		{
			contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.clipboard.paste_reward"), GuiIcons.ADD, () -> {
				Reward copy = file.entryClipboard.pasteReward(quest);
				if (copy != null) sendCreate(copy);
			}));
			contextMenu.add(ContextMenuItem.SEPARATOR);
		}

		for (RewardType type : RewardType.getRegistry())
		{
			if (type == FTBQuestsRewards.MISSING) continue;
			contextMenu.add(new ContextMenuItem(type.getDisplayName(), type.getIcon(), () -> {
				GuiHelper.playClickSound();
				type.getGuiProvider().openCreationGui(this, quest, ButtonAddReward::sendCreate);
			}));
		}

		getGui().openContextMenu(contextMenu);
	}

	private static void sendCreate(Reward reward)
	{
		NBTTagCompound extra = new NBTTagCompound();
		extra.setString("type", reward.getTypeForNBT());
		new MessageCreateObject(reward, extra).sendToServer();
	}

	@Override
	public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		if (isMouseOver())
		{
			super.drawBackground(theme, x, y, w, h);
		}
	}
}