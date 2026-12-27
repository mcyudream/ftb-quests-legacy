package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.icon.ImageIcon;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

final class QuestCanvasBackground
{
	private QuestCanvasBackground() {}

	static void draw(@Nullable Chapter chapter, int x, int y, int w, int h)
	{
		if (w <= 0 || h <= 0) return;
		Color4I top = ThemeProperties.CANVAS_GRADIENT_TOP.get(chapter);
		Color4I bottom = ThemeProperties.CANVAS_GRADIENT_BOTTOM.get(chapter);
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.getBuffer();
		if (top.alphai() > 0 || bottom.alphai() > 0)
		{
			GuiHelper.setupDrawing();
			GlStateManager.disableAlpha();
			GlStateManager.disableTexture2D();
			GlStateManager.shadeModel(GL11.GL_SMOOTH);
			buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
			vertex(buffer, x, y + h, bottom);
			vertex(buffer, x + w, y + h, bottom);
			vertex(buffer, x + w, y, top);
			vertex(buffer, x, y, top);
			tessellator.draw();
			GlStateManager.shadeModel(GL11.GL_FLAT);
			GlStateManager.enableTexture2D();
		}
		Icon artwork = ThemeProperties.CANVAS_BACKGROUND.get(chapter);
		double aspect = ThemeProperties.CANVAS_IMAGE_ASPECT.get(chapter);
		if (aspect > 0 && artwork instanceof ImageIcon image)
		{
			double area = w / (double) h;
			double u = Math.min(1, area / aspect) / 2;
			double v = Math.min(1, aspect / area) / 2;
			image.withUV(.5 - u, .5 - v, .5 + u, .5 + v).draw(x, y, w, h);
		}
		else artwork.draw(x, y, w, h);
		Color4I shade = ThemeProperties.CANVAS_SHADE.get(chapter);
		if (shade.alphai() > 0) shade.draw(x, y, w, h);

		int spacing = ThemeProperties.CANVAS_GRID_SPACING.get(chapter);
		Color4I grid = ThemeProperties.CANVAS_GRID_COLOR.get(chapter);
		if (spacing == 0 || grid.alphai() == 0) return;
		spacing = Math.max(6, spacing);
		GuiHelper.setupDrawing();
		GlStateManager.disableAlpha();
		GlStateManager.disableTexture2D();
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
		if (ThemeProperties.CANVAS_GRID_STYLE.get(chapter).equalsIgnoreCase("dots"))
		{
			for (int px = x + spacing / 2; px < x + w; px += spacing)
			{
				for (int py = y + spacing / 2; py < y + h; py += spacing) rect(buffer, px, py, 1, 1, grid);
			}
		}
		else
		{
			Color4I fine = grid.withAlpha(grid.alphai() / 2);
			for (int px = spacing; px < w; px += spacing) rect(buffer, x + px, y, 1, h, px % (spacing * 4) == 0 ? grid : fine);
			for (int py = spacing; py < h; py += spacing) rect(buffer, x, y + py, w, 1, py % (spacing * 4) == 0 ? grid : fine);
			for (int px = spacing; px + 1 < w; px += spacing)
			{
				for (int py = spacing; py + 1 < h; py += spacing) rect(buffer, x + px, y + py, 1, 1, grid);
			}
		}
		tessellator.draw();
		GlStateManager.enableTexture2D();
	}

	private static void rect(BufferBuilder buffer, int x, int y, int w, int h, Color4I color)
	{
		vertex(buffer, x, y + h, color);
		vertex(buffer, x + w, y + h, color);
		vertex(buffer, x + w, y, color);
		vertex(buffer, x, y, color);
	}

	private static void vertex(BufferBuilder buffer, int x, int y, Color4I color)
	{
		buffer.pos(x, y, 0).color(color.redi(), color.greeni(), color.bluei(), color.alphai()).endVertex();
	}
}
