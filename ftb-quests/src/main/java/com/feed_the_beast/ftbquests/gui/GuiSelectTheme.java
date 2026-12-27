package com.feed_the_beast.ftbquests.gui;

import com.feed_the_beast.ftblib.lib.gui.GuiBase;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.GuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.PanelScrollBar;
import com.feed_the_beast.ftblib.lib.gui.SimpleTextButton;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.gui.WidgetLayout;
import com.feed_the_beast.ftblib.lib.gui.WidgetType;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.client.VisualConfig;
import com.feed_the_beast.ftbquests.client.VisualSettings;
import com.feed_the_beast.ftbquests.gui.tree.GuiQuestTree;
import com.feed_the_beast.ftbquests.net.edit.MessageEditBookTheme;
import com.feed_the_beast.ftbquests.quest.theme.BookThemeSettings;
import com.feed_the_beast.ftbquests.quest.theme.QuestTheme;
import com.feed_the_beast.ftbquests.quest.theme.ThemeLoader;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.util.List;

public final class GuiSelectTheme extends GuiBase
{
	private static final int ROW_HEIGHT = 24;
	private static final WidgetLayout ROWS = new WidgetLayout.Vertical(0, 3, 0);
	private final Panel choices;
	private final GuiQuestTree book;
	private final PanelScrollBar scroll;
	private final SimpleTextButton reload;
	private final SimpleTextButton close;
	private final SimpleTextButton editDefault;
	private final SimpleTextButton lock;
	private final SimpleTextButton save;
	private BookThemeSettings shown;
	private BookThemeSettings expected;
	private BookThemeSettings draft;

	public GuiSelectTheme(GuiQuestTree tree)
	{
		book = tree;
		choices = new Panel(this)
		{
			@Override public void addWidgets() { addChoices(this); }
			@Override public void alignWidgets()
			{
				int content = align(ROWS);
				for (Widget row : widgets) row.setWidth(this.width);
				scroll.setMaxValue(Math.max(content, height));
			}
		};
		scroll = new PanelScrollBar(this, choices)
		{
			@Override public boolean shouldDraw() { return getMaxValue() > 0; }
			@Override public boolean isEnabled() { return getMaxValue() > 0; }
		};
		scroll.setScrollStep(ROW_HEIGHT + 3);
		reload = footer(I18n.format("ftbquests.gui.reload_theme"), ThemeProperties.RELOAD_ICON.get(), () -> {
			VisualSettings.reloadThemes();
			initGui();
		});
		close = footer(I18n.format("gui.close"), Icon.EMPTY, () -> closeGui(true));
		editDefault = footer(I18n.format("ftbquests.theme.edit_default"), Icon.EMPTY, () -> {
			if (!book.file.canEdit()) return;
			expected = draft = book.file.bookTheme;
			choices.setScrollY(0);
			initGui();
		});
		lock = new SimpleTextButton(this, "", Icon.EMPTY)
		{
			@Override public void onClicked(MouseButton button)
			{
				if (!button.isLeft() || !book.file.canEdit() || draft == null) return;
				GuiHelper.playClickSound();
				String id = draft.defaultId().isEmpty() ? ThemeLoader.getConfiguredDefaultId() : draft.defaultId();
				draft = new BookThemeSettings(id, !draft.locked());
				initGui();
			}

			@Override public void addMouseOverText(List<String> list)
			{
				super.addMouseOverText(list);
				list.add(I18n.format("ftbquests.theme.lock_help"));
			}
		};
		save = footer(I18n.format("ftbquests.theme.save_default"), Icon.EMPTY, () -> {
			if (book.file.canEdit() && draft != null && !draft.equals(expected))
			{
				new MessageEditBookTheme(expected, draft).sendToServer();
			}
			closeGui(true);
		});
	}

	private SimpleTextButton footer(String title, Icon icon, Runnable action)
	{
		return new SimpleTextButton(this, title, icon)
		{
			@Override public void onClicked(MouseButton button)
			{
				if (!button.isLeft()) return;
				GuiHelper.playClickSound();
				action.run();
			}
			@Override public boolean renderTitleInCenter() { return true; }
		};
	}

	@Override public boolean onInit()
	{
		shown = book.file.bookTheme;
		int rows = draft == null && shown.locked() ? 1 : ThemeLoader.getThemeIds().size() + 1;
		if (missingDraftTheme()) rows++;
		int content = rows * (ROW_HEIGHT + 3) - 3;
		setSize(Math.min(272, getScreen().getScaledWidth() - 16), Math.min(content + choicesTop() + 29, getScreen().getScaledHeight() - 16));
		return true;
	}

	private int choicesTop() { return draft == null ? 26 : 50; }

	private boolean missingDraftTheme()
	{
		return draft != null && !draft.defaultId().isEmpty() && !ThemeLoader.getThemeIds().contains(draft.defaultId());
	}

	@Override public void tick()
	{
		if (!ClientQuestFile.exists() || book != ClientQuestFile.INSTANCE.questTreeGui)
		{
			closeGui(false);
			return;
		}
		if (!shown.equals(book.file.bookTheme)) initGui();
		super.tick();
	}

	@Override public void addWidgets()
	{
		add(choices);
		add(scroll);
		add(reload);
		close.setTitle(I18n.format(draft == null ? "gui.close" : "gui.cancel"));
		add(close);
		if (draft != null)
		{
			lock.setTitle(I18n.format(draft.locked() ? "ftbquests.theme.unlock_default" : "ftbquests.theme.lock_default"));
			lock.setIcon(draft.locked() ? GuiIcons.LOCK : GuiIcons.LOCK_OPEN);
			add(lock);
			add(save);
		}
		else if (book.file.canEdit()) add(editDefault);
	}

	@Override public void alignWidgets()
	{
		int top = choicesTop();
		choices.setPosAndSize(8, top, width - 22, height - top - 29);
		choices.alignWidgets();
		scroll.setPosAndSize(width - 11, top, 4, choices.height);
		int reloadWidth = Math.min(104, (width - 24) * 2 / 5);
		int closeWidth = Math.min(58, (width - 24) / 4);
		int remaining = width - 24 - reloadWidth - closeWidth;
		int footerY = height - 23;
		reload.setPosAndSize(8, footerY, reloadWidth, 16);
		if (draft != null)
		{
			lock.setPosAndSize(8, 26, width - 16, 18);
			close.setPosAndSize(12 + reloadWidth, footerY, closeWidth, 16);
			save.setPosAndSize(width - 8 - remaining, footerY, remaining, 16);
		}
		else
		{
			editDefault.setPosAndSize(width - 12 - closeWidth - remaining, footerY, remaining, 16);
			close.setPosAndSize(width - 8 - closeWidth, footerY, closeWidth, 16);
		}
	}

	@Override public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		ThemeProperties.EDITOR_BACKGROUND.get().draw(x, y, w, h);
		Color4I border = ThemeProperties.WIDGET_BORDER.get();
		GuiHelper.drawHollowRect(x, y, w, h, border, true);
		String title = draft != null ? "ftbquests.theme.book_default" : shown.locked() ? "ftbquests.theme.locked_title" : "ftbquests.theme.choose";
		(shown.locked() && draft == null ? GuiIcons.LOCK : ThemeProperties.BOOK_THEME_ICON.get()).draw(x + 8, y + 6, 12, 12);
		theme.drawString(I18n.format(title), x + 26, y + 8);
		border.draw(x + 8, y + 21, w - 16, 1);
		border.draw(x + 8, y + h - 27, w - 16, 1);
	}

	private void addChoices(Panel panel)
	{
		if (draft != null)
		{
			String configured = ThemeLoader.getConfiguredDefaultId();
			addChoice(panel, "", I18n.format("ftbquests.theme.inherit_config"), name(configured), configured, draft.defaultId().isEmpty(), true);
			if (missingDraftTheme())
			{
				addChoice(panel, draft.defaultId(), draft.defaultId(), I18n.format("ftbquests.theme.missing"), ThemeLoader.CLASSIC, true, true);
			}
			for (String id : ThemeLoader.getThemeIds()) addTheme(panel, id, id.equals(draft.defaultId()));
			return;
		}
		String active = ThemeLoader.getActiveId();
		String packDefault = ThemeLoader.getDefaultId();
		if (shown.locked())
		{
			String subtitle = packDefault.equals(shown.defaultId()) ? packDefault : I18n.format("ftbquests.theme.missing_id", shown.defaultId());
			addChoice(panel, shown.defaultId(), name(packDefault), subtitle, packDefault, true, false);
			return;
		}
		addChoice(panel, "", I18n.format("ftbquests.theme.use_default"), name(packDefault), packDefault, VisualConfig.theme.isBlank(), true);
		for (String id : ThemeLoader.getThemeIds())
		{
			addTheme(panel, id, !VisualConfig.theme.isBlank() && id.equals(active));
		}
	}

	private void addTheme(Panel panel, String id, boolean selected)
	{
		String name = name(id);
		addChoice(panel, id, name, name.equals(id) ? "" : id, id, selected, true);
	}

	private static String name(String id)
	{
		String name = ThemeLoader.getDisplayName(id);
		return I18n.hasKey(name) ? I18n.format(name) : name;
	}

	private void addChoice(Panel panel, String id, String title, String subtitle, String preview, boolean selected, boolean selectable)
	{
		QuestTheme style = ThemeLoader.createTheme(preview);
		Color4I canvas = style.get(ThemeProperties.CANVAS_GRADIENT_BOTTOM);
		Color4I surface = style.get(ThemeProperties.WIDGET_BORDER);
		Color4I accent = style.get(ThemeProperties.PROGRESS_FILL);
		panel.add(new SimpleTextButton(panel, title, Icon.EMPTY)
		{
			{ setHeight(ROW_HEIGHT); }
			@Override public boolean isEnabled() { return selectable; }

			@Override public void draw(Theme theme, int x, int y, int w, int h)
			{
				WidgetType type = selected ? WidgetType.MOUSE_OVER : getWidgetType();
				theme.drawButton(x, y, w, h, type);
				if (selected) ThemeProperties.CHECK_ICON.get().draw(x + 5, y + 7, 10, 10);
				int labelWidth = Math.max(1, w - 63);
				String label = theme.trimStringToWidth(getTitle(), labelWidth);
				theme.drawString(label, x + 20, y + (subtitle.isEmpty() ? 8 : 4), theme.getContentColor(type), 0);
				theme.drawString(theme.trimStringToWidth(subtitle, labelWidth), x + 20, y + 14, ThemeProperties.DISABLED_TEXT_COLOR.get(), 0);
				int previewX = x + w - 38;
				surface.draw(previewX, y + 5, 32, 14);
				(canvas.alphai() == 0 ? Color4I.GRAY : canvas).draw(previewX + 6, y + 6, 24, 12);
				accent.draw(previewX + 10, y + 9, 3, 3);
				accent.withAlpha(130).draw(previewX + 13, y + 10, 7, 1);
				accent.draw(previewX + 20, y + 9, 3, 3);
				if (selected) ThemeProperties.ACCENT_COLOR.get().draw(x + 1, y + 3, 1, h - 6);
			}

			@Override public void addMouseOverText(List<String> list)
			{
				if (getGui().getTheme().getStringWidth(title) > width - 63 || id.isEmpty()) list.add(title);
				if (id.isEmpty() && draft == null) list.add(I18n.format("ftbquests.theme.follow_default"));
				else if (getGui().getTheme().getStringWidth(subtitle) > width - 63) list.add(subtitle);
			}

			@Override public void onClicked(MouseButton button)
			{
				if (!button.isLeft() || !selectable) return;
				if (draft != null)
				{
					if (!book.file.canEdit()) return;
					GuiHelper.playClickSound();
					draft = id.isEmpty() ? BookThemeSettings.INHERIT : new BookThemeSettings(id, draft.locked());
					initGui();
					return;
				}
				if (ThemeLoader.isLocked()) return;
				GuiHelper.playClickSound();
				VisualSettings.selectTheme(id);
				closeGui(true);
			}
		});
	}

	@Override public Theme getTheme() { return FTBQuestsTheme.INSTANCE; }

	@Override public GuiScreen getWrapper()
	{
		return new GuiWrapper(this)
		{
			@Override public void drawDefaultBackground()
			{
				if (book.width != width || book.height != height) book.initGui();
				book.updateGui(-1, -1, GuiSelectTheme.this.getPartialTicks());
				GuiHelper.setupDrawing();
				QuestTheme.currentObject = book.selectedChapter;
				try
				{
					Theme theme = book.getTheme();
					book.draw(theme, book.getX(), book.getY(), book.width, book.height);
					book.drawForeground(theme, book.getX(), book.getY(), book.width, book.height);
				}
				finally
				{
					QuestTheme.currentObject = null;
				}
				GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
				Color4I.rgba(0xBD091019).draw(0, 0, width, height);
				GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
			}

			@Override public void onGuiClosed()
			{
				try { super.onGuiClosed(); }
				finally { book.panelTransition.close(); }
			}
		};
	}
}
