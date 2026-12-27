package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.SimpleButton;
import com.feed_the_beast.ftblib.lib.gui.SimpleTextButton;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.WidgetType;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.resources.I18n;

final class PanelBookToolbar extends Panel
{
	private static final Icon BOOK = Icon.getIcon("ftbquests:items/book");
	private final GuiQuestTree tree;
	private final SimpleButton back;
	private final SimpleTextButton search;

	PanelBookToolbar(GuiQuestTree gui)
	{
		super(gui);
		tree = gui;
		back = new SimpleButton(this, I18n.format("gui.back"), Icon.EMPTY, (widget, button) -> tree.closeGui(true))
		{
			@Override public void drawIcon(Theme theme, int x, int y, int w, int h)
			{
				ThemeProperties.BOOK_BACK_ICON.get().draw(x, y, w, h);
			}
		};
		search = new SimpleTextButton(this, I18n.format("ftbquests.theme.search"), Icon.EMPTY)
		{
			@Override public void onClicked(MouseButton button)
			{
				if (!button.isLeft()) return;
				GuiHelper.playClickSound();
				tree.openSearch();
			}

			@Override public void draw(Theme theme, int x, int y, int w, int h)
			{
				theme.drawTextBox(x, y, w, h);
				if (isMouseOver()) ThemeProperties.HOVER_BUTTON.get().draw(x, y, w, h);
				ThemeProperties.BOOK_SEARCH_ICON.get().draw(x + 4, y + 3, 12, 12);
				if (w > 32) theme.drawString(theme.trimStringToWidth(getTitle(), w - 22), x + 18, y + 5,
						theme.getContentColor(getWidgetType()), 0);
			}
		};
	}

	@Override public void addWidgets() { add(back); add(search); }

	@Override public void alignWidgets()
	{
		setPosAndSize(GuiQuestTree.FRAME, GuiQuestTree.TOOLBAR_Y, tree.width - GuiQuestTree.FRAME * 2, GuiQuestTree.TOOLBAR_HEIGHT);
		back.setPosAndSize(3, 2, 18, 18);
		int stop = tree.otherButtonsTopPanel.posX - posX - 5;
		int searchWidth = Math.min(126, Math.max(21, stop - 94));
		search.setPosAndSize(Math.max(43, stop - searchWidth), 2, searchWidth, 18);
	}

	@Override public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		int brandWidth = Math.max(0, Math.min(85, search.posX - 29));
		if (brandWidth < 18) return;
		theme.drawButton(x + 25, y + 2, brandWidth, 18, WidgetType.NORMAL);
		BOOK.draw(x + 29, y + 4, 14, 14);
		String name = tree.file.title.isEmpty() ? I18n.format("ftbquests.theme.book") : tree.file.getTitle();
		String title = theme.trimStringToWidth(name, Math.max(1, brandWidth - 24));
		theme.drawString(title, x + 47, y + 7, ThemeProperties.ACCENT_COLOR.get(), 0);
	}
}
