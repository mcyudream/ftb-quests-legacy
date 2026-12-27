package com.feed_the_beast.ftbquests.gui.tree;
import com.feed_the_beast.ftblib.lib.config.ConfigGroup;

import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.icon.ImageIcon;
import com.feed_the_beast.ftblib.lib.math.MathUtils;
import com.feed_the_beast.ftblib.lib.util.StringUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.net.edit.MessageCreateTaskAt;
import com.feed_the_beast.ftbquests.net.edit.MessageEditObject;
import com.feed_the_beast.ftbquests.quest.ChapterImage;
import com.feed_the_beast.ftbquests.quest.Movable;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestShape;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * @author LatvianModder
 */
public class PanelQuests extends Panel
{
	private static final ImageIcon DEFAULT_DEPENDENCY_LINE_TEXTURE = (ImageIcon) Icon.getIcon(FTBQuests.MOD_ID + ":textures/gui/dependency.png");
	public final GuiQuestTree treeGui;
	public double questX = 0;
	public double questY = 0;
	public double centerQuestX = 0;
	public double centerQuestY = 0;
	public ButtonQuest mouseOverQuest = null;
	public double questMinX, questMinY, questMaxX, questMaxY;

	public PanelQuests(Panel panel)
	{
		super(panel);
		treeGui = (GuiQuestTree) panel.getGui();
	}

	public void updateMinMax()
	{
		questMinX = Double.POSITIVE_INFINITY;
		questMinY = Double.POSITIVE_INFINITY;
		questMaxX = Double.NEGATIVE_INFINITY;
		questMaxY = Double.NEGATIVE_INFINITY;

		for (Widget w : widgets)
		{
			double qx, qy, qw, qh;

			if (w instanceof ButtonQuest)
			{
				Quest q = ((ButtonQuest) w).quest;
				qx = q.x;
				qy = q.y;
				qw = q.size;
				qh = q.size;
			}
			else if (w instanceof ButtonChapterImage)
			{
				ChapterImage q = ((ButtonChapterImage) w).chapterImage;
				qx = q.x;
				qy = q.y;
				qw = q.width;
				qh = q.height;
			}
			else
			{
				continue;
			}

			questMinX = Math.min(questMinX, qx - qw / 2D);
			questMinY = Math.min(questMinY, qy - qh / 2D);
			questMaxX = Math.max(questMaxX, qx + qw / 2D);
			questMaxY = Math.max(questMaxY, qy + qh / 2D);
		}

		if (questMinX == Double.POSITIVE_INFINITY)
		{
			questMinX = questMinY = questMaxX = questMaxY = 0D;
		}

		questMinX -= 40D;
		questMinY -= 30D;
		questMaxX += 40D;
		questMaxY += 30D;
	}

	public void scrollTo(double x, double y)
	{
		updateMinMax();

		double dx = (questMaxX - questMinX);
		double dy = (questMaxY - questMinY);

		setScrollX((x - questMinX) / dx * treeGui.scrollWidth - width / 2D);
		setScrollY((y - questMinY) / dy * treeGui.scrollHeight - height / 2D);
	}

	void reveal(Quest quest)
	{
		for (Widget widget : widgets)
		{
			if (!(widget instanceof ButtonQuest button) || button.quest != quest) continue;
			double x = button.posX - getScrollX();
			double y = button.posY - getScrollY();
			if (x < 5 || y < 5 || x + button.width > width - 5 || y + button.height > height - 5) scrollTo(quest.x, quest.y);
			return;
		}
	}

	public void resetScroll()
	{
		alignWidgets();
		setScrollX((treeGui.scrollWidth - width) / 2D);
		setScrollY((treeGui.scrollHeight - height) / 2D);
	}

	/** Reconcile the visible chapter, retaining buttons and their hover state. */
	public void refreshCreatedQuest(Quest quest)
	{
		if (treeGui.selectedChapter != quest.chapter) return;
		updateCenter();
		double cx = centerQuestX, cy = centerQuestY;
		ButtonQuest existing = null;
		for (Widget widget : widgets)
			if (widget instanceof ButtonQuest && ((ButtonQuest) widget).quest == quest) { existing = (ButtonQuest) widget; break; }
		boolean visible = treeGui.file.canEdit() || quest.isVisible(treeGui.file.self);
		if (!visible) { if (existing != null) widgets.remove(existing); }
		else if (existing == null)
		{
			add(new ButtonQuest(this, quest));
			widgets.sort(java.util.Comparator.comparingInt(widget -> widget instanceof ButtonChapterImage ? ((ButtonChapterImage) widget).chapterImage.layer : 0));
		}
		else
		{
			existing.setTitle(quest.getTitle()); existing.setIcon(quest.getIcon()); existing.dependencies = null;
		}
		alignWidgets();
		scrollTo(cx, cy);
		centerQuestX = cx; centerQuestY = cy;
	}

	/** Reconcile the visible chapter, retaining buttons and their hover state. */
	public void refreshForEdit()
	{
		updateCenter();
		double cx = centerQuestX, cy = centerQuestY;
		java.util.Map<Quest, ButtonQuest> quests = new java.util.IdentityHashMap<>();
		java.util.Map<ChapterImage, ButtonChapterImage> images = new java.util.IdentityHashMap<>();
		for (Widget widget : widgets)
		{
			if (widget instanceof ButtonQuest) quests.put(((ButtonQuest) widget).quest, (ButtonQuest) widget);
			else if (widget instanceof ButtonChapterImage) images.put(((ButtonChapterImage) widget).chapterImage, (ButtonChapterImage) widget);
		}
		widgets.clear();
		mouseOverQuest = null;
		if (treeGui.selectedChapter != null)
		{
			for (ChapterImage image : treeGui.selectedChapter.images)
				if (!image.dev || treeGui.file.canEdit()) add(images.containsKey(image) ? images.get(image) : new ButtonChapterImage(this, image));
			for (Quest quest : treeGui.selectedChapter.quests)
			{
				if (!treeGui.file.canEdit() && !quest.isVisible(treeGui.file.self)) continue;
				ButtonQuest button = quests.get(quest);
				if (button == null) button = new ButtonQuest(this, quest);
				else { button.setTitle(quest.getTitle()); button.setIcon(quest.getIcon()); button.dependencies = null; }
				add(button);
			}
			widgets.sort(java.util.Comparator.comparingInt(widget -> widget instanceof ButtonChapterImage ? ((ButtonChapterImage)widget).chapterImage.layer : 0));
		}
		alignWidgets();
		scrollTo(cx, cy);
		centerQuestX = cx;
		centerQuestY = cy;
	}

	public void updateCenter()
	{
		if (treeGui.scrollWidth != 0) centerQuestX = questMinX + (getScrollX() + width / 2D) / treeGui.scrollWidth * (questMaxX - questMinX);
		if (treeGui.scrollHeight != 0) centerQuestY = questMinY + (getScrollY() + height / 2D) / treeGui.scrollHeight * (questMaxY - questMinY);
	}

	@Override
	public void addWidgets()
	{
		if (treeGui.selectedChapter == null)
		{
			return;
		}

		for (ChapterImage image : treeGui.selectedChapter.images)
		{
			if (!image.dev || treeGui.file.canEdit())
			{
				add(new ButtonChapterImage(this, image));
			}
		}

		for (Quest quest : treeGui.selectedChapter.quests)
		{
			if (treeGui.file.canEdit() || quest.isVisible(ClientQuestFile.INSTANCE.self))
			{
				add(new ButtonQuest(this, quest));
			}
		}
		widgets.sort(java.util.Comparator.comparingInt(widget -> widget instanceof ButtonChapterImage ? ((ButtonChapterImage)widget).chapterImage.layer : 0));

		alignWidgets();
	}

	@Override
	public void alignWidgets()
	{
		int top = treeGui.canvasTop();
		int left = treeGui.canvasLeft();
		int nextWidth = treeGui.canvasEnd() - left;
		int nextHeight = treeGui.canvasBottom() - top;
		boolean resized = width > 0 && height > 0 && (width != nextWidth || height != nextHeight);
		if (resized) updateCenter();
		setPosAndSize(left, top, nextWidth, nextHeight);
		if (treeGui.selectedChapter == null)
		{
			return;
		}

		treeGui.scrollWidth = 0D;
		treeGui.scrollHeight = 0D;

		updateMinMax();

		double bs = treeGui.getQuestButtonSize();
		double bp = treeGui.getQuestButtonSpacing();

		treeGui.scrollWidth = (questMaxX - questMinX) * (bs + bp);
		treeGui.scrollHeight = (questMaxY - questMinY) * (bs + bp);

		for (Widget w : widgets)
		{
			double qx, qy, qw, qh;

			if (w instanceof ButtonQuest)
			{
				Quest q = ((ButtonQuest) w).quest;
				qx = q.x;
				qy = q.y;
				qw = q.size;
				qh = q.size;
			}
			else if (w instanceof ButtonChapterImage)
			{
				ChapterImage q = ((ButtonChapterImage) w).chapterImage;
				qx = q.x;
				qy = q.y;
				qw = q.width;
				qh = q.height;
			}
			else
			{
				continue;
			}

			double x = (qx - questMinX - qw / 2D) * (bs + bp) + bp / 2D + bp * (qw - 1D) / 2D;
			double y = (qy - questMinY - qh / 2D) * (bs + bp) + bp / 2D + bp * (qh - 1D) / 2D;
			double scale = w instanceof ButtonQuest button ? ThemeProperties.QUEST_NODE_SCALE.get(button.quest) : 1D;
			w.setPosAndSize((int) (x + bs * qw * (1 - scale) / 2), (int) (y + bs * qh * (1 - scale) / 2),
					(int) (bs * qw * scale), (int) (bs * qh * scale));
		}

		if (resized) scrollTo(centerQuestX, centerQuestY);
	}

	@Override
	public void drawOffsetBackground(Theme theme, int x, int y, int w, int h)
	{
		if (treeGui.selectedChapter == null)
		{
			return;
		}
		drawMapArtwork(x, y);

		for (Widget widget : widgets)
		{
			if (widget instanceof ButtonChapterImage && ((ButtonChapterImage)widget).chapterImage.layer <= 0)
			{
				widget.draw(theme, widget.getX(), widget.getY(), widget.width, widget.height);
			}
		}

		String style = ThemeProperties.DEPENDENCY_LINE_STYLE.get(treeGui.selectedChapter);
		if (style.equalsIgnoreCase("thin") || style.equalsIgnoreCase("elbow"))
		{
			drawThinLinks(style.equalsIgnoreCase("elbow"));
			return;
		}

		GlStateManager.color(1F, 1F, 1F, 1F);
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.getBuffer();

		Icon icon = ThemeProperties.DEPENDENCY_LINE_TEXTURE.get(treeGui.selectedChapter);

		if (icon instanceof ImageIcon)
		{
			icon.bindTexture();
		}
		else
		{
			DEFAULT_DEPENDENCY_LINE_TEXTURE.bindTexture();
		}

		Quest selectedQuest = treeGui.getViewedQuest();
		GlStateManager.shadeModel(GL11.GL_SMOOTH);
		double mt = -System.nanoTime() / 1_000_000_000D;
		double mu = (mt * ThemeProperties.DEPENDENCY_LINE_UNSELECTED_SPEED.get(treeGui.selectedChapter)) % 1D;
		double ms = (mt * ThemeProperties.DEPENDENCY_LINE_SELECTED_SPEED.get(treeGui.selectedChapter)) % 1D;
		double s = treeGui.getZoom() * ThemeProperties.DEPENDENCY_LINE_THICKNESS.get(treeGui.selectedChapter) / 4D * 3D;
		if (s <= 0)
		{
			GlStateManager.shadeModel(GL11.GL_FLAT);
			return;
		}
		Color4I availableColor = ThemeProperties.DEPENDENCY_LINE_AVAILABLE_COLOR.get(treeGui.selectedChapter);
		Color4I lockedColor = ThemeProperties.DEPENDENCY_LINE_LOCKED_COLOR.get(treeGui.selectedChapter);

		for (Widget widget : widgets)
		{
			if (!(widget instanceof ButtonQuest))
			{
				continue;
			}

			Quest wquest = ((ButtonQuest) widget).quest;

			if (wquest.hideDependencyLines)
			{
				continue;
			}

			boolean unavailable = treeGui.file.self == null || !wquest.canStartTasks(treeGui.file.self);
			boolean complete = !unavailable && treeGui.file.self != null && wquest.isComplete(treeGui.file.self);

			for (ButtonQuest button : ((ButtonQuest) widget).getDependencies())
			{
                if(!wquest.drawsDependencyLine(button.quest.id, selectedQuest == wquest || selectedQuest == button.quest, treeGui.file.canEdit())) continue;
				if (button.quest == selectedQuest || wquest == selectedQuest)
				{
					continue;
				}

				int r, g, b, a;

				if (complete)
				{
					Color4I c = ThemeProperties.DEPENDENCY_LINE_COMPLETED_COLOR.get(treeGui.selectedChapter);
					r = c.redi();
					g = c.greeni();
					b = c.bluei();
					a = c.alphai();
				}
				else
				{
					Color4I c = unavailable ? lockedColor : availableColor;
					if (c.alphai() == 0) c = Color4I.hsb(button.quest.id / 1000F, 0.2F, unavailable ? 0.3F : 0.8F).withAlpha(180);
					r = c.redi();
					g = c.greeni();
					b = c.bluei();
					a = c.alphai();
				}

				double sx = widget.getX() + widget.width / 2D;
				double sy = widget.getY() + widget.height / 2D;
				double ex = button.getX() + button.width / 2D;
				double ey = button.getY() + button.height / 2D;
				double len = MathUtils.dist(sx, sy, ex, ey);

				GlStateManager.pushMatrix();
				GlStateManager.translate(sx, sy, 0);
				GlStateManager.rotate((float) (Math.atan2(ey - sy, ex - sx) * 180D / Math.PI), 0F, 0F, 1F);
				buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
				buffer.pos(0, -s, 0).tex(len / s / 2D + mu, 0).color(r, g, b, a).endVertex();
				buffer.pos(0, s, 0).tex(len / s / 2D + mu, 1).color(r, g, b, a).endVertex();
				buffer.pos(len, s, 0).tex(mu, 1).color(r * 3 / 4, g * 3 / 4, b * 3 / 4, a).endVertex();
				buffer.pos(len, -s, 0).tex(mu, 0).color(r * 3 / 4, g * 3 / 4, b * 3 / 4, a).endVertex();
				tessellator.draw();
				GlStateManager.popMatrix();
			}
		}

		for (Widget widget : widgets)
		{
			if (!(widget instanceof ButtonQuest))
			{
				continue;
			}

			Quest wquest = ((ButtonQuest) widget).quest;

			if (wquest.hideDependencyLines)
			{
				continue;
			}

			for (ButtonQuest button : ((ButtonQuest) widget).getDependencies())
			{
                if(!wquest.drawsDependencyLine(button.quest.id, selectedQuest == wquest || selectedQuest == button.quest, treeGui.file.canEdit())) continue;
				int r, g, b, a;

				if (button.quest == selectedQuest)
				{
					Color4I c = ThemeProperties.DEPENDENCY_LINE_REQUIRED_FOR_COLOR.get(treeGui.selectedChapter);
					r = c.redi();
					g = c.greeni();
					b = c.bluei();
					a = c.alphai();
				}
				else if (wquest == selectedQuest)
				{
					Color4I c = ThemeProperties.DEPENDENCY_LINE_REQUIRES_COLOR.get(treeGui.selectedChapter);
					r = c.redi();
					g = c.greeni();
					b = c.bluei();
					a = c.alphai();
				}
				else
				{
					continue;
				}

				double sx = widget.getX() + widget.width / 2D;
				double sy = widget.getY() + widget.height / 2D;
				double ex = button.getX() + button.width / 2D;
				double ey = button.getY() + button.height / 2D;
				double len = MathUtils.dist(sx, sy, ex, ey);

				GlStateManager.pushMatrix();
				GlStateManager.translate(sx, sy, 0);
				GlStateManager.rotate((float) (Math.atan2(ey - sy, ex - sx) * 180D / Math.PI), 0F, 0F, 1F);
				buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
				buffer.pos(0, -s, 0).tex(len / s / 2D + ms, 0).color(r, g, b, a).endVertex();
				buffer.pos(0, s, 0).tex(len / s / 2D + ms, 1).color(r, g, b, a).endVertex();
				buffer.pos(len, s, 0).tex(ms, 1).color(r * 3 / 4, g * 3 / 4, b * 3 / 4, a).endVertex();
				buffer.pos(len, -s, 0).tex(ms, 0).color(r * 3 / 4, g * 3 / 4, b * 3 / 4, a).endVertex();
				tessellator.draw();
				GlStateManager.popMatrix();
			}
		}

		GlStateManager.shadeModel(GL11.GL_FLAT);
		GlStateManager.color(1F, 1F, 1F, 1F);
	}

	private void drawMapArtwork(int x, int y)
	{
		var chapter = treeGui.selectedChapter;
		Icon icon = ThemeProperties.CANVAS_MAP.get(chapter);
		if (icon.isEmpty()) return;
		double unit = treeGui.getQuestButtonSize() + treeGui.getQuestButtonSpacing();
		int w = Math.max(1, (int) Math.round(ThemeProperties.CANVAS_MAP_WIDTH.get(chapter) * unit));
		int h = Math.max(1, (int) Math.round(ThemeProperties.CANVAS_MAP_HEIGHT.get(chapter) * unit));
		int left = x + (int) Math.round((ThemeProperties.CANVAS_MAP_X.get(chapter) - questMinX) * unit) - w / 2;
		int top = y + (int) Math.round((ThemeProperties.CANVAS_MAP_Y.get(chapter) - questMinY) * unit) - h / 2;
		int viewportX = treeGui.getX() + posX;
		int viewportY = treeGui.getY() + posY;
		if (left + w <= viewportX || left >= viewportX + width || top + h <= viewportY || top >= viewportY + height) return;
		icon.draw(left, top, w, h);
	}

	private void drawThinLinks(boolean elbow)
	{
		ChapterThemeLinkColors colors = new ChapterThemeLinkColors(
				ThemeProperties.DEPENDENCY_LINE_AVAILABLE_COLOR.get(treeGui.selectedChapter),
				ThemeProperties.DEPENDENCY_LINE_LOCKED_COLOR.get(treeGui.selectedChapter),
				ThemeProperties.DEPENDENCY_LINE_COMPLETED_COLOR.get(treeGui.selectedChapter),
				ThemeProperties.DEPENDENCY_LINE_REQUIRES_COLOR.get(treeGui.selectedChapter),
				ThemeProperties.DEPENDENCY_LINE_REQUIRED_FOR_COLOR.get(treeGui.selectedChapter));
		double width = treeGui.getZoom() * ThemeProperties.DEPENDENCY_LINE_THICKNESS.get(treeGui.selectedChapter) * .2D;
		if (width <= 0) return;
		Quest selected = treeGui.getViewedQuest();
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.getBuffer();
		GuiHelper.setupDrawing();
		GlStateManager.disableAlpha();
		GlStateManager.disableTexture2D();
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
		for (boolean highlighted : new boolean[]{false, true})
		{
			for (Widget widget : widgets)
			{
				if (!(widget instanceof ButtonQuest source) || source.quest.hideDependencyLines) continue;
				boolean locked = treeGui.file.self == null || !source.quest.canStartTasks(treeGui.file.self);
				Color4I normal = locked ? colors.locked() : source.quest.isComplete(treeGui.file.self) ? colors.complete() : colors.available();
				for (ButtonQuest target : source.getDependencies())
				{
					boolean incident = source.quest == selected || target.quest == selected;
					if (highlighted != incident || !source.quest.drawsDependencyLine(target.quest.id, incident, treeGui.file.canEdit())) continue;
					Color4I color = !incident ? normal : source.quest == selected ? colors.requires() : colors.requiredFor();
					if (color.alphai() == 0) continue;
					double x0 = source.getX() + source.width / 2D, y0 = source.getY() + source.height / 2D;
					double x1 = target.getX() + target.width / 2D, y1 = target.getY() + target.height / 2D;
					double half = width * (incident ? 1.45 : 1);
					if (elbow && Math.abs(x1 - x0) > 16 && Math.abs(y1 - y0) > 2)
					{
						double middle = (x0 + x1) * .5;
						double bend = Math.copySign(Math.min(5, Math.abs(y1 - y0) / 2), x1 - x0);
						line(buffer, x0, y0, middle - bend, y0, half, color);
						line(buffer, middle - bend, y0, middle + bend, y1, half, color);
						line(buffer, middle + bend, y1, x1, y1, half, color);
					}
					else line(buffer, x0, y0, x1, y1, half, color);
				}
			}
		}
		tessellator.draw();
		GlStateManager.enableTexture2D();
	}

	private record ChapterThemeLinkColors(Color4I available, Color4I locked, Color4I complete, Color4I requires, Color4I requiredFor) {}

	private static void line(BufferBuilder buffer, double x0, double y0, double x1, double y1, double halfWidth, Color4I color)
	{
		double length = Math.hypot(x1 - x0, y1 - y0);
		if (length < .01) return;
		double dx = -(y1 - y0) * halfWidth / length, dy = (x1 - x0) * halfWidth / length;
		int r = color.redi(), g = color.greeni(), b = color.bluei(), a = color.alphai();
		buffer.pos(x0 - dx, y0 - dy, 0).color(r, g, b, a).endVertex();
		buffer.pos(x0 + dx, y0 + dy, 0).color(r, g, b, a).endVertex();
		buffer.pos(x1 + dx, y1 + dy, 0).color(r, g, b, a).endVertex();
		buffer.pos(x1 - dx, y1 - dy, 0).color(r, g, b, a).endVertex();
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		updateCenter();
		super.draw(theme, x, y, w, h);

		if (treeGui.selectedChapter != null && isMouseOver())
		{
			//updateMinMax();

			double dx = (questMaxX - questMinX);
			double dy = (questMaxY - questMinY);

			double px = getX() - getScrollX();
			double py = getY() - getScrollY();

			double qx = (treeGui.getMouseX() - px) / treeGui.scrollWidth * dx + questMinX;
			double qy = (treeGui.getMouseY() - py) / treeGui.scrollHeight * dy + questMinY;

			if (isShiftKeyDown())
			{
				questX = qx;
				questY = qy;
			}
			else if (treeGui.selectedObjects.size() == 1 && treeGui.selectedObjects.get(0) instanceof Quest)
			{
				Quest q = (Quest) treeGui.selectedObjects.get(0);
				double s = (1D / treeGui.file.gridScale) / q.size;
				questX = MathHelper.floor(qx * s + 0.5D) / s;
				questY = MathHelper.floor(qy * s + 0.5D) / s;
			}
			else
			{
				double s = 1D / treeGui.file.gridScale;
				questX = MathHelper.floor(qx * s + 0.5D) / s;
				questY = MathHelper.floor(qy * s + 0.5D) / s;
			}

			if (treeGui.file.canEdit())
			{
				theme.pushFontUnicode(true);
				GlStateManager.pushMatrix();
				GlStateManager.translate(0D, 0D, 1000D);
				theme.drawString("X:" + (questX < 0 ? "" : " ") + StringUtils.DOUBLE_FORMATTER_00.format(questX), x + 3, y + h - 18, Theme.SHADOW);
				theme.drawString("Y:" + (questY < 0 ? "" : " ") + StringUtils.DOUBLE_FORMATTER_00.format(questY), x + 3, y + h - 10, Theme.SHADOW);
				theme.drawString("CX:" + (centerQuestX < 0 ? "" : " ") + StringUtils.DOUBLE_FORMATTER_00.format(centerQuestX), x + w - 30, y + h - 18, Theme.SHADOW);
				theme.drawString("CY:" + (centerQuestY < 0 ? "" : " ") + StringUtils.DOUBLE_FORMATTER_00.format(centerQuestY), x + w - 30, y + h - 10, Theme.SHADOW);
				GlStateManager.popMatrix();
				theme.popFontUnicode();

				if (treeGui.movingObjects && !treeGui.selectedObjects.isEmpty())
				{
					double bs = treeGui.getQuestButtonSize();

					double ominX = Double.POSITIVE_INFINITY, ominY = Double.POSITIVE_INFINITY, omaxX = Double.NEGATIVE_INFINITY, omaxY = Double.NEGATIVE_INFINITY;

					for (Movable q : treeGui.selectedObjects)
					{
						ominX = Math.min(ominX, q.getX());
						ominY = Math.min(ominY, q.getY());
						omaxX = Math.max(omaxX, q.getX());
						omaxY = Math.max(omaxY, q.getY());
					}

					for (Movable m : treeGui.selectedObjects)
					{
						double ox = m.getX() - ominX;
						double oy = m.getY() - ominY;
						double sx = (questX + ox - questMinX) / dx * treeGui.scrollWidth + px;
						double sy = (questY + oy - questMinY) / dy * treeGui.scrollHeight + py;
						GlStateManager.pushMatrix();
						GlStateManager.translate(sx - bs * m.getWidth() / 2D, sy - bs * m.getHeight() / 2D, 0D);
						GlStateManager.scale(bs * m.getWidth(), bs * m.getHeight(), 1D);
						GuiHelper.setupDrawing();
						m.drawMoved();
						GlStateManager.popMatrix();
					}

					if (GuiQuestTree.grid && treeGui.viewQuestPanel.quest == null)
					{
						double boxX = ominX / dx * treeGui.scrollWidth + px;
						double boxY = ominY / dy * treeGui.scrollHeight + py;
						double boxW = omaxX / dx * treeGui.scrollWidth + px - boxX;
						double boxH = omaxY / dy * treeGui.scrollHeight + py - boxY;

						GlStateManager.pushMatrix();
						GlStateManager.translate(0, 0, 1000);
						GuiHelper.drawHollowRect((int) boxX, (int) boxY, (int) boxW, (int) boxH, Color4I.WHITE.withAlpha(30), false);
						GlStateManager.popMatrix();
					}
				}
				else if (treeGui.viewQuestPanel.quest == null || !treeGui.viewQuestPanel.isMouseOver())
				{
					double z = treeGui.getZoom();
					double bs = treeGui.getQuestButtonSize();
					double sx = (questX - questMinX) / dx * treeGui.scrollWidth + px;
					double sy = (questY - questMinY) / dy * treeGui.scrollHeight + py;
					GlStateManager.pushMatrix();
					GlStateManager.translate(sx - bs / 2D, sy - bs / 2D, 0D);
					GlStateManager.scale(bs, bs, 1D);
					GuiHelper.setupDrawing();
					QuestShape.get(treeGui.selectedChapter.getDefaultQuestShape()).shape.withColor(Color4I.WHITE.withAlpha(10)).draw(0, 0, 1, 1);
					GlStateManager.popMatrix();

					if (GuiQuestTree.grid && treeGui.viewQuestPanel.quest == null)
					{
						GlStateManager.pushMatrix();
						GlStateManager.translate(0, 0, 1000);
						Color4I.WHITE.draw((int) sx, (int) sy, 1, 1);
						Color4I.WHITE.withAlpha(30).draw(getX(), (int) sy, width, 1);
						Color4I.WHITE.withAlpha(30).draw((int) sx, getY(), 1, height);
						GlStateManager.popMatrix();
					}
				}
			}
		}
	}

	@Override
	public boolean mousePressed(MouseButton button)
	{
		if (treeGui.selectedChapter == null || !isMouseOver())
		{
			return false;
		}

		if (treeGui.movingObjects && treeGui.file.canEdit())
		{
			if (treeGui.selectedChapter != null && !button.isRight() && !treeGui.selectedObjects.isEmpty())
			{
				GuiHelper.playClickSound();

				double minX = Double.POSITIVE_INFINITY;
				double minY = Double.POSITIVE_INFINITY;

				for (Movable q : treeGui.selectedObjects)
				{
					minX = Math.min(minX, q.getX());
					minY = Math.min(minY, q.getY());
				}

				for (Movable q : treeGui.selectedObjects)
				{
					q.move(treeGui.selectedChapter, questX + (q.getX() - minX), questY + (q.getY() - minY));
				}
			}

			treeGui.movingObjects = false;
			treeGui.selectedObjects.clear();
			return true;
		}

		if (super.mousePressed(button))
		{
			return true;
		}

		boolean docked = treeGui.framed() && treeGui.viewQuestPanel.dockWidth() > 0;
		if (!docked && !treeGui.viewQuestPanel.hidePanel && treeGui.getViewedQuest() != null)
		{
			treeGui.closeQuest();
			return true;
		}

		if (button.isLeft() && isMouseOver())
		{
			treeGui.prevMouseX = getMouseX();
			treeGui.prevMouseY = getMouseY();
			treeGui.grabbed = 1;
			return true;
		}

		if (button.isRight() && treeGui.file.canEdit())
		{
			GuiHelper.playClickSound();
			List<ContextMenuItem> contextMenu = new ArrayList<>();
			double qx = questX;
			double qy = questY;

			for (TaskType type : TaskType.getCreatableTypes())
			{
				contextMenu.add(new ContextMenuItem(type.getDisplayName(), type.getIcon(), () -> {
					GuiHelper.playClickSound();
					type.getGuiProvider().openCreationGui(this, new Quest(treeGui.selectedChapter), task -> new MessageCreateTaskAt(treeGui.selectedChapter, qx, qy, task).sendToServer());
				}));
			}

			for (String kind : new String[]{"image","video","text","anchor","line","entity"})
            {
                contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.canvas."+kind),GuiIcons.ART,()->{
                    ChapterImage image = new ChapterImage(treeGui.selectedChapter);image.kind=kind;image.x=qx;image.y=qy;
                    if(kind.equals("text")){image.text=I18n.format("ftbquests.canvas.text");image.width=4;}
                    if(kind.equals("entity")){image.mediaSource="minecraft:zombie";image.width=2;image.height=3;image.layer=1;}
                    if(kind.equals("video")){image.mediaSource="local:example.mp4";image.width=6;image.height=4;image.layer=1;}
                    treeGui.selectedChapter.images.add(image);MessageEditObject.send(treeGui.selectedChapter);
                    ConfigGroup config=ConfigGroup.newGroup(FTBQuests.MOD_ID);image.getConfig(config.getGroup("chapter").getGroup("image"));
                    new com.feed_the_beast.ftblib.lib.gui.misc.GuiEditConfig(config,(group,sender)->MessageEditObject.send(treeGui.selectedChapter)).openGui();
                }));
            }
            contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.canvas.connect"),GuiIcons.ART,()->{
                var selected=new java.util.ArrayList<>(treeGui.selectedObjects);
                if(selected.size()!=2)return;
                var first=selected.get(0);var second=selected.get(1);
                ChapterImage line=new ChapterImage(treeGui.selectedChapter);line.kind="line";
                line.x=(first.getX()+second.getX())/2;line.y=(first.getY()+second.getY())/2;
                line.width=Math.max(1,Math.abs(first.getX()-second.getX()));line.height=Math.max(1,Math.abs(first.getY()-second.getY()));
                line.lineStart=first instanceof Quest?"quest:"+((Quest)first).getCodeString():"element:"+((ChapterImage)first).elementId;
                line.lineEnd=second instanceof Quest?"quest:"+((Quest)second).getCodeString():"element:"+((ChapterImage)second).elementId;
                treeGui.selectedChapter.images.add(line);MessageEditObject.send(treeGui.selectedChapter);
            }).setEnabled(treeGui.selectedObjects.size()==2));

			treeGui.openContextMenu(contextMenu);
			return true;
		}

		return false;
	}

	@Override
	public void mouseReleased(MouseButton button)
	{
		super.mouseReleased(button);
		treeGui.grabbed = 0;
	}

	@Override
	public boolean checkMouseOver(int mouseX, int mouseY)
	{
		if (!treeGui.chapterHoverPanel.widgets.isEmpty())
		{
			return false;
		}

		return super.checkMouseOver(mouseX, mouseY);
	}

	@Override
	public void updateMouseOver(int mouseX, int mouseY)
	{
		mouseOverQuest = null;
		super.updateMouseOver(mouseX, mouseY);

		for (Widget widget : widgets)
		{
			if (widget.isMouseOver() && widget instanceof ButtonQuest)
			{
				mouseOverQuest = (ButtonQuest) widget;
				break;
			}
		}
	}

	@Override
	public boolean scrollPanel(int scroll)
	{
		if (treeGui.selectedChapter != null && isMouseOver() && (treeGui.getViewedQuest() == null || treeGui.viewQuestPanel.dockWidth() > 0))
		{
			treeGui.addZoom(scroll);
			return true;
		}

		return false;
	}
}
