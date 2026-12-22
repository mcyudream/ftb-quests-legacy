package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftbquests.client.ClientQuestData;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.quest.Quest;
import net.minecraft.client.resources.I18n;

import java.util.List;

/**
 * @author LatvianModder
 */
public class LabelCanRepeatQuest extends Widget
{
	private final Quest quest;

	public LabelCanRepeatQuest(Panel panel)
	{
		this(panel, null);
	}

	public LabelCanRepeatQuest(Panel panel, Quest quest)
	{
		super(panel);
		this.quest = quest;
	}

	@Override
	public void addMouseOverText(List<String> list)
	{
		list.add(I18n.format("ftbquests.quest.can_repeat"));
		if (quest == null || !quest.hasRepeatCooldown()) return;
		ClientQuestData self = ClientQuestFile.INSTANCE.self;
		String key = "ftbquests.quest.repeat_cooldown.";
		if (self == null || !quest.isComplete(self)) list.add(I18n.format(key + "length", quest.getRepeatCooldownSeconds()));
		else
		{
			long millis = self.repeatCooldownRemaining(quest.id);
			if (millis < 0) list.add(I18n.format(key + (quest.rewards.isEmpty() ? "length" : "claim"), quest.getRepeatCooldownSeconds()));
			else if (millis == 0) list.add(I18n.format(key + "waiting"));
			else list.add(I18n.format(key + "remaining", (millis + 999) / 1_000));
		}
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		GuiIcons.REFRESH.draw(x, y, w, h);
	}
}
