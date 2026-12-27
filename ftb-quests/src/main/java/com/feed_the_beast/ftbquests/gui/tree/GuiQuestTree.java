package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.config.ConfigBoolean;
import com.feed_the_beast.ftblib.lib.config.ConfigGroup;
import com.feed_the_beast.ftblib.lib.config.ConfigValueInstance;
import com.feed_the_beast.ftblib.lib.config.IIteratingConfig;
import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiBase;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.GuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.IOpenableGui;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.math.MathUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.client.CanvasMedia;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.client.ShaderBackground;
import com.feed_the_beast.ftbquests.gui.FTBQuestsTheme;
import com.feed_the_beast.ftbquests.gui.GuiSelectQuestObject;
import com.feed_the_beast.ftbquests.net.edit.MessageChangeProgress;
import com.feed_the_beast.ftbquests.net.edit.MessageEditObject;
import com.feed_the_beast.ftbquests.quest.ChangeProgress;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Movable;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestObject;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.QuestObjectType;
import com.feed_the_beast.ftbquests.quest.reward.RandomReward;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.theme.QuestTheme;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import com.feed_the_beast.ftbquests.util.ConfigQuestObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.toasts.SystemToast;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.input.Keyboard;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class GuiQuestTree extends GuiBase
{
	static final int FRAME = 6, TOOLBAR_Y = 5, TOOLBAR_HEIGHT = 22, BODY_Y = 33, GAP = 5;
	public final ClientQuestFile file;
	public double scrollWidth, scrollHeight;
	public int prevMouseX, prevMouseY, grabbed;
	public Chapter selectedChapter;
	public final List<Movable> selectedObjects;
	public final PanelChapters chapterPanel;
	public final PanelQuests questPanel;
	public final PanelOtherButtonsBottom otherButtonsBottomPanel;
	public final PanelOtherButtonsTop otherButtonsTopPanel;
	public final PanelChapterHover chapterHoverPanel;
	public final PanelViewQuest viewQuestPanel;
	private final PanelBookToolbar bookToolbar;
	private final PanelCanvasControls canvasControls;
	public final com.feed_the_beast.ftbquests.client.PanelTransition panelTransition = new com.feed_the_beast.ftbquests.client.PanelTransition();
	public boolean movingObjects = false;
	public int zoom = 16;
	private double renderedZoom = 16;
	private final com.feed_the_beast.ftbquests.client.Easing zoomEasing = new com.feed_the_beast.ftbquests.client.Easing(16);
	public long lastShiftPress = 0L;
	public static boolean grid = false;
	private boolean initialized;

	public GuiQuestTree(ClientQuestFile q)
	{
		file = q;
		selectedObjects = new ArrayList<>();

		chapterPanel = new PanelChapters(this);
		selectedChapter = file.chapters.isEmpty() ? null : file.chapters.get(0);

		questPanel = new PanelQuests(this);
		otherButtonsBottomPanel = new PanelOtherButtonsBottom(this);
		otherButtonsTopPanel = new PanelOtherButtonsTop(this);
		chapterHoverPanel = new PanelChapterHover(this);
		viewQuestPanel = new PanelViewQuest(this);
		bookToolbar = new PanelBookToolbar(this);
		canvasControls = new PanelCanvasControls(this);

		selectChapter(null);
	}

	@Nullable
	public Quest getViewedQuest()
	{
		return viewQuestPanel.isClosing() ? null : viewQuestPanel.quest;
	}

	@Override
	public void addWidgets()
	{
		QuestTheme.currentObject = selectedChapter;
		add(chapterPanel);
		add(questPanel);
		if (framed())
		{
			add(canvasControls);
			add(bookToolbar);
		}
		add(otherButtonsBottomPanel);
		add(otherButtonsTopPanel);
		add(chapterHoverPanel);
		add(viewQuestPanel);
	}

	@Override
	public void alignWidgets()
	{
		QuestTheme.currentObject = selectedChapter;
		otherButtonsBottomPanel.alignWidgets();
		otherButtonsTopPanel.alignWidgets();
		chapterPanel.alignWidgets();
		if (framed())
		{
			bookToolbar.alignWidgets();
			canvasControls.alignWidgets();
		}
	}

	@Override
	public boolean onInit()
	{
		//Keyboard.enableRepeatEvents(true);
		return setFullscreen();
	}

	@Override
	public void onPostInit()
	{
		initialized = true;
		chapterPanel.reveal(selectedChapter);
	}

	public void refreshTheme()
	{
		if (!initialized) return;
		if (contextMenu != null) openContextMenu((Panel) null);
		QuestTheme.currentObject = selectedChapter;
		try
		{
			chapterPanel.refreshWidgets();
			chapterPanel.reveal(selectedChapter);
			chapterHoverPanel.reset();
			otherButtonsTopPanel.refreshWidgets();
			otherButtonsBottomPanel.refreshWidgets();
			questPanel.refreshForEdit();
			viewQuestPanel.refreshWidgets();
			refreshWidgets();
		}
		finally
		{
			QuestTheme.currentObject = null;
		}
	}

	@Override
	public void onClosed()
	{
		selectedObjects.clear();
		try { super.onClosed(); }
		finally { panelTransition.close(); }
		//Keyboard.enableRepeatEvents(false);
	}

	@Override
	public GuiScreen getWrapper()
	{
		return new GuiWrapper(this)
		{
			@Override public void onGuiClosed()
			{
				// External screens (settings, Ponder, inventory) bypass GuiBase.closeGui.
				// Release GPU resources while retaining the book state for the return path.
				try { super.onGuiClosed(); }
				finally
				{
					panelTransition.close();
					QuestTheme.currentObject = null;
				}
			}
		};
	}

	public void selectChapter(@Nullable Chapter chapter)
	{
		if (selectedChapter != chapter)
		{
			//movingQuests = false;
			viewQuestPanel.closeQuest(false);
			selectedChapter = chapter;
			questPanel.refreshWidgets();
			questPanel.resetScroll();
			if (initialized) chapterPanel.reveal(chapter);
		}
	}

	public void viewQuest(Quest quest)
	{
		if (!file.canEdit() && quest.hideDetailsUntilStartable() && (file.self == null || !quest.areDependenciesComplete(file.self))) return;
		//selectedQuests.clear();

		if (viewQuestPanel.quest != quest || viewQuestPanel.isClosing())
		{
			viewQuestPanel.showQuest(quest);
			if (framed() && viewQuestPanel.dockWidth() > 0)
			{
				questPanel.alignWidgets();
				questPanel.reveal(quest);
			}
		}
	}

	@Override
	public boolean onClosedByKey(int key)
	{
		if (super.onClosedByKey(key))
		{
			if (getViewedQuest() != null)
			{
				closeQuest();
				return false;
			}

			return true;
		}

		return false;
	}

	@Override
	public void onBack()
	{
		if (getViewedQuest() != null)
		{
			closeQuest();
		}
		else
		{
			super.onBack();
		}
	}

	public void closeQuest()
	{
		//selectedQuests.clear();

		viewQuestPanel.closeQuest(true);
	}

	public void toggleSelected(Movable movable)
	{
		viewQuestPanel.closeQuest(false);

		if (!selectedObjects.add(movable))
		{
			selectedObjects.remove(movable);
		}
	}

	public static void addObjectMenuItems(List<ContextMenuItem> contextMenu, IOpenableGui gui, QuestObjectBase object)
	{
		ConfigGroup group = ConfigGroup.newGroup(FTBQuests.MOD_ID);
		ConfigGroup g = object.createSubGroup(group);
		object.getConfig(g);

		if (!g.getValues().isEmpty())
		{
			List<ContextMenuItem> list = new ArrayList<>();

			for (ConfigValueInstance inst : g.getValues())
			{
				if (inst.getValue() instanceof IIteratingConfig)
				{
					String name = inst.getDisplayName().getFormattedText();

					if (!inst.getCanEdit())
					{
						name = TextFormatting.GRAY + name;
					}

					list.add(new ContextMenuItem(name, inst.getIcon(), null)
					{
						@Override
						public void addMouseOverText(List<String> list)
						{
							list.add(inst.getValue().getStringForGUI().getFormattedText());
						}

						@Override
						public void onClicked(Panel panel, MouseButton button)
						{
							inst.getValue().onClicked(gui, inst, button, () -> MessageEditObject.send(object));
						}

						@Override
						public void drawIcon(Theme theme, int x, int y, int w, int h)
						{
							if (inst.getValue() instanceof ConfigBoolean)
							{
								(inst.getValue().getBoolean() ? GuiIcons.ACCEPT : GuiIcons.ACCEPT_GRAY).draw(x, y, w, h);
							}
							else
							{
								super.drawIcon(theme, x, y, w, h);
							}
						}
					});
				}
			}

			if (!list.isEmpty())
			{
				list.sort(null);
				contextMenu.addAll(list);
				contextMenu.add(ContextMenuItem.SEPARATOR);
			}
		}

		contextMenu.add(new ContextMenuItem(I18n.format("selectServer.edit"), ThemeProperties.EDIT_ICON.get(), object::onEditButtonClicked));

		if (object instanceof RandomReward && !QuestObjectBase.isNull(((RandomReward) object).getTable()))
		{
			contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.reward_table.edit"), ThemeProperties.EDIT_ICON.get(), () -> ((RandomReward) object).getTable().onEditButtonClicked()));
		}

		ContextMenuItem delete = new ContextMenuItem(I18n.format("selectServer.delete"), ThemeProperties.DELETE_ICON.get(), () -> ClientQuestFile.INSTANCE.deleteObject(object.id));

		if (!isShiftKeyDown())
		{
			delete.setYesNo(I18n.format("delete_item", object.getTitle()));
		}

		contextMenu.add(delete);

		contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.reset_progress"), ThemeProperties.RELOAD_ICON.get(), () -> new MessageChangeProgress(ClientQuestFile.INSTANCE.self.getTeamUID(), object.id, isShiftKeyDown() ? ChangeProgress.RESET_DEPS : ChangeProgress.RESET).sendToServer()).setYesNo(I18n.format("ftbquests.gui.reset_progress_q")));

		if (object instanceof QuestObject)
		{
			contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.complete_instantly"), ThemeProperties.CHECK_ICON.get(), () -> new MessageChangeProgress(ClientQuestFile.INSTANCE.self.getTeamUID(), object.id, isShiftKeyDown() ? ChangeProgress.COMPLETE_DEPS : ChangeProgress.COMPLETE).sendToServer()).setYesNo(I18n.format("ftbquests.gui.complete_instantly_q")));
		}

		contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.copy_id"), ThemeProperties.WIKI_ICON.get(), () -> setClipboardString(QuestObjectBase.getCodeString(object)))
		{
			@Override
			public void addMouseOverText(List<String> list)
			{
				list.add(QuestObjectBase.getCodeString(object));
			}
		});
	}

	public static void displayError(ITextComponent error)
	{
		Minecraft.getMinecraft().getToastGui().add(new SystemToast(SystemToast.Type.TUTORIAL_HINT, new TextComponentTranslation("ftbquests.gui.error"), error));
	}

	private boolean moveSelectedQuests(double x, double y)
	{
		for (Movable movable : selectedObjects)
		{
			if (movable.getChapter() == selectedChapter)
			{
				movable.move(selectedChapter, movable.getX() + x, movable.getY() + y);
			}
		}

		return true;
	}

	@Override
	public boolean keyPressed(int key, char keyChar)
	{
		if (super.keyPressed(key, keyChar))
		{
			return true;
		}

		if (key == Keyboard.KEY_TAB)
		{
			if (selectedChapter != null && file.chapters.size() > 1)
			{
				List<Chapter> visibleChapters = file.canEdit() ? file.chapters : file.getVisibleChapters(file.self, true);

				if (!visibleChapters.isEmpty())
				{
					selectChapter(visibleChapters.get(MathUtils.mod(visibleChapters.indexOf(selectedChapter) + (isShiftKeyDown() ? -1 : 1), visibleChapters.size())));
				}
			}

			return true;
		}

		if (key == Keyboard.KEY_SPACE)
		{
			questPanel.resetScroll();
			return true;
		}

		if (key == Keyboard.KEY_R)
		{
			grid = !grid;
			return true;
		}

		if (keyChar >= '1' && keyChar <= '9')
		{
			int i = keyChar - '1';

			if (i < file.chapters.size())
			{
				selectChapter(file.chapters.get(i));
			}

			return true;
		}

		if (isCtrlKeyDown() && selectedChapter != null && file.canEdit())
		{
			if (key == Keyboard.KEY_C) { com.feed_the_beast.ftbquests.client.CanvasClipboard.copyObjects(this); return true; }
			if (key == Keyboard.KEY_V && com.feed_the_beast.ftbquests.client.CanvasClipboard.pasteObjects(this)) return true;
			if (key == Keyboard.KEY_E) { com.feed_the_beast.ftbquests.client.BulkEditor.open(this); return true; }
			if (key == Keyboard.KEY_Z || key == Keyboard.KEY_Y) { new com.feed_the_beast.ftbquests.net.edit.MessageHistory(key == Keyboard.KEY_Y || isShiftKeyDown()).sendToServer(); return true; }
			if (key == Keyboard.KEY_V && com.feed_the_beast.ftbquests.client.CanvasClipboard.pasteImage(this)) return true;
			double step;

			if (isShiftKeyDown())
			{
				step = 0.1D;
			}
			else
			{
				step = 0.5D;
			}

			switch (key)
			{
				case Keyboard.KEY_A:
					selectedObjects.addAll(selectedChapter.quests);
					return true;
				case Keyboard.KEY_D:
					selectedObjects.clear();
					return true;
				case Keyboard.KEY_DOWN:
					return moveSelectedQuests(0D, step);
				case Keyboard.KEY_UP:
					return moveSelectedQuests(0D, -step);
				case Keyboard.KEY_LEFT:
					return moveSelectedQuests(-step, 0D);
				case Keyboard.KEY_RIGHT:
					return moveSelectedQuests(step, 0D);
			}
		}

		if (key == Keyboard.KEY_LSHIFT)
		{
			long now = System.currentTimeMillis();

			if (lastShiftPress == 0L)
			{
				lastShiftPress = now;
			}
			else
			{
				if (now - lastShiftPress <= 400L)
				{
					openSearch();
				}

				lastShiftPress = 0L;
			}
		}

		return false;
	}

	void openSearch()
	{
		ConfigQuestObject choice = new ConfigQuestObject(file, 0, QuestObjectType.CHAPTER.or(QuestObjectType.QUEST));
		GuiSelectQuestObject search = new GuiSelectQuestObject(choice, this, () -> {
			QuestObjectBase object = file.getBase(choice.getObject());
			if (object instanceof Chapter chapter) selectChapter(chapter);
			else if (object instanceof Quest quest)
			{
				zoom = 20;
				selectChapter(quest.chapter);
				viewQuestPanel.hidePanel = false;
				viewQuest(quest);
				if (framed()) questPanel.scrollTo(quest.x, quest.y);
			}
		});
		search.focus();
		search.setTitle(I18n.format("gui.search_box"));
		search.openGui();
	}

	@Override
	public void tick()
	{
		if (selectedChapter != null && selectedChapter.invalid)
		{
			selectChapter(null);
		}

		if (selectedChapter == null)
		{
			List<Chapter> visible = file.getVisibleChapters(file.self, !file.canEdit());

			if (!visible.isEmpty())
			{
				selectChapter(visible.get(0));
			}
		}

		super.tick();
	}

	public double getZoom()
	{
		return renderedZoom;
	}

	public double getQuestButtonSize()
	{
		return getZoom() * 3D / 2D;
	}

	public double getQuestButtonSpacing()
	{
		return getZoom() * ThemeProperties.QUEST_SPACING.get(selectedChapter) / 4D;
	}

	public void addZoom(int up)
	{
		int z = zoom;
		zoom = MathHelper.clamp(zoom + up * 4, 4, 28);

		if (zoom != z)
		{
			grabbed = 0;
			if (file.canEdit()) animateZoom();
		}
	}

	private void animateZoom()
	{
		boolean smooth = com.feed_the_beast.ftbquests.client.VisualConfig.smoothZoom && !file.canEdit();
		if (!smooth) zoomEasing.snap(zoom);
		double value = smooth ? zoomEasing.next(zoom) : zoom;
		if (Math.abs(value - renderedZoom) < 0.0001) return;
		questPanel.updateCenter();
		double sx = questPanel.centerQuestX, sy = questPanel.centerQuestY;
		renderedZoom = value;
		questPanel.alignWidgets();
		questPanel.scrollTo(sx, sy);
	}

	int chapterWidth()
	{
		int configured = QuestTheme.instance.get(ThemeProperties.CHAPTER_SIDEBAR_WIDTH);
		int available = Math.min(configured, framed() ? width / 4 : width * 2 / 5);
		return available >= 64 ? available : 20;
	}

	int canvasTop()
	{
		return (framed() ? BODY_Y : 1) + QuestTheme.instance.get(ThemeProperties.CHAPTER_HEADER_HEIGHT);
	}

	int canvasRight()
	{
		return width - (framed() ? FRAME : otherButtonsTopPanel.width);
	}

	int canvasLeft() { return chapterWidth() + (framed() ? FRAME + GAP : 0); }
	int canvasBottom() { return height - (framed() ? FRAME : 1); }
	int chaptersTop() { return framed() ? BODY_Y + (chapterWidth() > 20 ? 46 : 2) : canvasTop(); }

	int canvasEnd()
	{
		int dock = framed() ? viewQuestPanel.dockWidth() : 0;
		return canvasRight() - (dock > 0 ? dock + GAP : 0);
	}

	boolean framed() { return QuestTheme.instance.get(ThemeProperties.BOOK_LAYOUT).equalsIgnoreCase("framed"); }

	void fitChapter()
	{
		if (selectedChapter == null) return;
		questPanel.updateMinMax();
		double spanX = Math.max(1, questPanel.questMaxX - questPanel.questMinX - 80);
		double spanY = Math.max(1, questPanel.questMaxY - questPanel.questMinY - 60);
		double scale = 1.5 + ThemeProperties.QUEST_SPACING.get(selectedChapter) / 4;
		zoom = MathHelper.clamp((int) Math.min((questPanel.width - 32) / (spanX * scale), (questPanel.height - 42) / (spanY * scale)), 4, 28);
		renderedZoom = zoom;
		zoomEasing.snap(zoom);
		questPanel.resetScroll();
	}

	@Override
	public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		animateZoom();
		QuestTheme.currentObject = selectedChapter;
		super.drawBackground(theme, x, y, w, h);
		int left = canvasLeft();
		int top = canvasTop();
		int right = canvasEnd();
		int canvasWidth = right - left;
		int canvasHeight = canvasBottom() - top;
		if (questPanel.width != canvasWidth || questPanel.height != canvasHeight)
		{
			questPanel.alignWidgets();
			if (framed()) canvasControls.alignWidgets();
		}
		int inset = framed() ? 1 : 0;
		QuestCanvasBackground.draw(selectedChapter, x + left + inset, y + top, canvasWidth - inset * 2, canvasHeight);
		if (canvasWidth > 0 && canvasHeight > 0)
		{
			ShaderBackground.draw(x + left + inset, y + top, canvasWidth - inset * 2, canvasHeight);
			if (selectedChapter != null) CanvasMedia.draw(selectedChapter.backgroundImage, x + left + inset, y + top, canvasWidth - inset * 2, canvasHeight, 255);
		}

		if (framed()) drawFramedBook(theme, x, y, left, top, right);
		else
		{
			Color4I borderColor = ThemeProperties.WIDGET_BORDER.get(selectedChapter);
			var navigation = ThemeProperties.NAVIGATION_BACKGROUND.get(selectedChapter);
			navigation.draw(x + 1, y + top, left - 2, canvasHeight);
			navigation.draw(x + right + 1, y + 1, w - right - 2, h - 2);
			if (selectedChapter != null) CanvasMedia.draw(selectedChapter.sidebarImage, x + 1, y + top, left - 2, canvasHeight, 255);
			borderColor.draw(x + left - 1, y + 1, 1, h - 2);
			borderColor.draw(x + right, y + 1, 1, h - 2);
			if (top > 1) drawChapterHeader(theme, x, y, left, top, right);
		}
		if (grabbed != 0)
		{
			int mx = getMouseX();
			int my = getMouseY();

			if (scrollWidth > questPanel.width)
			{
				questPanel.setScrollX(Math.max(Math.min(questPanel.getScrollX() + (prevMouseX - mx), scrollWidth - questPanel.width), 0));
			}
			else
			{
				questPanel.setScrollX((scrollWidth - questPanel.width) / 2);
			}

			if (scrollHeight > questPanel.height)
			{
				questPanel.setScrollY(Math.max(Math.min(questPanel.getScrollY() + (prevMouseY - my), scrollHeight - questPanel.height), 0));
			}
			else
			{
				questPanel.setScrollY((scrollHeight - questPanel.height) / 2);
			}

			prevMouseX = mx;
			prevMouseY = my;
		}
	}

	private void drawFramedBook(Theme theme, int x, int y, int left, int top, int right)
	{
		int sidebar = chapterWidth();
		int bottom = canvasBottom();
		Color4I border = ThemeProperties.WIDGET_BORDER.get();
		Color4I accent = ThemeProperties.ACCENT_COLOR.get();
		ThemeProperties.BOOK_TOOLBAR.get().draw(x + FRAME, y + TOOLBAR_Y, width - FRAME * 2, TOOLBAR_HEIGHT);
		ThemeProperties.NAVIGATION_BACKGROUND.get().draw(x + FRAME, y + BODY_Y, sidebar, bottom - BODY_Y);
		if (selectedChapter != null) CanvasMedia.draw(selectedChapter.sidebarImage, x + FRAME + 1, y + BODY_Y + 1, sidebar - 2, bottom - BODY_Y - 2, 255);
		GuiHelper.drawHollowRect(x + FRAME, y + BODY_Y, sidebar, bottom - BODY_Y, border, true);
		if (sidebar > 20)
		{
			int cardX = x + FRAME + 4;
			int cardWidth = sidebar - 8;
			int progress = file.self == null ? 0 : file.getRelativeProgress(file.self);
			String percentage = progress + "%";
			int labelWidth = theme.getStringWidth(percentage);
			ThemeProperties.CHAPTER_PROGRESS_CARD.get().draw(cardX, y + BODY_Y + 4, cardWidth, 25);
			theme.drawString(theme.trimStringToWidth(I18n.format("ftbquests.theme.progress"), cardWidth - labelWidth - 16), cardX + 6, y + BODY_Y + 10);
			theme.drawString(percentage, cardX + cardWidth - labelWidth - 6, y + BODY_Y + 10, accent, 0);
			ThemeProperties.PROGRESS_TRACK.get().draw(cardX + 6, y + BODY_Y + 23, cardWidth - 12, 2);
			if (progress > 0) ThemeProperties.PROGRESS_FILL.get().draw(cardX + 6, y + BODY_Y + 23, Math.max(1, (cardWidth - 12) * progress / 100), 2);
			String title = I18n.format("ftbquests.theme.chapters");
			theme.drawString(title, cardX + 2, y + BODY_Y + 34, ThemeProperties.DISABLED_TEXT_COLOR.get(), 0);
			int labelEnd = cardX + 8 + theme.getStringWidth(title);
			if (cardX + cardWidth > labelEnd) border.draw(labelEnd, y + BODY_Y + 38, cardX + cardWidth - labelEnd, 1);
		}
		GuiHelper.drawHollowRect(x + left, y + BODY_Y, right - left, bottom - BODY_Y, border, true);
		int header = top - BODY_Y;
		if (header <= 0) return;
		ThemeProperties.CHAPTER_HEADER.get().draw(x + left + 1, y + BODY_Y + 1, right - left - 2, header - 1);
		border.draw(x + left + 1, y + top - 1, right - left - 2, 1);
		if (selectedChapter != null)
		{
			int size = Math.min(13, header - 3);
			if (size > 0) selectedChapter.getIcon().draw(x + left + 6, y + BODY_Y + (header - size) / 2, size, size);
			int textY = y + BODY_Y + (header - theme.getFontHeight()) / 2;
			String progress = file.self == null ? "" : selectedChapter.getRelativeProgress(file.self) + "%";
			int progressWidth = theme.getStringWidth(progress);
			drawChapterTitle(theme, x + left + 24, textY, right - left - 37 - progressWidth);
			theme.drawString(progress, x + right - progressWidth - 7, textY, ThemeProperties.DISABLED_TEXT_COLOR.get(), 0);
		}
	}

	private void drawChapterHeader(Theme theme, int x, int y, int left, int top, int right)
	{
		var header = ThemeProperties.CHAPTER_HEADER.get(selectedChapter);
		int textY = y + (top - theme.getFontHeight()) / 2;
		header.draw(x + 1, y + 1, left - 2, top - 1);
		if (left >= 64)
		{
			String progress = file.self == null ? "" : file.getRelativeProgress(file.self) + "%";
			int progressWidth = theme.getStringWidth(progress);
			String label = theme.trimStringToWidth(I18n.format("ftbquests.theme.chapters"), Math.max(1, left - progressWidth - 20));
			theme.drawString(label, x + 8, textY, ThemeProperties.TEXT_COLOR.get(), 0);
			theme.drawString(progress, x + left - progressWidth - 8, textY, ThemeProperties.ACCENT_COLOR.get(), 0);
		}
		header.draw(x + left, y + 1, right - left, top - 1);
		if (selectedChapter == null) return;
		int iconSize = Math.min(14, top - 3);
		if (iconSize > 0) selectedChapter.getIcon().draw(x + left + 7, y + (top - iconSize) / 2, iconSize, iconSize);
		int textX = left + Math.max(0, iconSize) + 13;
		drawChapterTitle(theme, x + textX, textY, right - textX - 7);
	}

	private void drawChapterTitle(Theme theme, int x, int y, int available)
	{
		if (selectedChapter.hasGroup() && available >= 64)
		{
			String group = trimChapterTitle(theme, selectedChapter.group.getTitle(), available / 3) + " / ";
			theme.drawString(group, x, y, ThemeProperties.DISABLED_TEXT_COLOR.get(selectedChapter), 0);
			int groupWidth = theme.getStringWidth(group);
			available -= groupWidth;
			x += groupWidth;
		}
		String title = trimChapterTitle(theme, selectedChapter.getTitle(), available);
		theme.drawString(title, x, y, ThemeProperties.TEXT_COLOR.get(selectedChapter), 0);
	}

	static String trimChapterTitle(Theme theme, String title, int width)
	{
		int ellipsisWidth = theme.getStringWidth("…");
		if (theme.getStringWidth(title) <= width) return title;
		if (width <= ellipsisWidth) return "";
		return theme.trimStringToWidth(title, width - ellipsisWidth) + "…";
	}

	@Override
	public void drawForeground(Theme theme, int x, int y, int w, int h)
	{
		Color4I borderColor = ThemeProperties.WIDGET_BORDER.get(selectedChapter);
		if (!framed()) GuiHelper.drawHollowRect(x, y, w, h, borderColor, false);
		super.drawForeground(theme, x, y, w, h);
	}

	@Override
	public Theme getTheme()
	{
		return FTBQuestsTheme.INSTANCE;
	}

	@Override
	public boolean drawDefaultBackground()
	{
		return false;
	}

	public void open(@Nullable QuestObject object, boolean focus)
	{
		Chapter c = chapterHoverPanel.chapter == null ? null : chapterHoverPanel.chapter.chapter;

		if (object instanceof Chapter)
		{
			selectChapter((Chapter) object);
		}
		else if (object instanceof Quest)
		{
			viewQuestPanel.hidePanel = false;
			Quest q = (Quest) object;
			selectChapter(q.chapter);
			viewQuest(q);

			if (focus)
			{
				questPanel.scrollTo(q.x + 0.5D, q.y + 0.5D);
			}
		}
		else if (object instanceof Task)
		{
			viewQuestPanel.hidePanel = false;
			selectChapter(((Task) object).quest.chapter);
			viewQuest(((Task) object).quest);
		}

		openGui();

		if (c != null)
		{
			for (Widget widget : chapterPanel.widgets)
			{
				if (widget instanceof ButtonChapter && c == ((ButtonChapter) widget).chapter)
				{
					chapterHoverPanel.chapter = (ButtonChapter) widget;
					chapterHoverPanel.refreshWidgets();
					chapterHoverPanel.updateMouseOver(getMouseX(), getMouseY());
					break;
				}
			}
		}
	}

	@Override
	public boolean handleClick(String scheme, String path)
	{
		if (scheme.equals("zs"))
		{
			QuestObject source = getViewedQuest() != null ? getViewedQuest() : chapterHoverPanel.chapter != null ? chapterHoverPanel.chapter.chapter : selectedChapter;
			if (source != null && com.feed_the_beast.ftbquests.util.ScriptTextActions.valid(path))
				new com.feed_the_beast.ftbquests.net.MessageScriptTextClick(source.id, path).sendToServer();
			return true;
		}
		if (scheme.equals("quest") || (scheme.isEmpty() && path.startsWith("#")))
		{
			QuestObject object = file.get(file.getID(path));
			if (object != null) open(object, true);
			return object != null;
		}
		if (scheme.equals("copy"))
		{
			setClipboardString(path);
			return true;
		}
		if (scheme.equals("ponder")) return com.feed_the_beast.ftbquests.client.PonderLink.open(path);

		return super.handleClick(scheme, path);
	}
}
