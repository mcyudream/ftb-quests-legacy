package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.SimpleButton;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.resources.I18n;

final class PanelCanvasControls extends Panel
{
	private final GuiQuestTree tree;

	PanelCanvasControls(GuiQuestTree gui)
	{
		super(gui);
		tree = gui;
	}

	@Override public void addWidgets()
	{
		add(new SimpleButton(this, I18n.format("ftbquests.theme.zoom_out"), ThemeProperties.ZOOM_OUT_ICON.get(), (widget, button) -> tree.addZoom(-1)).setPosAndSize(4, 3, 16, 16));
		add(new SimpleButton(this, I18n.format("ftbquests.theme.fit"), ThemeProperties.ZOOM_FIT_ICON.get(), (widget, button) -> tree.fitChapter()).setPosAndSize(22, 3, 16, 16));
		add(new SimpleButton(this, I18n.format("ftbquests.theme.zoom_in"), ThemeProperties.ZOOM_IN_ICON.get(), (widget, button) -> tree.addZoom(1)).setPosAndSize(40, 3, 16, 16));
	}

	@Override public void alignWidgets()
	{
		setPosAndSize(tree.canvasEnd() - 66, tree.canvasBottom() - 28, 60, 22);
	}

	@Override public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		ThemeProperties.CONTEXT_MENU.get().draw(x, y, w, h);
	}
}
