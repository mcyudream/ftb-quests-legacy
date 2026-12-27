package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;

import javax.annotation.Nullable;
import java.util.List;

/**
 * @author LatvianModder
 */
public class ButtonChapter extends ButtonTab
{
	public final Chapter chapter;
	final boolean child;
	private final boolean expandable;
	private final boolean lastChild;
	private final PanelChapters chapters;

	public ButtonChapter(PanelChapters panel, Chapter c, boolean child, boolean expandable, boolean lastChild)
	{
		super(panel, c.getTitle(), c.getIcon());
		chapter = c;
		chapters = panel;
		this.child = child;
		this.expandable = expandable;
		this.lastChild = lastChild;
	}

	@Override
	public void onClicked(MouseButton button)
	{
		if (button.isLeft() && overExpansion())
		{
			GuiHelper.playClickSound();
			chapters.toggleGroup(chapter);
			return;
		}
		ButtonExpandedChapter.onChapterClicked(treeGui, chapter, button);
	}

	private boolean overExpansion() { return expandable && getMouseX() >= getX() + width - 19; }
	private int labelWidth() { return Math.max(1, width - (expandable ? 45 : treeGui.framed() ? 34 : 40)); }

	@Override
	public void addMouseOverText(List<String> list)
	{
		if (overExpansion()) list.add(I18n.format(chapters.isCollapsed(chapter) ? "ftbquests.theme.expand_chapter" : "ftbquests.theme.collapse_chapter"));
		else if (width > 20 && getGui().getTheme().getStringWidth(getTitle()) > labelWidth()) list.add(getTitle());
	}

	@Override
	public boolean checkMouseOver(int mouseX, int mouseY)
	{
		if (!parent.isMouseOver() || treeGui.viewQuestPanel.isMouseOver())
		{
			return false;
		}

		return super.checkMouseOver(mouseX, mouseY);
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		boolean selected = chapter == treeGui.selectedChapter || treeGui.selectedChapter != null && chapter == treeGui.selectedChapter.group
				&& (!chapters.inlineGroups() || chapters.isCollapsed(chapter));
		boolean framed = treeGui.framed();
		if (child)
		{
			Color4I branch = ThemeProperties.WIDGET_BORDER.get(chapter);
			branch.draw(x - 6, y - 2, 1, (lastChild ? h / 2 : h) + 2);
			branch.draw(x - 6, y + h / 2, 6, 1);
		}
		if (selected)
		{
			ThemeProperties.CHAPTER_SELECTED.get(chapter).draw(x + 1, y, w - 2, h);
			if (framed) ThemeProperties.ACCENT_COLOR.get(chapter).draw(x + 2, y + 3, 1, h - 6);
		}
		else if (framed && isMouseOver()) ThemeProperties.HOVER_BUTTON.get(chapter).draw(x + 1, y, w - 2, h);
		else if (framed) ThemeProperties.CHAPTER_ROW.get(chapter).draw(x + 1, y, w - 2, h);

		int is = width < 18 ? 8 : 16;
		double hover = hoverProgress();
		if (!framed) drawHoverGlow(x, y, w, h, hover);
		boolean expanded = width > 20;
		if (expanded)
		{
			drawAnimatedIcon(x + 2, y, 20, h, framed ? 13 : is, hover);
			int progress = treeGui.file.self == null ? 0 : chapter.getRelativeProgress(treeGui.file.self);
			int labelWidth = labelWidth();
			String label = GuiQuestTree.trimChapterTitle(theme, getTitle(), labelWidth);
			Color4I text = (selected || isMouseOver() ? ThemeProperties.HOVER_TEXT_COLOR : ThemeProperties.TEXT_COLOR).get(chapter);
			int textX = x + (framed ? 22 : 25);
			theme.drawString(label, textX, y + (h - theme.getFontHeight()) / 2 - 2, text, 0);
			ThemeProperties.PROGRESS_TRACK.get(chapter).draw(textX, y + h - 4, labelWidth, framed ? 1 : 2);
			if (progress > 0) ThemeProperties.PROGRESS_FILL.get(chapter).draw(textX, y + h - 4, Math.max(1, labelWidth * progress / 100), framed ? 1 : 2);
		}
		else
		{
			drawAnimatedIcon(x, y, w, h, is, hover);
		}
		if (expandable)
		{
			Color4I tint = (isMouseOver() && overExpansion() ? ThemeProperties.ACCENT_COLOR : ThemeProperties.DISABLED_TEXT_COLOR).get(chapter);
			int centerX = x + w - 10;
			int centerY = y + h / 2;
			boolean collapsed = chapters.isCollapsed(chapter);
			for (int i = -2; i <= 2; i++)
			{
				int tip = 1 - Math.abs(i);
				tint.draw(centerX + (collapsed ? tip : i), centerY + (collapsed ? i : tip), 1, 1);
			}
		}

		if (chapter.quests.isEmpty() && !chapter.hasChildren())
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0F, 0F, 450F);
			ThemeProperties.CLOSE_ICON.get().draw(x + w - 10, y + 2, 8, 8);
			GlStateManager.popMatrix();
			return;
		}

		int badgeRight = x + w - (expandable ? 16 : 0);
		if (Minecraft.getMinecraft().player != null && chapter.hasUnclaimedRewards(Minecraft.getMinecraft().player.getUniqueID(), treeGui.file.self, true))
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0F, 0F, 450F);
			ThemeProperties.ALERT_ICON.get(chapter).draw(badgeRight - 7, y + 2, 6, 6);
			GlStateManager.popMatrix();
		}
		else if (chapter.isComplete(treeGui.file.self))
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0F, 0F, 450F);
			ThemeProperties.CHECK_ICON.get(chapter).draw(badgeRight - 8, y + 1, 8, 8);
			GlStateManager.popMatrix();
		}
	}

	@Nullable
	@Override
	public Object getIngredientUnderMouse()
	{
		return icon.getIngredient();
	}
}
