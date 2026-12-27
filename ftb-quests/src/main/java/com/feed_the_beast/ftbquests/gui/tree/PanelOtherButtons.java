package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.gui.WidgetLayout;

/**
 * @author LatvianModder
 */
public abstract class PanelOtherButtons extends Panel
{
	public final GuiQuestTree treeGui;

	public PanelOtherButtons(Panel panel)
	{
		super(panel);
		treeGui = (GuiQuestTree) panel.getGui();
		setWidth(20);
	}

	protected void alignToolbar(int right)
	{
		for (Widget widget : widgets) widget.setPosAndSize(0, 0, 18, 18);
		int content = align(new WidgetLayout.Horizontal(0, 3, 0));
		setPosAndSize(right - content, GuiQuestTree.TOOLBAR_Y + 2, content, 18);
	}
}
