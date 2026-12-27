package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.ColorWidget;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.gui.WidgetLayout;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.theme.QuestTheme;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraftforge.fml.common.Loader;

import java.util.List;

/**
 * @author LatvianModder
 */
public class PanelChapters extends Panel
{
	public final GuiQuestTree treeGui;
	private final IntOpenHashSet collapsed = new IntOpenHashSet();
	private static final int CHILD_INDENT = 12;

	public PanelChapters(Panel panel)
	{
		super(panel);
		treeGui = (GuiQuestTree) panel.getGui();
		setPosAndSize(0, 1, 20, 0);
	}

	boolean inlineGroups()
	{
		return treeGui.framed() && treeGui.chapterWidth() > 20;
	}

	boolean isCollapsed(Chapter chapter) { return collapsed.contains(chapter.id); }

	void toggleGroup(Chapter chapter)
	{
		if (!collapsed.remove(chapter.id)) collapsed.add(chapter.id);
		refreshWidgets();
	}

	void reveal(Chapter chapter)
	{
		if (chapter == null || !inlineGroups()) return;
		if (chapter.hasGroup() && collapsed.remove(chapter.group.id)) refreshWidgets();
		for (Widget widget : widgets)
		{
			if (widget instanceof ButtonChapter button && button.chapter == chapter)
			{
				if (button.posY < getScrollY()) setScrollY(button.posY);
				else if (button.posY + button.height > getScrollY() + height) setScrollY(button.posY + button.height - height);
				return;
			}
		}
	}

	@Override
	public void addWidgets()
	{
		if (Loader.isModLoaded("ftbmoney"))
		{
			add(new ButtonOpenShop(this));
			Color4I borderColor = ThemeProperties.WIDGET_BORDER.get(treeGui.selectedChapter);
			add(new ColorWidget(this, borderColor, null).setPosAndSize(1, 0, width - 2, 1));
		}

		boolean canEdit = treeGui.file.canEdit();
		boolean inline = inlineGroups();

		for (Chapter chapter : treeGui.file.chapters)
		{
			if (chapter.hasGroup() || !canEdit && !chapter.isVisible(treeGui.file.self)) continue;
			List<Chapter> children = inline ? chapter.getChildren().stream().filter(child -> canEdit || child.isVisible(treeGui.file.self)).toList() : List.of();
			add(new ButtonChapter(this, chapter, false, !children.isEmpty(), false));
			if (!isCollapsed(chapter))
			{
				for (int i = 0; i < children.size(); i++)
				{
					add(new ButtonChapter(this, children.get(i), true, false, i == children.size() - 1));
				}
			}
		}

		if (canEdit)
		{
			add(new ButtonAddChapter(this));
		}
	}

	@Override
	public void alignWidgets()
	{
		int top = treeGui.chaptersTop();
		boolean framed = treeGui.framed();
		setPosAndSize(framed ? GuiQuestTree.FRAME + 2 : 0, top, treeGui.chapterWidth() - (framed ? 4 : 0), Math.max(0, treeGui.canvasBottom() - top - (framed ? 3 : 0)));
		int rowHeight = QuestTheme.instance.get(ThemeProperties.CHAPTER_ROW_HEIGHT);
		boolean expanded = width > 20;
		for (Widget widget : widgets)
		{
			if (widget instanceof ButtonChapter button)
			{
				int inset = expanded ? (framed ? 2 : 4) : 0;
				int left = inset + (button.child ? CHILD_INDENT : 0);
				button.setX(left);
				button.setSize(width - left - inset, rowHeight);
			}
		}
		align(framed ? new WidgetLayout.Vertical(0, 2, 0) : WidgetLayout.VERTICAL);
		setScrollY(Math.max(0, Math.min(getScrollY(), Math.max(0, getContentHeight() - height))));
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		super.draw(theme, x, y, w, h);
		int content = getContentHeight();
		if (content > h && h > 0)
		{
			int thumb = Math.min(h, Math.max(8, h * h / content));
			int offset = (int) ((h - thumb) * getScrollY() / (content - h));
			ThemeProperties.PROGRESS_FILL.get().draw(x + w - 3, y + offset, 1, thumb);
		}
	}
}
