package com.feed_the_beast.ftbquests.quest.theme.property;

import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * @author LatvianModder
 */
public interface ThemeProperties
{
	//Main GUI
	IconProperty BACKGROUND = new IconProperty("background");
	StringProperty BOOK_LAYOUT = new StringProperty("book_layout");
	IconProperty BOOK_TOOLBAR = new IconProperty("book_toolbar");
	IconProperty BOOK_BACK_ICON = new IconProperty("book_back_icon");
	IconProperty BOOK_SEARCH_ICON = new IconProperty("book_search_icon");
	IconProperty BOOK_THEME_ICON = new IconProperty("book_theme_icon");
	IconProperty ZOOM_OUT_ICON = new IconProperty("zoom_out_icon");
	IconProperty ZOOM_FIT_ICON = new IconProperty("zoom_fit_icon");
	IconProperty ZOOM_IN_ICON = new IconProperty("zoom_in_icon");
	StringProperty EXTRA_QUEST_SHAPES = new StringProperty("extra_quest_shapes");
	IconProperty CANVAS_BACKGROUND = new IconProperty("canvas_background");
	DoubleProperty CANVAS_IMAGE_ASPECT = new DoubleProperty("canvas_image_aspect", 0D, 4D);
	ColorProperty CANVAS_SHADE = new ColorProperty("canvas_shade");
	IconProperty CANVAS_MAP = new IconProperty("canvas_map");
	DoubleProperty CANVAS_MAP_X = new DoubleProperty("canvas_map_x", -10000, 10000);
	DoubleProperty CANVAS_MAP_Y = new DoubleProperty("canvas_map_y", -10000, 10000);
	DoubleProperty CANVAS_MAP_WIDTH = new DoubleProperty("canvas_map_width", .1D, 800D);
	DoubleProperty CANVAS_MAP_HEIGHT = new DoubleProperty("canvas_map_height", .1D, 800D);
	ColorProperty CANVAS_GRADIENT_TOP = new ColorProperty("canvas_gradient_top");
	ColorProperty CANVAS_GRADIENT_BOTTOM = new ColorProperty("canvas_gradient_bottom");
	IntProperty CANVAS_GRID_SPACING = new IntProperty("canvas_grid_spacing", 0, 128);
	StringProperty CANVAS_GRID_STYLE = new StringProperty("canvas_grid_style");
	ColorProperty CANVAS_GRID_COLOR = new ColorProperty("canvas_grid_color");
	IconProperty NAVIGATION_BACKGROUND = new IconProperty("navigation_background");
	IntProperty CHAPTER_SIDEBAR_WIDTH = new IntProperty("chapter_sidebar_width", 20, 260);
	IntProperty CHAPTER_ROW_HEIGHT = new IntProperty("chapter_row_height", 18, 38);
	IntProperty CHAPTER_HEADER_HEIGHT = new IntProperty("chapter_header_height", 0, 36);
	IconProperty CHAPTER_HEADER = new IconProperty("chapter_header");
	IconProperty CHAPTER_PROGRESS_CARD = new IconProperty("chapter_progress_card");
	IconProperty CHAPTER_ROW = new IconProperty("chapter_row");
	IconProperty CHAPTER_SELECTED = new IconProperty("chapter_selected");
	ColorProperty PROGRESS_TRACK = new ColorProperty("progress_track");
	ColorProperty PROGRESS_FILL = new ColorProperty("progress_fill");

	//Text Color
	ColorProperty TEXT_COLOR = new ColorProperty("text_color");
	ColorProperty HOVER_TEXT_COLOR = new ColorProperty("hover_text_color");
	ColorProperty DISABLED_TEXT_COLOR = new ColorProperty("disabled_text_color");
	ColorProperty ACCENT_COLOR = new ColorProperty("accent_color");

	//Widgets
	ColorProperty WIDGET_BORDER = new ColorProperty("widget_border");
	ColorProperty WIDGET_BACKGROUND = new ColorProperty("widget_background");
	ColorProperty SYMBOL_IN = new ColorProperty("symbol_in");
	ColorProperty SYMBOL_OUT = new ColorProperty("symbol_out");

	IconProperty BUTTON = new IconProperty("button");
	IconProperty PANEL = new IconProperty("panel");
	IconProperty DISABLED_BUTTON = new IconProperty("disabled_button");
	IconProperty HOVER_BUTTON = new IconProperty("hover_button");
	IconProperty CONTEXT_MENU = new IconProperty("context_menu");
	IconProperty SCROLL_BAR_BACKGROUND = new IconProperty("scroll_bar_background");
	IconProperty SCROLL_BAR = new IconProperty("scroll_bar");
	IconProperty CONTAINER_SLOT = new IconProperty("container_slot");
	IconProperty TEXT_BOX = new IconProperty("text_box");
	IconProperty EDITOR_BACKGROUND = new IconProperty("editor_background");
	IconProperty EDITOR_PREVIEW_BACKGROUND = new IconProperty("editor_preview_background");
	ColorProperty EDITOR_SELECTION_COLOR = new ColorProperty("editor_selection_color");

	//Icons
	IconProperty CHECK_ICON = new IconProperty("check_icon", new Icon()
	{
		@Override
		public void draw(int x, int y, int w, int h)
		{
			GlStateManager.disableTexture2D();
			Tessellator tessellator = Tessellator.getInstance();
			BufferBuilder buffer = tessellator.getBuffer();
			buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

			double dw = w / 16D;
			double dh = h / 16D;

			Color4I out = ThemeProperties.SYMBOL_OUT.get();
			int r = out.redi();
			int g = out.greeni();
			int b = out.bluei();
			int a = out.alphai();

			buffer.pos(x + dw * 0, y + dh * 8, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 14, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 8, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 3, y + dh * 5, 0).color(r, g, b, a).endVertex();

			buffer.pos(x + dw * 6, y + dh * 8, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 14, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 16, y + dh * 4, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 13, y + dh * 1, 0).color(r, g, b, a).endVertex();

			Color4I in = ThemeProperties.SYMBOL_IN.get();
			r = in.redi();
			g = in.greeni();
			b = in.bluei();
			a = in.alphai();

			buffer.pos(x + dw * 0 + dw, y + dh * 8, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 14 - dh, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 8 + dh, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 3, y + dh * 5 + dh, 0).color(r, g, b, a).endVertex();

			buffer.pos(x + dw * 6, y + dh * 8 + dh, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 14 - dh, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 16 - dw, y + dh * 4, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 13, y + dh * 1 + dh, 0).color(r, g, b, a).endVertex();

			tessellator.draw();
			GlStateManager.enableTexture2D();
		}

		public int hashCode()
		{
			return 1;
		}

		public boolean equals(Object o)
		{
			return o == this;
		}
	});

	IconProperty ADD_ICON = new IconProperty("add_icon", new Icon()
	{
		@Override
		public void draw(int x, int y, int w, int h)
		{
			GlStateManager.disableTexture2D();
			Tessellator tessellator = Tessellator.getInstance();
			BufferBuilder buffer = tessellator.getBuffer();
			buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

			double dw = w / 16D;
			double dh = h / 16D;

			Color4I out = ThemeProperties.SYMBOL_OUT.get();
			int r = out.redi();
			int g = out.greeni();
			int b = out.bluei();
			int a = out.alphai();

			buffer.pos(x + dw * 6, y + dh * 2, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 6, y + dh * 14, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 10, y + dh * 14, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 10, y + dh * 2, 0).color(r, g, b, a).endVertex();

			buffer.pos(x + dw * 2, y + dh * 6, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 2, y + dh * 10, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 14, y + dh * 10, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 14, y + dh * 6, 0).color(r, g, b, a).endVertex();

			Color4I in = ThemeProperties.SYMBOL_IN.get();
			r = in.redi();
			g = in.greeni();
			b = in.bluei();
			a = in.alphai();

			buffer.pos(x + dw * 7, y + dh * 3, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 7, y + dh * 13, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 9, y + dh * 13, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 9, y + dh * 3, 0).color(r, g, b, a).endVertex();

			buffer.pos(x + dw * 3, y + dh * 7, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 3, y + dh * 9, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 13, y + dh * 9, 0).color(r, g, b, a).endVertex();
			buffer.pos(x + dw * 13, y + dh * 7, 0).color(r, g, b, a).endVertex();

			tessellator.draw();
			GlStateManager.enableTexture2D();
		}

		public int hashCode()
		{
			return 1;
		}

		public boolean equals(Object o)
		{
			return o == this;
		}
	});

	IconProperty ALERT_ICON = new IconProperty("alert_icon");
	IconProperty SUPPORT_ICON = new IconProperty("support_icon");
	IconProperty WIKI_ICON = new IconProperty("wiki_icon");
	StringProperty WIKI_URL = new StringProperty("wiki_url");
	IconProperty PIN_ICON_ON = new IconProperty("pin_icon_on");
	IconProperty PIN_ICON_OFF = new IconProperty("pin_icon_off");
	IconProperty SETTINGS_ICON = new IconProperty("settings_icon");
	IconProperty CLOSE_ICON = new IconProperty("close_icon");
	IconProperty EMERGENCY_ITEMS_ICON = new IconProperty("emergency_items_icon");
	IconProperty GUIDE_ICON = new IconProperty("guide_icon");
	IconProperty COLLECT_REWARDS_ICON = new IconProperty("collect_rewards_icon");
	IconProperty REWARD_TABLE_ICON = new IconProperty("reward_table_icon");
	IconProperty SHOP_ICON = new IconProperty("shop_icon");
	IconProperty DELETE_ICON = new IconProperty("delete_icon");
	IconProperty RELOAD_ICON = new IconProperty("reload_icon");
	IconProperty DOWNLOAD_ICON = new IconProperty("download_icon");
	IconProperty EDIT_ICON = new IconProperty("edit_icon");
	IconProperty MOVE_UP_ICON = new IconProperty("move_up_icon");
	IconProperty MOVE_DOWN_ICON = new IconProperty("move_down_icon");

	//Quest window
	IconProperty ICON = new IconProperty("icon");
	IntProperty FULL_SCREEN_QUEST = new IntProperty("full_screen_quest", 0, 1);
	ColorProperty TASKS_TEXT_COLOR = new ColorProperty("tasks_text_color");
	ColorProperty REWARDS_TEXT_COLOR = new ColorProperty("rewards_text_color");
	IconProperty QUEST_VIEW_BACKGROUND = new IconProperty("quest_view_background");
	IconProperty QUEST_VIEW_HEADER = new IconProperty("quest_view_header");
	StringProperty QUEST_VIEW_PLACEMENT = new StringProperty("quest_view_placement");
	IntProperty QUEST_VIEW_WIDTH = new IntProperty("quest_view_width", 152, 360);
	ColorProperty QUEST_VIEW_SCRIM = new ColorProperty("quest_view_scrim");
	ColorProperty QUEST_VIEW_BORDER = new ColorProperty("quest_view_border");
	ColorProperty QUEST_VIEW_TITLE = new ColorProperty("quest_view_title");
	ColorProperty QUEST_NODE_FILL = new ColorProperty("quest_node_fill");
	DoubleProperty QUEST_NODE_SCALE = new DoubleProperty("quest_node_scale", .45D, 1.25D);
	IconProperty QUEST_LOCK_ICON = new IconProperty("quest_lock_icon");
	ColorProperty QUEST_NODE_INSET = new ColorProperty("quest_node_inset");
	ColorProperty QUEST_NODE_BORDER = new ColorProperty("quest_node_border");
	ColorProperty QUEST_LOCKED_BORDER = new ColorProperty("quest_locked_border");
	ColorProperty QUEST_LOCKED_OVERLAY = new ColorProperty("quest_locked_overlay");
	ColorProperty QUEST_SELECTED_COLOR = new ColorProperty("quest_selected_color");
	ColorProperty QUEST_HOVER_COLOR = new ColorProperty("quest_hover_color");
	ColorProperty QUEST_COMPLETED_COLOR = new ColorProperty("quest_completed_color");
	ColorProperty QUEST_STARTED_COLOR = new ColorProperty("quest_started_color");
	IconProperty DEPENDENCY_LINE_TEXTURE = new IconProperty("dependency_line_texture");
	StringProperty DEPENDENCY_LINE_STYLE = new StringProperty("dependency_line_style");
	ColorProperty DEPENDENCY_LINE_COMPLETED_COLOR = new ColorProperty("dependency_line_completed_color");
	ColorProperty DEPENDENCY_LINE_REQUIRES_COLOR = new ColorProperty("dependency_line_requires_color");
	ColorProperty DEPENDENCY_LINE_REQUIRED_FOR_COLOR = new ColorProperty("dependency_line_required_for_color");
	ColorProperty DEPENDENCY_LINE_AVAILABLE_COLOR = new ColorProperty("dependency_line_available_color");
	ColorProperty DEPENDENCY_LINE_LOCKED_COLOR = new ColorProperty("dependency_line_locked_color");
	DoubleProperty DEPENDENCY_LINE_SELECTED_SPEED = new DoubleProperty("dependency_line_selected_speed", 0D, 1000D);
	DoubleProperty DEPENDENCY_LINE_UNSELECTED_SPEED = new DoubleProperty("dependency_line_unselected_speed", 0D, 1000D);
	DoubleProperty DEPENDENCY_LINE_THICKNESS = new DoubleProperty("dependency_line_thickness", 0D, 3D);
	DoubleProperty QUEST_SPACING = new DoubleProperty("quest_spacing", 0D, 8D);
	DoubleProperty PINNED_QUEST_SIZE = new DoubleProperty("pinned_quest_size", 0D, 3D);
}
