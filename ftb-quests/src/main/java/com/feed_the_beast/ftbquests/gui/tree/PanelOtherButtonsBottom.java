package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.WidgetLayout;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.gui.GuiSelectTheme;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.resources.I18n;

/**
 * @author LatvianModder
 */
public class PanelOtherButtonsBottom extends PanelOtherButtons
{
	public PanelOtherButtonsBottom(Panel panel)
	{
		super(panel);
	}

	@Override
	public void addWidgets()
	{
		add(new ButtonAutopin(this));
		add(new ButtonSupport(this));
		add(new ButtonTab(this, I18n.format("ftbquests.theme.choose"), ThemeProperties.BOOK_THEME_ICON.get())
		{
			@Override public void onClicked(MouseButton button)
			{
				if (!button.isLeft()) return;
				GuiHelper.playClickSound();
				treeGui.grabbed = 0;
				new GuiSelectTheme(treeGui).openGui();
			}
		});
		add(new ButtonTab(this, I18n.format("ftbquests.visual.settings"), ThemeProperties.SETTINGS_ICON.get())
		{
			@Override public void onClicked(com.feed_the_beast.ftblib.lib.util.misc.MouseButton button)
			{ com.feed_the_beast.ftbquests.client.VisualSettings.open(treeGui); }
		});

		if (treeGui.file.canEdit())
		{
			add(new ButtonEditSettings(this));
		}
	}

	@Override
	public void alignWidgets()
	{
		if (treeGui.framed())
		{
			alignToolbar(treeGui.width - GuiQuestTree.FRAME - 3);
			return;
		}
		setWidth(20);
		for (var widget : widgets) widget.setSize(20, 18);
		setHeight(align(WidgetLayout.VERTICAL));
		setPos(treeGui.width - width, treeGui.height - height - 1);
	}
}
