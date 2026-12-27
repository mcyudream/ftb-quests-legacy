package com.feed_the_beast.ftbquests.gui.tree;

import com.feed_the_beast.ftblib.lib.client.PixelBuffer;
import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.ContextMenuItem;
import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Theme;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.net.edit.MessageCreateObject;
import com.feed_the_beast.ftbquests.net.edit.MessageEditObject;
import com.feed_the_beast.ftbquests.quest.ChapterImage;
import com.feed_the_beast.ftbquests.quest.Movable;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestObject;
import com.feed_the_beast.ftbquests.quest.QuestShape;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardType;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import com.feed_the_beast.ftbquests.texteditor.TextEditorFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * @author LatvianModder
 */
public class ButtonQuest extends Button
{
	public GuiQuestTree treeGui;
	public Quest quest;
	public ButtonQuest[] dependencies = null;

	public ButtonQuest(Panel panel, Quest q)
	{
		super(panel, q.getTitle(), q.getIcon());
		treeGui = (GuiQuestTree) panel.getGui();
		setSize(20, 20);
		quest = q;
	}

	@Override
	public boolean checkMouseOver(int mouseX, int mouseY)
	{
		if (treeGui.movingObjects || treeGui.viewQuestPanel.isMouseOver() || treeGui.chapterHoverPanel.isMouseOverAnyWidget())
		{
			return false;
		}

		return super.checkMouseOver(mouseX, mouseY);
	}

	@Override
	public void updateMouseOver(int mouseX, int mouseY)
	{
		super.updateMouseOver(mouseX, mouseY);

		if (treeGui.questPanel.mouseOverQuest != null && treeGui.questPanel.mouseOverQuest != this)
		{
			isMouseOver = false;
		}

		if (isMouseOver)
		{
			QuestShape shape = QuestShape.get(quest.getShape());

			int ax = getX();
			int ay = getY();

			double relX = (mouseX - ax) / (double) width;
			double relY = (mouseY - ay) / (double) height;

			PixelBuffer pixelBuffer = shape.getShapePixels();

			int rx = (int) (relX * pixelBuffer.getWidth());
			int ry = (int) (relY * pixelBuffer.getHeight());

			if (rx < 0 || ry < 0 || rx >= pixelBuffer.getWidth() || ry >= pixelBuffer.getHeight())
			{
				isMouseOver = false;
			}
			else
			{
				int a = (pixelBuffer.getRGB(rx, ry) >> 24) & 0xFF;

				if (a < 5)
				{
					isMouseOver = false;
				}
			}
		}

		if (isMouseOver && treeGui.questPanel.mouseOverQuest == null)
		{
			treeGui.questPanel.mouseOverQuest = this;
		}
	}

	public ButtonQuest[] getDependencies()
	{
		if (dependencies == null)
		{
			ArrayList<ButtonQuest> list = new ArrayList<>();

			for (QuestObject dependency : quest.dependencies)
			{
				if (!dependency.invalid && dependency instanceof Quest)
				{
					for (Widget widget : treeGui.questPanel.widgets)
					{
						if (widget instanceof ButtonQuest && dependency == ((ButtonQuest) widget).quest)
						{
							list.add((ButtonQuest) widget);
						}
					}
				}
			}

			dependencies = list.toArray(new ButtonQuest[0]);
		}

		return dependencies;
	}

	@Override
	public void onClicked(MouseButton button)
	{
		GuiHelper.playClickSound();

		if (treeGui.file.canEdit() && button.isRight())
		{
			List<ContextMenuItem> contextMenu = new ArrayList<>();
            if (!treeGui.selectedObjects.isEmpty())
            {
                contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.bulk_edit"),GuiIcons.INFO,() -> com.feed_the_beast.ftbquests.client.BulkEditor.open(treeGui)));
                contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.copy_selection"),GuiIcons.INFO,() -> com.feed_the_beast.ftbquests.client.CanvasClipboard.copyObjects(treeGui)));
            }
            com.feed_the_beast.ftbquests.client.DependencyLineEditor.addMenu(contextMenu, treeGui, quest);
            for (boolean adding : new boolean[]{true, false})
                contextMenu.add(new ContextMenuItem(I18n.format(adding ? "ftbquests.gui.search_add_dependency" : "ftbquests.gui.search_remove_dependency"), GuiIcons.INFO, () -> {
                    com.feed_the_beast.ftbquests.util.ConfigQuestObject selector = new com.feed_the_beast.ftbquests.util.ConfigQuestObject(treeGui.file, 0,
                            object -> object instanceof Quest && object != quest && (adding ? !quest.dependencies.contains(object) : quest.dependencies.contains(object)));
                    new com.feed_the_beast.ftbquests.gui.GuiSelectQuestObject(selector, treeGui, () -> {
                        Quest target = treeGui.file.getQuest(selector.getObject());
                        if (target != null) editDependency(quest, target, adding);
                    }).openGui();
                }));


			if (!treeGui.selectedObjects.isEmpty())
			{
				if (!treeGui.selectedObjects.contains(quest))
				{
					contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.add_dependencies"), ThemeProperties.ADD_ICON.get(), () -> {
						for (Movable q : treeGui.selectedObjects)
						{
							if (q instanceof Quest)
							{
								editDependency(quest, (Quest) q, true);
							}
						}
					}));

					contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.remove_dependencies"), ThemeProperties.DELETE_ICON.get(), () -> {
						for (Movable q : treeGui.selectedObjects)
						{
							if (q instanceof Quest)
							{
								editDependency(quest, (Quest) q, false);
							}
						}
					}));

					contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.add_dependencies_self"), ThemeProperties.ADD_ICON.get(), () -> {
						for (Movable q : treeGui.selectedObjects)
						{
							if (q instanceof Quest)
							{
								editDependency((Quest) q, quest, true);
							}
						}
					}));

					contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.remove_dependencies_self"), ThemeProperties.DELETE_ICON.get(), () -> {
						for (Movable q : treeGui.selectedObjects)
						{
							if (q instanceof Quest)
							{
								editDependency((Quest) q, quest, false);
							}
						}
					}));
				}
				else
				{
					contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.add_reward_all"), ThemeProperties.ADD_ICON.get(quest), () -> {
						List<ContextMenuItem> contextMenu2 = new ArrayList<>();

						for (RewardType type : RewardType.getRegistry())
						{
							contextMenu2.add(new ContextMenuItem(type.getDisplayName(), type.getIcon(), () -> {
								GuiHelper.playClickSound();
								type.getGuiProvider().openCreationGui(this, quest, reward -> {
									for (Movable movable : treeGui.selectedObjects)
									{
										if (movable instanceof Quest)
										{
											Reward r = type.provider.create((Quest) movable);
											NBTTagCompound nbt1 = new NBTTagCompound();
											reward.writeData(nbt1);
											r.readDataPreservingUnknown(nbt1);
											NBTTagCompound extra = new NBTTagCompound();
											extra.setString("type", type.getTypeForNBT());
											new MessageCreateObject(r, extra).sendToServer();
										}
									}
								});
							}));
						}

						getGui().openContextMenu(contextMenu2);
					}));

					contextMenu.add(new ContextMenuItem(I18n.format("selectServer.delete"), ThemeProperties.DELETE_ICON.get(quest), () -> {
						treeGui.selectedObjects.forEach(q -> {
							if (q instanceof Quest)
							{
								ClientQuestFile.INSTANCE.deleteObject(((Quest) q).id);
							}
							else if (q instanceof ChapterImage)
							{
								((ChapterImage) q).chapter.images.remove(q);
								MessageEditObject.send(((ChapterImage) q).chapter);
							}
						});
						treeGui.selectedObjects.clear();
					}).setYesNo(I18n.format("delete_item", I18n.format("ftbquests.quests") + " [" + treeGui.selectedObjects.size() + "]")));
				}

				contextMenu.add(ContextMenuItem.SEPARATOR);
				contextMenu.add(new ContextMenuItem(TextFormatting.GRAY + I18n.format("ftbquests.gui.select_all_hint"), GuiIcons.INFO, null));
				contextMenu.add(new ContextMenuItem(TextFormatting.GRAY + I18n.format("ftbquests.gui.deselect_all_hint"), GuiIcons.INFO, null));
				contextMenu.add(new ContextMenuItem(TextFormatting.GRAY + I18n.format("ftbquests.gui.move_selected_hint"), GuiIcons.INFO, null));
			}
			else
			{
				contextMenu.add(new ContextMenuItem(I18n.format("gui.move"), ThemeProperties.MOVE_UP_ICON.get(quest), () -> {
					treeGui.movingObjects = true;
					treeGui.selectedObjects.clear();
					treeGui.toggleSelected(quest);
				})
				{
					@Override
					public void addMouseOverText(List<String> list)
					{
						list.add(TextFormatting.DARK_GRAY + I18n.format("ftbquests.gui.move_tooltip"));
					}
				});

				contextMenu.add(new ContextMenuItem(I18n.format("ftbquests.gui.edit_text"), GuiIcons.INFO, () -> TextEditorFrame.open(quest)));

				contextMenu.add(ContextMenuItem.SEPARATOR);
				GuiQuestTree.addObjectMenuItems(contextMenu, getGui(), quest);
			}

			getGui().openContextMenu(contextMenu);
		}
		else if (button.isLeft())
		{
			if (isCtrlKeyDown() && treeGui.file.canEdit())
			{
				if (treeGui.getViewedQuest() != null)
				{
					treeGui.closeQuest();
				}

				treeGui.toggleSelected(quest);
			}
			else if (!quest.guidePage.isEmpty() && quest.tasks.isEmpty() && quest.rewards.isEmpty() && quest.getDescription().length == 0)
			{
				handleClick("guide", quest.guidePage);
			}
			else if (quest.customClick.isEmpty() || !handleClick(quest.customClick))
			{
				treeGui.open(quest, false);
			}
		}
		else if (treeGui.file.canEdit() && button.isMiddle())
		{
			if (!treeGui.selectedObjects.contains(quest))
			{
				treeGui.toggleSelected(quest);
			}

			treeGui.movingObjects = true;
		}
		else if (button.isRight())
		{
			treeGui.movingObjects = false;

			if (treeGui.getViewedQuest() != quest)
			{
				treeGui.viewQuestPanel.hidePanel = true;
				treeGui.viewQuest(quest);
			}
			else
			{
				treeGui.closeQuest();
			}
		}
	}

	private void editDependency(Quest quest, QuestObject object, boolean add)
	{
		List<QuestObject> prevDeps = new ArrayList<>(quest.dependencies);

		if (add != quest.hasDependency(object))
		{
			if (add)
			{
				quest.dependencies.add(object);
			}
			else
			{
				quest.dependencies.remove(object);
			}
		}

		if (quest.verifyDependencies(false))
		{
			MessageEditObject.send(quest);
			treeGui.questPanel.refreshWidgets();
		}
		else
		{
			quest.dependencies.clear();
			quest.dependencies.addAll(prevDeps);
			GuiQuestTree.displayError(new TextComponentTranslation("ftbquests.gui.looping_dependencies"));
		}
	}

	@Override
	@Nullable
	public Object getIngredientUnderMouse()
	{
		return quest.tasks.size() == 1 ? quest.tasks.get(0).getIngredient() : null;
	}

	@Override
	public void addMouseOverText(List<String> list)
	{
		String title = getTitle();

		if (treeGui.file.self != null)
		{
			int p = quest.getRelativeProgress(treeGui.file.self);

			if (p > 0 && p < 100)
			{
				title += " " + TextFormatting.DARK_GRAY + p + "%";
			}
		}

		list.add(title);

		String description = quest.getSubtitle();

		if (!description.isEmpty())
		{
			list.add(TextFormatting.GRAY + description);
		}

		int r = quest.getUnclaimedRewards(Minecraft.getMinecraft().player.getUniqueID(), treeGui.file.self, true);

		if (r > 0)
		{
			list.add(I18n.format("ftbquests.gui.collect_rewards", TextFormatting.GOLD.toString() + r));
		}

		if (quest.optional)
		{
			list.add(TextFormatting.GRAY + "[" + I18n.format("ftbquests.quest.optional") + "]");
		}
	}

	@Override
	public void draw(Theme theme, int x, int y, int w, int h)
	{
		double hover = hoverAnimation.next(isMouseOver() ? 1 : 0);
		GlStateManager.pushMatrix();
		if (com.feed_the_beast.ftbquests.client.VisualConfig.questHoverAnimation)
		{
			GlStateManager.translate(x + w / 2D, y + h / 2D, 0);
			GlStateManager.scale(1 + hover * .12, 1 + hover * .12, 1);
			GlStateManager.translate(-x - w / 2D, -y - h / 2D, 0);
		}
        com.feed_the_beast.ftbquests.client.CanvasMedia.draw(quest.backgroundImage,x,y,w,h,255);
		Color4I outlineColor = ThemeProperties.QUEST_NODE_BORDER.get(quest);
		Icon qicon = Icon.EMPTY;

		boolean cantStart = !quest.canStartTasks(treeGui.file.self);

		if (!cantStart)
		{
			int progress = quest.getRelativeProgress(treeGui.file.self);

			if (progress >= 100)
			{
				boolean hasRewards = false;

				for (Reward reward : quest.rewards)
				{
					if (!treeGui.file.self.isRewardClaimedSelf(reward))
					{
						hasRewards = true;
						break;
					}
				}

				if (hasRewards)
				{
					qicon = ThemeProperties.ALERT_ICON.get(quest);
				}
				else
				{
					qicon = ThemeProperties.CHECK_ICON.get(quest);
				}

				outlineColor = ThemeProperties.QUEST_COMPLETED_COLOR.get(quest);
			}
			else if (progress > 0)
			{
				outlineColor = ThemeProperties.QUEST_STARTED_COLOR.get(quest);
			}
		}
		else
		{
			outlineColor = ThemeProperties.QUEST_LOCKED_BORDER.get(quest);
		}

		QuestShape shape = QuestShape.get(quest.getShape());
		boolean framed = treeGui.framed();
		Color4I hoverColor = ThemeProperties.QUEST_HOVER_COLOR.get(quest);
		if (hover > 0 && com.feed_the_beast.ftbquests.client.VisualConfig.glowOpacity > 0)
		{
			for (int spread = 4; spread > 0; spread--)
				shape.outline.withColor(hoverColor.withAlpha((int)(hover * com.feed_the_beast.ftbquests.client.VisualConfig.glowOpacity / (spread * 3)))).draw(x - spread, y - spread, w + spread * 2, h + spread * 2);
		}

		if (framed) shape.shape.withColor(Color4I.BLACK.withAlpha(76)).draw(x + 1, y + 2, w, h);
		shape.shape.withColor(ThemeProperties.QUEST_NODE_FILL.get(quest)).draw(x, y, w, h);
		shape.background.withColor(ThemeProperties.QUEST_NODE_INSET.get(quest)).draw(x, y, w, h);
		shape.outline.withColor(outlineColor).draw(x, y, w, h);

		if (!icon.isEmpty())
		{
			double s = w * (framed ? .59D : 2D / 3D);
			GlStateManager.pushMatrix();
			GlStateManager.translate(x + (w - s) / 2D, y + (h - s) / 2D, 0F);
			GlStateManager.scale(s, s, 1D);
			icon.draw(0, 0, 1, 1);
			GlStateManager.popMatrix();
		}

		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(1F, 1F, 1F, 1F);

		if (quest == treeGui.viewQuestPanel.quest || treeGui.selectedObjects.contains(quest))
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0D, 0D, 500D);
			Color4I selected = ThemeProperties.QUEST_SELECTED_COLOR.get(quest);
			Color4I col = framed ? selected : selected.withAlpha((int) (selected.alphai() * (0.745D + Math.sin(System.nanoTime() / 1_000_000_000D * 3D) * .196D)));
			shape.outline.withColor(col).draw(x, y, w, h);
			if (framed && w >= 11) drawSelectionCorners(col, x - 2, y - 2, w + 4, h + 4);
			else shape.background.withColor(col).draw(x, y, w, h);
			GlStateManager.popMatrix();
		}

		if (cantStart)
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0D, 0D, 500D);
			shape.shape.withColor(ThemeProperties.QUEST_LOCKED_OVERLAY.get(quest)).draw(x, y, w, h);
			if (w >= 13)
			{
				Icon lock = ThemeProperties.QUEST_LOCK_ICON.get(quest);
				if (!lock.isEmpty())
				{
					ThemeProperties.CONTAINER_SLOT.get(quest).draw(x + w - 8, y + h - 8, 9, 9);
					lock.draw(x + w - 7, y + h - 7, 7, 7);
				}
			}
			GlStateManager.popMatrix();
		}

		if (isMouseOver())
		{
			GlStateManager.pushMatrix();
			GlStateManager.translate(0D, 0D, 500D);
			shape.shape.withColor(hoverColor).draw(x, y, w, h);
			GlStateManager.popMatrix();
		}

		if (!qicon.isEmpty())
		{
			double s = w / 2D;//(int) (treeGui.getZoom() / 2 * quest.size);
			GlStateManager.pushMatrix();
			GlStateManager.translate(x + w - s, y, 500D);
			GlStateManager.scale(s, s, 1D);
			qicon.draw(0, 0, 1, 1);
			GlStateManager.popMatrix();
		}
		GlStateManager.popMatrix();
	}

	private static void drawSelectionCorners(Color4I color, int x, int y, int w, int h)
	{
		int length = Math.min(5, w / 4);
		for (int px : new int[]{x, x + w - 1})
		{
			for (int py : new int[]{y, y + h - 1})
			{
				color.draw(px == x ? x : px - length + 1, py, length, 1);
				color.draw(px, py == y ? y : py - length + 1, 1, length);
			}
		}
	}
	private final com.feed_the_beast.ftbquests.client.Easing hoverAnimation = new com.feed_the_beast.ftbquests.client.Easing(0);
}
