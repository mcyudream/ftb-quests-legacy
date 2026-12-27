package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.gui.BlankPanel;
import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.ColorWidget;
import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.SimpleButton;
import com.feed_the_beast.ftblib.lib.gui.SimpleTextButton;
import com.feed_the_beast.ftblib.lib.gui.TextField;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.gui.WidgetLayout;
import com.feed_the_beast.ftblib.lib.gui.WidgetType;
import com.feed_the_beast.ftblib.lib.gui.WidgetVerticalSpace;
import com.feed_the_beast.ftblib.lib.gui.misc.CompactGridLayout;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.StringJoiner;
import com.feed_the_beast.ftblib.lib.util.StringUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.client.Easing;
import com.feed_the_beast.ftbquests.client.PanelTransition;
import com.feed_the_beast.ftbquests.client.VisualConfig;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestObject;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardAutoClaim;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.theme.QuestTheme;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * @author LatvianModder
 */
public class PanelViewQuest extends Panel
{
	public final GuiQuestTree gui;
	public Quest quest = null;
	public boolean hidePanel = false;
	public long openedAt = System.nanoTime();
	private final Easing visibility = new Easing(0);
	private final PanelTransition transition;
	private boolean closing;
	private boolean openingPending;
	private double progress = 1;
	private String title = "";
	private Icon icon = Icon.EMPTY;
	private Quest laidOutQuest;
	private static final int FRAMED_HEADER = 39;
	public Button buttonClose;
	public Button buttonOnScreen;
	public Button buttonOpenDependencies;
	public Button buttonOpenDependants;
	public BlankPanel panelContent;
	public BlankPanel panelTasks;
	public BlankPanel panelRewards;
	public BlankPanel panelText;

	public PanelViewQuest(GuiQuestTree g)
	{
		super(g);
		gui = g;
		transition = gui.panelTransition;
		setPosAndSize(-1, -1, 0, 0);
		setOnlyRenderWidgetsInside(true);
		setOnlyInteractWithWidgetsInside(true);
	}

	public boolean isClosing() { return closing; }

	public void showQuest(Quest next)
	{
		boolean alreadyVisible = quest != null && !hidePanel;
		if (!alreadyVisible) { visibility.snap(0); openingPending = true; }
		closing = false;
		quest = next;
		openedAt = System.nanoTime();
		visibility.next(1, VisualConfig.detailAnimationMilliseconds);
		refreshWidgets();
	}

	public void closeQuest(boolean animate)
	{
		if (quest == null) return;
		openingPending = false;
		if (animate && !hidePanel && VisualConfig.detailPanelAnimation && !gui.file.canEdit())
		{
			closing = true;
			visibility.next(0, Math.max(30, VisualConfig.detailAnimationMilliseconds * 2 / 3));
		}
		else
		{
			quest = null;
			hidePanel = closing = false;
			visibility.snap(0);
			progress = 1;
			refreshWidgets();
		}
	}

	@Override public boolean isEnabled() { return quest != null && !hidePanel && !closing; }

	private double scale() { return PanelTransition.supported() ? .985 + .015 * progress : 1; }
	private double slide() { return PanelTransition.supported() ? 4 * (1 - progress) : 0; }
	private int localX(int mouseX) { double c = getX() + width / 2D; return (int)Math.floor(c + (mouseX - c) / scale()); }
	private int localY(int mouseY) { double c = getY() + height / 2D; return (int)Math.floor(c + (mouseY - c - slide()) / scale()); }
	@Override public int getMouseX() { return localX(super.getMouseX()); }
	@Override public int getMouseY() { return localY(super.getMouseY()); }
	@Override public void updateMouseOver(int mouseX, int mouseY)
	{ super.updateMouseOver(isEnabled() ? localX(mouseX) : Integer.MIN_VALUE / 2, isEnabled() ? localY(mouseY) : Integer.MIN_VALUE / 2); }

	@Override
	public void addWidgets()
	{
		double scroll = quest == laidOutQuest && panelContent != null ? panelContent.getScrollY() : 0;
		setPosAndSize(-1, -1, 1, 1);

		if (quest == null || hidePanel)
		{
			laidOutQuest = null;
			return;
		}

		QuestObjectBase prev = QuestTheme.currentObject;
		QuestTheme.currentObject = quest;
		try
		{
			buildQuestWidgets(scroll);
			laidOutQuest = quest;
		}
		finally
		{
			QuestTheme.currentObject = prev;
		}
	}

	private void buildQuestWidgets(double scroll)
	{
		setScrollX(0);
		setScrollY(0);

		title = quest.getTitle();
		icon = quest.getIcon();
		if (gui.framed())
		{
			buildFramedDetail(scroll);
			return;
		}

		int w = Math.max(200, gui.getTheme().getStringWidth(title) + (quest.hasRepeatCooldown() ? 76 : 50));

		add(panelContent = new BlankPanel(this, "ContentPanel") {
			@Override public int getContentHeight() { return com.feed_the_beast.ftbquests.client.DescriptionComponents.contentHeight(this); }
		});
		panelContent.add(panelTasks = new BlankPanel(panelContent, "TasksPanel"));
		panelContent.add(panelRewards = new BlankPanel(panelContent, "RewardsPanel"));
		panelContent.add(panelText = new BlankPanel(panelContent, "TextPanel"));

		boolean canEdit = gui.file.canEdit();
		int bsize = 18;

		for (Task task : quest.tasks)
		{
			if (task.invisible && !canEdit) continue;
			ButtonTask b = new ButtonTask(panelTasks, task);
			panelTasks.add(b);
			b.setSize(bsize, bsize);
		}

		if (!canEdit && panelTasks.widgets.isEmpty())
		{
			TextFieldDisabledButton noTasks = new TextFieldDisabledButton(panelTasks, I18n.format("ftbquests.gui.no_tasks"));
			noTasks.setSize(noTasks.width + 8, bsize);
			noTasks.setColor(ThemeProperties.DISABLED_TEXT_COLOR.get(quest));
			panelTasks.add(noTasks);
		}

		for (Reward reward : quest.rewards)
		{
			if (canEdit || reward.getAutoClaimType() != RewardAutoClaim.INVISIBLE)
			{
				ButtonReward b = new ButtonReward(panelRewards, reward);
				panelRewards.add(b);
				b.setSize(bsize, bsize);
			}
		}

		if (!canEdit && panelRewards.widgets.isEmpty())
		{
			TextFieldDisabledButton noRewards = new TextFieldDisabledButton(panelRewards, I18n.format("ftbquests.gui.no_rewards"));
			noRewards.setSize(noRewards.width + 8, bsize);
			noRewards.setColor(ThemeProperties.DISABLED_TEXT_COLOR.get(quest));
			panelRewards.add(noRewards);
		}

		if (gui.file.canEdit())
		{
			panelTasks.add(new ButtonAddTask(panelTasks, quest));
			panelRewards.add(new ButtonAddReward(panelRewards, quest));
		}

		Color4I borderColor = ThemeProperties.WIDGET_BORDER.get(gui.selectedChapter);

		int ww = 0;

		for (Widget widget : panelTasks.widgets)
		{
			ww = Math.max(ww, widget.width);
		}

		for (Widget widget : panelRewards.widgets)
		{
			ww = Math.max(ww, widget.width);
		}

		ww = MathHelper.clamp(ww, 70, 140);
		w = Math.max(w, ww * 2 + 10);
		w = Math.max(w, quest.minWidth);

		if (isFullScreen())
		{
			w = gui.width - 1;
		}
		else if (isDocked())
		{
			w = Math.min(gui.canvasRight() - gui.chapterWidth() - 108, Math.max(quest.minWidth, ThemeProperties.QUEST_VIEW_WIDTH.get(quest)));
		}
		else
		{
			w = Math.min(w, gui.width - 4);
		}

		if (w % 2 == 0)
		{
			w--;
		}

		setWidth(w);
		panelContent.setPosAndSize(0, 16, w, 0);
		int w2 = panelContent.width / 2;

		add(buttonClose = new ButtonCloseViewQuest(this));
		buttonClose.setPosAndSize(w - 14, 2, 12, 12);

		add(buttonOnScreen = new ButtonPinViewQuest(this));
		buttonOnScreen.setPosAndSize(w - 26, 2, 12, 12);
		if (quest.hasRepeatCooldown())
		{
			LabelCanRepeatQuest repeat = new LabelCanRepeatQuest(this, quest);
			repeat.setPosAndSize(w - 38, 2, 12, 12);
			add(repeat);
		}

		if (quest.dependencies.isEmpty())
		{
			add(buttonOpenDependencies = new SimpleButton(this, I18n.format("ftbquests.gui.no_dependencies"), Icon.getIcon(FTBQuests.MOD_ID + ":textures/gui/arrow_left.png").withTint(borderColor), (widget, button) -> {}));
		}
		else
		{
			add(buttonOpenDependencies = new SimpleButton(this, I18n.format("ftbquests.gui.view_dependencies"), Icon.getIcon(FTBQuests.MOD_ID + ":textures/gui/arrow_left.png").withTint(borderColor), (widget, button) -> showList(quest.dependencies)));
		}

		if (quest.getDependants().isEmpty())
		{
			add(buttonOpenDependants = new SimpleButton(this, I18n.format("ftbquests.gui.no_dependants"), Icon.getIcon(FTBQuests.MOD_ID + ":textures/gui/arrow_right.png").withTint(borderColor), (widget, button) -> {}));
		}
		else
		{
			add(buttonOpenDependants = new SimpleButton(this, I18n.format("ftbquests.gui.view_dependants"), Icon.getIcon(FTBQuests.MOD_ID + ":textures/gui/arrow_right.png").withTint(borderColor), (widget, button) -> showList(quest.getDependants())));
		}

		buttonOpenDependencies.setPosAndSize(0, 17, 13, 13);
		buttonOpenDependants.setPosAndSize(w - 13, 17, 13, 13);

		TextField textFieldTasks = new TextField(panelContent)
		{
			@Override
			public TextField resize(Theme theme)
			{
				return this;
			}
		};

		textFieldTasks.setPosAndSize(2, 2, w2 - 3, 13);
		textFieldTasks.addFlags(Theme.CENTERED | Theme.CENTERED_V);
		textFieldTasks.setText(I18n.format("ftbquests.tasks"));
		textFieldTasks.setColor(ThemeProperties.TASKS_TEXT_COLOR.get(quest));
		panelContent.add(textFieldTasks);

		TextField textFieldRewards = new TextField(panelContent)
		{
			@Override
			public TextField resize(Theme theme)
			{
				return this;
			}
		};

		textFieldRewards.setPosAndSize(w2 + 2, 2, w2 - 3, 13);
		textFieldRewards.addFlags(Theme.CENTERED | Theme.CENTERED_V);
		textFieldRewards.setText(I18n.format("ftbquests.rewards"));
		textFieldRewards.setColor(ThemeProperties.REWARDS_TEXT_COLOR.get(quest));
		panelContent.add(textFieldRewards);

		panelTasks.setPosAndSize(2, 16, w2 - 3, 0);
		panelRewards.setPosAndSize(w2 + 2, 16, w2 - 3, 0);

		int at = panelTasks.align(new CompactGridLayout(bsize + 2));
		int ar = panelRewards.align(new CompactGridLayout(bsize + 2));

		int h = Math.max(at, ar);
		panelTasks.setHeight(h);
		panelRewards.setHeight(h);

		int tox = (panelTasks.width - panelTasks.getContentWidth()) / 2;
		int rox = (panelRewards.width - panelRewards.getContentWidth()) / 2;
		int toy = (panelTasks.height - panelTasks.getContentHeight()) / 2;
		int roy = (panelRewards.height - panelRewards.getContentHeight()) / 2;

		for (Widget widget : panelTasks.widgets)
		{
			widget.setX(widget.posX + tox);
			widget.setY(widget.posY + toy);
		}

		for (Widget widget : panelRewards.widgets)
		{
			widget.setX(widget.posX + rox);
			widget.setY(widget.posY + roy);
		}

		panelText.setPosAndSize(3, 16 + h + 12, panelContent.width - 6, 0);

		String desc = quest.getSubtitle();

		if (!desc.isEmpty())
		{
			panelText.add(new TextField(panelText).addFlags(Theme.CENTERED).setMaxWidth(panelText.width).setSpacing(9)
					.setColor(ThemeProperties.DISABLED_TEXT_COLOR.get(quest)).setText(TextFormatting.ITALIC + desc));
		}

		boolean showText = !quest.hideTextUntilComplete || gui.file.self != null && quest.isComplete(gui.file.self);

		if (showText && quest.getDescription().length > 0)
		{
			if (!desc.isEmpty())
			{
				panelText.add(new WidgetVerticalSpace(panelText, 7));
			}

			com.feed_the_beast.ftbquests.client.DescriptionComponents.add(panelText,quest.getDescription());
		}

		if (showText && !quest.guidePage.isEmpty())
		{
			if (!desc.isEmpty())
			{
				panelText.add(new WidgetVerticalSpace(panelText, 7));
			}

			panelText.add(new ButtonOpenInGuide(panelText, quest));
		}

		if (panelText.widgets.isEmpty())
		{
			panelContent.add(new ColorWidget(panelContent, borderColor, null).setPosAndSize(w2, 0, 1, h + 40));
			panelText.setHeight(0);
			layoutPanel(panelContent.getContentHeight());
		}
		else
		{
			panelContent.add(new ColorWidget(panelContent, borderColor, null).setPosAndSize(w2, 0, 1, 16 + h + 6));
			panelContent.add(new ColorWidget(panelContent, borderColor, null).setPosAndSize(1, 16 + h + 6, panelContent.width - 2, 1));
			panelText.setHeight(panelText.align(new WidgetLayout.Vertical(0, 0, 1)));
			layoutPanel(panelContent.getContentHeight() + 20);
		}

		panelContent.setScrollY(Math.max(0, Math.min(scroll, panelContent.getContentHeight() - panelContent.height)));

		/* Put this somewhere
		boolean addedText = false;

		for (QuestObject dependency : selectedQuest.dependencies)
		{
			if (!dependency.invalid)
			{
				if (!addedText)
				{
					addedText = true;
					add(new WidgetVerticalSpace(this, 2));
					add(new TextField(this).setText(TextFormatting.AQUA + I18n.format("ftbquests.gui.requires") + ":"));
				}

				ITextComponent component = dependency.getDisplayName().createCopy();
				component.getStyle().setColor(TextFormatting.GRAY);
				component.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, dependency.toString()));
				component.getStyle().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation("gui.open")));
				add(new TextField(this).setText(component));
			}
		}

		addedText = false;

		for (Chapter chapter : treeGui.file.chapters)
		{
			for (Quest quest : chapter.quests)
			{
				if (quest.hasDependency(selectedQuest))
				{
					if (!addedText)
					{
						addedText = true;
						add(new WidgetVerticalSpace(this, 2));
						add(new TextField(this, TextFormatting.YELLOW + I18n.format("ftbquests.gui.required_by") + ":"));
					}

					ITextComponent component = quest.getDisplayName().createCopy();
					component.getStyle().setColor(TextFormatting.GRAY);
					component.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, quest.toString()));
					component.getStyle().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation("gui.open")));
					add(new TextField(this).setText(component));
				}
			}
		}
		*/

	}

	private void buildFramedDetail(double scroll)
	{
		int dock = dockWidth();
		setWidth(isFullScreen() ? gui.width : dock > 0 ? dock : Math.min(gui.width - 12, Math.max(212, quest.minWidth)));
		add(buttonClose = new ButtonCloseViewQuest(this));
		buttonClose.setPosAndSize(width - 17, 4, 13, 13);
		add(buttonOnScreen = new ButtonPinViewQuest(this));
		buttonOnScreen.setPosAndSize(width - 32, 4, 13, 13);
		if (quest.hasRepeatCooldown())
		{
			LabelCanRepeatQuest repeat = new LabelCanRepeatQuest(this, quest);
			repeat.setPosAndSize(width - 47, 4, 13, 13);
			add(repeat);
		}
		buttonOpenDependencies = buttonOpenDependants = null;

		add(panelContent = new BlankPanel(this, "ContentPanel") {
			@Override public int getContentHeight() { return com.feed_the_beast.ftbquests.client.DescriptionComponents.contentHeight(this) + 5; }
		});
		panelContent.setPosAndSize(0, FRAMED_HEADER, width, 0);
		int inner = width - 16;
		boolean canEdit = gui.file.canEdit();
		panelText = new BlankPanel(panelContent, "TextPanel");
		panelText.setWidth(inner - 2);
		String subtitle = quest.getSubtitle();
		if (!subtitle.isEmpty())
		{
			panelText.add(new TextField(panelText).setMaxWidth(panelText.width).setSpacing(11)
					.setColor(ThemeProperties.DISABLED_TEXT_COLOR.get(quest)).setText(subtitle));
		}
		if (!quest.hideTextUntilComplete || gui.file.self != null && quest.isComplete(gui.file.self))
		{
			if (quest.getDescription().length > 0)
			{
				if (!subtitle.isEmpty()) panelText.add(new WidgetVerticalSpace(panelText, 3));
				com.feed_the_beast.ftbquests.client.DescriptionComponents.add(panelText, quest.getDescription());
			}
			if (!quest.guidePage.isEmpty()) panelText.add(new ButtonOpenInGuide(panelText, quest));
		}
		if (!panelText.widgets.isEmpty())
		{
			panelText.setHeight(panelText.align(new WidgetLayout.Vertical(2, 1, 1)));
			panelContent.add(panelText);
		}

		panelTasks = new BlankPanel(panelContent, "TasksPanel");
		panelRewards = new BlankPanel(panelContent, "RewardsPanel");
		List<Task> tasks = quest.tasks.stream().filter(task -> canEdit || !task.invisible).toList();
		List<Reward> rewards = quest.rewards.stream().filter(reward -> canEdit || reward.getAutoClaimType() != RewardAutoClaim.INVISIBLE).toList();
		section("ftbquests.tasks", ThemeProperties.TASKS_TEXT_COLOR.get(quest), () -> {
			long complete = gui.file.self == null ? 0 : tasks.stream().filter(task -> task.isComplete(gui.file.self)).count();
			return complete + " / " + tasks.size();
		});
		for (Task task : tasks)
		{
			ButtonTask row = new ButtonTask(panelTasks, task)
			{
				@Override public void draw(Theme theme, int x, int y, int w, int h)
				{
					var data = gui.file.self == null ? null : gui.file.self.getTaskData(task);
					String status = data == null ? "" : task.isComplete(gui.file.self) ? I18n.format("ftbquests.theme.completed")
							: data.getProgressString() + " / " + task.getMaxProgressString();
					drawDetailRow(theme, x, y, w, h, getWidgetType(), getTitle(), status);
					if (task instanceof com.feed_the_beast.ftbquests.quest.task.CheckmarkTask && data != null && data.isComplete())
						ThemeProperties.CHECK_ICON.get().draw(x + 4, y + 4, 16, 16);
					else drawIcon(theme, x + 4, y + 4, 16, 16);
				}
			};
			row.setSize(inner, 24);
			panelTasks.add(row);
		}
		if (canEdit) panelTasks.add(new ButtonAddTask(panelTasks, quest));
		if (panelTasks.widgets.isEmpty()) addEmpty(panelTasks, "ftbquests.gui.no_tasks");
		finishRows(panelTasks, inner);

		section("ftbquests.rewards", ThemeProperties.REWARDS_TEXT_COLOR.get(quest), () -> Integer.toString(rewards.size()));
		for (Reward reward : rewards)
		{
			ButtonReward row = new ButtonReward(panelRewards, reward)
			{
				@Override public void draw(Theme theme, int x, int y, int w, int h)
				{
					String status = "ftbquests.theme.locked";
					if (gui.file.self != null && gui.file.self.isRewardClaimedSelf(reward)) status = "ftbquests.theme.claimed";
					else if (gui.file.self != null && quest.isComplete(gui.file.self)) status = "ftbquests.theme.claimable";
					drawDetailRow(theme, x, y, w, h, getWidgetType(), getTitle(), I18n.format(status));
					drawIcon(theme, x + 4, y + 4, 16, 16);
				}
			};
			row.setSize(inner, 24);
			panelRewards.add(row);
		}
		if (canEdit) panelRewards.add(new ButtonAddReward(panelRewards, quest));
		if (panelRewards.widgets.isEmpty()) addEmpty(panelRewards, "ftbquests.gui.no_rewards");
		finishRows(panelRewards, inner);

		addLinkedQuests("ftbquests.theme.prerequisites", quest.dependencies);
		addLinkedQuests("ftbquests.theme.following", quest.getDependants());
		layoutFramedRows();
		layoutPanel(panelContent.getContentHeight() + FRAMED_HEADER + 2);
		panelContent.setScrollY(Math.max(0, Math.min(scroll, panelContent.getContentHeight() - panelContent.height)));
	}

	private void section(String label, Color4I color, java.util.function.Supplier<String> counter)
	{
		panelContent.add(new Widget(panelContent)
		{
			{ setSize(PanelViewQuest.this.width - 16, 13); }

			@Override public void draw(Theme theme, int x, int y, int w, int h)
			{
				String count = counter.get();
				int countWidth = theme.getStringWidth(count);
				String title = theme.trimStringToWidth(I18n.format(label), Math.max(1, w - countWidth - 10));
				int textWidth = theme.getStringWidth(title);
				theme.drawString(title, x, y + 2, color, 0);
				if (w - textWidth - countWidth > 12) ThemeProperties.WIDGET_BORDER.get().draw(x + textWidth + 6, y + 6, w - textWidth - countWidth - 12, 1);
				theme.drawString(count, x + w - countWidth, y + 2, ThemeProperties.DISABLED_TEXT_COLOR.get(), 0);
			}
		});
	}

	private void addEmpty(BlankPanel panel, String key)
	{
		panel.add(new TextField(panel).setColor(ThemeProperties.DISABLED_TEXT_COLOR.get(quest)).setText(I18n.format(key)));
	}

	private void finishRows(BlankPanel panel, int w)
	{
		panel.setSize(w, panel.align(new WidgetLayout.Vertical(0, 2, 1)));
		panelContent.add(panel);
	}

	private void drawDetailRow(Theme theme, int x, int y, int w, int h, WidgetType type, String name, String status)
	{
		theme.drawButton(x, y, w, h, type);
		theme.drawContainerSlot(x + 2, y + 2, 20, 20);
		int available = Math.max(1, w - 30);
		theme.drawString(theme.trimStringToWidth(name, available), x + 27, y + (status.isEmpty() ? 8 : 4), theme.getContentColor(type), 0);
		if (!status.isEmpty()) theme.drawString(theme.trimStringToWidth(status, available), x + 27, y + 13, ThemeProperties.DISABLED_TEXT_COLOR.get(), 0);
	}

	private void addLinkedQuests(String label, Collection<QuestObject> objects)
	{
		List<QuestObject> visible = objects.stream().filter(object -> gui.file.canEdit() || object.isVisible(gui.file.self)).toList();
		if (visible.isEmpty()) return;
		section(label, ThemeProperties.ACCENT_COLOR.get(quest), () -> Integer.toString(visible.size()));
		for (QuestObject other : visible)
		{
			SimpleTextButton row = new SimpleTextButton(panelContent, other.getTitle(), other.getIcon())
			{
				@Override public void onClicked(MouseButton button)
				{
					if (button.isLeft()) gui.open(other, true);
				}
			};
			row.setSize(width - 16, 16);
			panelContent.add(row);
		}
	}

	private void layoutFramedRows()
	{
		int y = 5;
		for (Widget widget : panelContent.widgets)
		{
			widget.setPos(8, y);
			y += widget.height + (widget instanceof Panel ? 5 : 2);
		}
	}

	private boolean isFullScreen()
	{
		return ThemeProperties.FULL_SCREEN_QUEST.get(quest) == 1;
	}

	int dockWidth()
	{
		if (quest == null || hidePanel || isFullScreen() || !ThemeProperties.QUEST_VIEW_PLACEMENT.get(quest).equalsIgnoreCase("right")) return 0;
		int available = gui.canvasRight() - gui.canvasLeft() - (gui.framed() ? 158 : 108);
		if (available < Math.max(gui.framed() ? 152 : 170, quest.minWidth)) return 0;
		int width = Math.min(available, Math.max(quest.minWidth, ThemeProperties.QUEST_VIEW_WIDTH.get(quest)));
		return width % 2 == 0 && !gui.framed() ? width - 1 : width;
	}

	private boolean isDocked() { return dockWidth() > 0; }

	private void layoutPanel(int contentHeight)
	{
		if (isDocked())
		{
			int top = gui.framed() ? GuiQuestTree.BODY_Y : gui.canvasTop();
			setHeight(gui.canvasBottom() - top);
			setPos(gui.canvasRight() - width, top);
		}
		else
		{
			setHeight(isFullScreen() ? gui.height : Math.min(contentHeight, parent.height - 10));
			setPos((parent.width - width) / 2, (parent.height - height) / 2);
		}
		panelContent.setHeight(height - (gui.framed() ? FRAMED_HEADER + 1 : 17));
	}

	private void showList(Collection<QuestObject> c)
	{
		int hidden = 0;
		List<ContextMenuItem> contextMenu = new ArrayList<>();

		for (QuestObject object : c)
		{
			if (gui.file.canEdit() || object.isVisible(gui.file.self))
			{
				contextMenu.add(new ContextMenuItem(object.getTitle(), Icon.EMPTY, () -> gui.open(object, true)));
			}
			else
			{
				hidden++;
			}
		}

		if (hidden > 0)
		{
			if (hidden == c.size())
			{
				contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.hidden_quests",hidden), Icon.EMPTY, () -> {}).setEnabled(false));
			}
			else
			{
				contextMenu.add(new ContextMenuItem("+ " + I18n.format("ftbquests.gui.hidden_quests",hidden), Icon.EMPTY, () -> {}).setEnabled(false));
			}
		}

		getGui().openContextMenu(contextMenu);
	}

	@Override
	public void alignWidgets()
	{
	}

	@Override
	public void tick()
	{
		super.tick();
		if (quest != null && !hidePanel && !closing && panelText != null && com.feed_the_beast.ftbquests.client.DescriptionComponents.resizeMedia(panelText))
		{
			panelText.setHeight(panelText.align(new WidgetLayout.Vertical(0, 0, 1)));
			if (gui.framed()) layoutFramedRows();
			layoutPanel(panelContent.getContentHeight() + (gui.framed() ? FRAMED_HEADER + 2 : 20));
			panelContent.setScrollY(Math.max(0, Math.min(panelContent.getScrollY(), panelContent.getContentHeight() - panelContent.height)));
		}
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		if (quest != null && !hidePanel)
		{
			boolean animate = VisualConfig.detailPanelAnimation && !gui.file.canEdit();
			if (!animate) visibility.snap(closing ? 0 : 1);
			boolean starting = openingPending && animate && !closing;
			progress = starting ? 0 : Math.max(0, Math.min(1, visibility.next(closing ? 0 : 1, closing ? Math.max(30, VisualConfig.detailAnimationMilliseconds * 2 / 3) : VisualConfig.detailAnimationMilliseconds)));
			if (closing && progress < .001)
			{
				closeQuest(false);
				return;
			}
			if (progress >= .9995) progress = 1;
			QuestObjectBase prev = QuestTheme.currentObject;
			QuestTheme.currentObject = quest;
			GlStateManager.pushMatrix();
			try
			{
				GlStateManager.translate(0F, 0F, 500F);
				if (!isDocked())
				{
					Color4I scrim = ThemeProperties.QUEST_VIEW_SCRIM.get(quest);
					scrim.withAlpha((int) Math.round(scrim.alphai() * progress)).draw(gui.getX(), gui.getY(), gui.width, gui.height);
				}
				transition.draw(() -> super.draw(theme, x, y, w, h), progress, scale(), x + w / 2D, y + h / 2D, 0, slide());
			}
			finally
			{
				GlStateManager.popMatrix();
				QuestTheme.currentObject = prev;
			}
			if (openingPending)
			{
				// Layout, font/texture initialization and the first offscreen pass must not
				// consume the visible transition, especially when opening the book itself.
				openingPending = false;
				visibility.snap(animate ? 0 : 1);
				visibility.next(1, VisualConfig.detailAnimationMilliseconds);
			}
		}
	}

	@Override
	public void drawBackground(Theme theme, int x, int y, int w, int h)
	{
		Color4I borderColor = ThemeProperties.QUEST_VIEW_BORDER.get();
		Icon background = ThemeProperties.QUEST_VIEW_BACKGROUND.get();
		background.draw(x, y, w, h);
		if (quest != null) com.feed_the_beast.ftbquests.client.CanvasMedia.draw(quest.viewBackgroundImage, x, y, w, h, 255);
		if (gui.framed())
		{
			drawFramedHeader(theme, x, y, w, h);
			return;
		}
		ThemeProperties.QUEST_VIEW_HEADER.get().draw(x + 1, y + 1, w - 2, 14);
		boolean docked = isDocked();
		int titleWidth = w - (quest.hasRepeatCooldown() ? 76 : 52);
		String label = theme.trimStringToWidth(title, Math.max(1, titleWidth));
		theme.drawString(label, x + (docked ? 18 : w / 2), y + 4, ThemeProperties.QUEST_VIEW_TITLE.get(), docked ? 0 : Theme.CENTERED);
		icon.draw(x + 2, y + 2, 12, 12);
		borderColor.draw(x + 1, y + 15, w - 2, 1);
		if (docked) borderColor.draw(x, y, 1, h);
	}

	private void drawFramedHeader(Theme theme, int x, int y, int w, int h)
	{
		ThemeProperties.QUEST_VIEW_HEADER.get().draw(x + 1, y + 1, w - 2, FRAMED_HEADER - 2);
		ThemeProperties.CONTAINER_SLOT.get().draw(x + 8, y + 6, 25, 25);
		icon.draw(x + 11, y + 9, 19, 19);
		int controls = quest.hasRepeatCooldown() ? 50 : 35;
		String name = theme.trimStringToWidth(title, Math.max(1, w - 40 - controls));
		theme.drawString(name, x + 39, y + 9, ThemeProperties.QUEST_VIEW_TITLE.get(), 0);
		boolean locked = gui.file.self == null || !quest.canStartTasks(gui.file.self);
		int progress = gui.file.self == null ? 0 : quest.getRelativeProgress(gui.file.self);
		String status = I18n.format(progress == 100 ? "ftbquests.theme.completed" : locked ? "ftbquests.theme.locked" : "ftbquests.theme.in_progress", progress);
		Color4I accent = ThemeProperties.ACCENT_COLOR.get();
		theme.drawString(theme.trimStringToWidth(status, w - 47), x + 39, y + 21,
				locked && progress < 100 ? ThemeProperties.DISABLED_TEXT_COLOR.get() : accent, 0);
		ThemeProperties.PROGRESS_TRACK.get().draw(x + 39, y + 32, w - 47, 2);
		if (progress > 0) ThemeProperties.PROGRESS_FILL.get().draw(x + 39, y + 32, Math.max(1, (w - 47) * progress / 100), 2);
		ThemeProperties.WIDGET_BORDER.get().draw(x + 1, y + FRAMED_HEADER - 1, w - 2, 1);
		if (panelContent != null && panelContent.getContentHeight() > panelContent.height && h > FRAMED_HEADER + 4)
		{
			int track = h - FRAMED_HEADER - 4;
			int content = panelContent.getContentHeight();
			int thumb = Math.max(6, track * panelContent.height / content);
			int offset = (int) ((track - thumb) * panelContent.getScrollY() / (content - panelContent.height));
			accent.withAlpha(112).draw(x + w - 4, y + FRAMED_HEADER + 2 + offset, 1, thumb);
		}
	}

	@Override
	public boolean mousePressed(MouseButton button)
	{
		return super.mousePressed(button) || isMouseOver();
	}
}
