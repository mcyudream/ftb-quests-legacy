package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.events.player.ForgePlayerLoggedInEvent;
import com.feed_the_beast.ftblib.lib.config.EnumTristate;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.GuiBase;
import com.feed_the_beast.ftblib.lib.gui.GuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.util.NBTUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.client.VisualConfig;
import com.feed_the_beast.ftbquests.client.VisualSettings;
import com.feed_the_beast.ftbquests.gui.GuiSelectTheme;
import com.feed_the_beast.ftbquests.gui.tree.ButtonChapter;
import com.feed_the_beast.ftbquests.gui.tree.ButtonExpandedChapter;
import com.feed_the_beast.ftbquests.gui.tree.GuiQuestTree;
import com.feed_the_beast.ftbquests.net.MessageSyncEditingMode;
import com.feed_the_beast.ftbquests.net.edit.MessageEditBookTheme;
import com.feed_the_beast.ftbquests.quest.ChangeProgress;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.reward.ItemReward;
import com.feed_the_beast.ftbquests.quest.task.CheckmarkTask;
import com.feed_the_beast.ftbquests.quest.task.ItemTask;
import com.feed_the_beast.ftbquests.quest.theme.BookThemeSettings;
import com.feed_the_beast.ftbquests.quest.theme.ThemeLoader;
import com.feed_the_beast.ftbquests.quest.theme.property.ThemeProperties;
import com.feed_the_beast.ftbquests.util.ServerQuestData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.input.Mouse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.ftbquests.acceptance.AcceptanceMod.require;

/** Copy verification/fixtures/themes into a fresh client instance before launching. */
@SideOnly(Side.CLIENT)
public final class AcceptanceThemes
{
    private static final int CHAPTER = 0x7E100000;
    private static final int QUEST = CHAPTER + 0x100;
    private static final String JOURNAL = "ftbquests:field_journal";
    private static final String HARBOR = "ftbquests:cloud_harbor";
    private static final String LOCAL = "local:theme_probe";
    private static final String[] PRESETS = {"observatory", "field_journal", "cloud_harbor", "classic"};
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Path config = Path.of("config/ftbquests/client.cfg");
    private GuiQuestTree tree;
    private Quest viewed;
    private double centerX, centerY;
    private int ticks, waitUntil, stage, preset;
    private volatile Throwable failure;
    private boolean captureCanvas;
    private String pendingScreenshot;

    static void install() { MinecraftForge.EVENT_BUS.register(new AcceptanceThemes()); }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END && pendingScreenshot != null && mc.currentScreen instanceof GuiWrapper)
        {
            screenshot(pendingScreenshot);
            pendingScreenshot = null;
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || stage == 100) return;
        try
        {
            if (++ticks > 2400) throw new AssertionError("Theme validation timed out at " + stage);
            if (failure != null) throw new AssertionError("Creating theme fixture", failure);
            if (ticks < waitUntil) return;
            switch (stage)
            {
                case 0 -> {
                    if (!(mc.currentScreen instanceof GuiMainMenu)) return;
                    require(ThemeLoader.getThemeIds().containsAll(List.of("ftbquests:classic", "ftbquests:observatory",
                            "ftbquests:field_journal", "ftbquests:cloud_harbor", "themeprobe:violet", "local:theme_probe")), "Theme discovery");
                    require(ThemeLoader.getActiveId().equals("local:theme_probe"), "Config default on cold startup");
                    require(ThemeProperties.CANVAS_GRADIENT_TOP.get().rgb() == 0x220F33, "Parent theme from resource pack");
                    require(ThemeProperties.ACCENT_COLOR.get().rgb() == 0xD4A5EA, "Local themed variable");
                    mc.gameSettings.guiScale = 2;
                    VisualConfig.detailPanelAnimation = false;
                    VisualConfig.smoothZoom = false;
                    mc.launchIntegratedServer("theme-acceptance", "Quest Theme Acceptance", new WorldSettings(19, GameType.CREATIVE, false, false, WorldType.FLAT));
                    stage = 1;
                }
                case 1 -> {
                    if (mc.player == null || !ClientQuestFile.existsWithTeam()) return;
                    mc.getIntegratedServer().addScheduledTask(() -> {
                        try { createBook(); }
                        catch (Throwable ex) { failure = ex; }
                    });
                    stage = 2;
                }
                case 2 -> {
                    if (!ClientQuestFile.existsWithTeam() || ClientQuestFile.INSTANCE.getQuest(QUEST) == null) return;
                    tree = ClientQuestFile.INSTANCE.questTreeGui;
                    tree.selectChapter(ClientQuestFile.INSTANCE.getChapter(CHAPTER));
                    viewed = ClientQuestFile.INSTANCE.getQuest(QUEST);
                    tree.openGui();
                    tree.viewQuest(viewed);
                    tree.addZoom(1);
                    waitUntil = ticks + 8;
                    stage = 3;
                }
                case 3 -> {
                    tree.questPanel.scrollTo(.2, .35);
                    tree.questPanel.updateCenter();
                    centerX = tree.questPanel.centerQuestX;
                    centerY = tree.questPanel.centerQuestY;
                    require(ThemeProperties.QUEST_NODE_BORDER.get(viewed).rgb() == 0xF2C7FF, "Inherited tag selector");
                    require(ThemeProperties.QUEST_NODE_BORDER.get(ClientQuestFile.INSTANCE.getQuest(QUEST + 1)).rgb() != 0xF2C7FF, "AND selector was applied to an unrelated quest");
                    screenshot("custom-theme");
                    openPicker();
                    pendingScreenshot = "theme-picker";
                    waitUntil = ticks + 6;
                    stage = 4;
                }
                case 4 -> {
                    if (pendingScreenshot != null) return;
                    click(gui(), I18n.format("ftbquests.theme." + PRESETS[preset]));
                    waitUntil = ticks + 8;
                    stage = 5;
                }
                case 5 -> {
                    require(gui() == tree && tree.getViewedQuest() == viewed, "Return to the same open detail");
                    require(tree.selectedChapter == viewed.chapter && tree.zoom == 20, "Chapter and zoom survived selection");
                    tree.questPanel.updateCenter();
                    require(Math.abs(tree.questPanel.centerQuestX - centerX) < .02 && Math.abs(tree.questPanel.centerQuestY - centerY) < .02, "Viewport center survived selection");
                    String id = "ftbquests:" + PRESETS[preset];
                    require(ThemeLoader.getActiveId().equals(id) && readSelection().equals(id), "Theme selection and disk settings: " + id);
                    require((tree.chapterPanel.width > 20) == !id.equals(ThemeLoader.CLASSIC), "Chapter layout changed with the theme");
                    if (!id.equals(ThemeLoader.CLASSIC))
                    {
                        require(chapterButton(CHAPTER + 1).posX > chapterButton(CHAPTER).posX, "Subchapter indent for " + id);
                        require(chapterButton(CHAPTER + 3) == null, "Hidden subchapter appears for " + id);
                    }
                    if (preset == 0 || preset == 2) {
                        require(tree.viewQuestPanel.posX + tree.viewQuestPanel.width < tree.width
                                && tree.questPanel.posX + tree.questPanel.width < tree.viewQuestPanel.posX, "Detail dock leaves its own canvas");
                        require(tree.viewQuestPanel.panelTasks.widgets.size() >= 2, "Task rows rendered in dock");
                        int x = tree.questPanel.posX + 8, y = tree.questPanel.posY + 8;
                        tree.updateGui(x, y, 0);
                        require(tree.mousePressed(MouseButton.LEFT) && tree.grabbed != 0 && tree.getViewedQuest() == viewed,
                                "Panning can begin with docked detail open");
                        tree.mouseReleased(MouseButton.LEFT);
                    }
                    screenshot(PRESETS[preset] + (preset == 1 ? "-detail" : ""));
                    if (preset == 1 && !captureCanvas) {
                        tree.closeQuest();
                        waitUntil = ticks + 6;
                        stage = 51;
                        return;
                    }
                    if (++preset < PRESETS.length)
                    {
                        openPicker();
                        click(gui(), I18n.format("ftbquests.theme." + PRESETS[preset]));
                        waitUntil = ticks + 8;
                    }
                    else
                    {
                        openPicker();
                        click(gui(), I18n.format("ftbquests.theme.use_default"));
                        require(readSelection().isEmpty() && ThemeLoader.getActiveId().equals("local:theme_probe"), "Reset to pack default");
                        stage = 6;
                    }
                }
                case 51 -> {
                    screenshot("field_journal");
                    tree.viewQuest(viewed);
                    captureCanvas = true;
                    waitUntil = ticks + 6;
                    stage = 5;
                }
                case 6 -> {
                    Path fixture = config.resolveSibling("themes/theme_probe.txt");
                    Files.writeString(fixture, Files.readString(fixture).replace("#D4A5EA", "#91D6C8"));
                    openPicker();
                    click(gui(), I18n.format("ftbquests.gui.reload_theme"));
                    require(ThemeProperties.ACCENT_COLOR.get().rgb() == 0x91D6C8, "Theme author edits reloaded on screen");
                    VisualSettings.selectTheme("missing:theme");
                    require(ThemeLoader.getActiveId().equals("local:theme_probe"), "Missing personal selection fell back to pack default");
                    VisualSettings.selectTheme("");
                    gui().closeGui(true);
                    require(gui() == tree && tree.getViewedQuest() == viewed, "Reload kept the open book");
                    mc.gameSettings.guiScale = 4;
                    mc.resize(mc.displayWidth, mc.displayHeight);
                    waitUntil = ticks + 8;
                    stage = 7;
                }
                case 7 -> {
                    require(tree.viewQuestPanel.posX == (tree.width - tree.viewQuestPanel.width) / 2, "Compact screen detail fallback");
                    screenshot("compact");
                    tree.closeQuest();
                    mc.gameSettings.guiScale = 2;
                    mc.resize(mc.displayWidth, mc.displayHeight);
                    VisualSettings.selectTheme(HARBOR);
                    stage = 8;
                }
                case 8 -> {
                    tree.updateGui(-1, -1, 0);
                    ButtonChapter root = chapterButton(CHAPTER);
                    clickAt(tree, root, root.width - 10, root.height / 2);
                    require(chapterButton(CHAPTER + 1) == null, "Collapse hides the subchapter row");
                    root = chapterButton(CHAPTER);
                    clickAt(tree, root, root.width - 10, root.height / 2);
                    ButtonChapter child = chapterButton(CHAPTER + 1);
                    require(child != null, "Expand restores the subchapter row");
                    clickAt(tree, child, child.width / 2, child.height / 2);
                    require(tree.selectedChapter.id == CHAPTER + 1, "Subchapter click opens its own canvas");
                    pendingScreenshot = "subchapter-selected";
                    stage = 9;
                }
                case 9 -> {
                    if (pendingScreenshot != null) return;
                    VisualSettings.selectTheme(ThemeLoader.CLASSIC);
                    tree.updateGui(-1, -1, 0);
                    require(chapterButton(CHAPTER + 1) == null, "Classic retains icon navigation for groups");
                    VisualConfig.chapterPanelAnimation = false;
                    ButtonChapter root = chapterButton(CHAPTER);
                    int x = root.getX() + root.width / 2, y = root.getY() + root.height / 2;
                    Mouse.setCursorPosition(x * mc.displayWidth / tree.width, mc.displayHeight - 1 - y * mc.displayHeight / tree.height);
                    tree.updateGui(x, y, 0);
                    tree.chapterHoverPanel.tick();
                    require(tree.chapterHoverPanel.widgets.stream().anyMatch(row -> row instanceof ButtonExpandedChapter item && item.chapter.id == CHAPTER + 1),
                            "Classic hover displays the subchapter");
                    require(tree.chapterHoverPanel.widgets.stream().noneMatch(row -> row instanceof ButtonExpandedChapter item && item.chapter.id == CHAPTER + 3),
                            "Classic hover filters hidden subchapters");
                    pendingScreenshot = "classic-subchapters";
                    stage = 10;
                }
                case 10 -> {
                    if (pendingScreenshot != null) return;
                    VisualSettings.selectTheme(JOURNAL);
                    setEditing(true);
                    stage = 11;
                }
                case 11 -> {
                    if (!ClientQuestFile.INSTANCE.canEdit()) return;
                    tree = ClientQuestFile.INSTANCE.questTreeGui;
                    if (gui() != tree) tree.openGui();
                    require(chapterButton(CHAPTER + 3) != null, "Editor can access hidden subchapters");
                    openThemeEditor();
                    click(gui(), ThemeLoader.getDisplayName(LOCAL));
                    click(gui(), I18n.format("ftbquests.theme.save_default"));
                    stage = 12;
                }
                case 12 -> {
                    if (!ClientQuestFile.INSTANCE.bookTheme.defaultId().equals(LOCAL)) return;
                    require(ThemeLoader.getDefaultId().equals(LOCAL) && ThemeLoader.getActiveId().equals(JOURNAL), "Unlocked book default respects personal choice");
                    VisualSettings.selectTheme("");
                    require(ThemeLoader.getActiveId().equals(LOCAL), "Use Pack Default follows the quest book");
                    VisualSettings.selectTheme(JOURNAL);
                    openThemeEditor();
                    click(gui(), I18n.format("ftbquests.theme.cloud_harbor"));
                    click(gui(), I18n.format("ftbquests.theme.lock_default"));
                    pendingScreenshot = "default-theme-editor";
                    stage = 13;
                }
                case 13 -> {
                    if (pendingScreenshot != null) return;
                    click(gui(), I18n.format("ftbquests.theme.save_default"));
                    stage = 14;
                }
                case 14 -> {
                    if (!ThemeLoader.isLocked()) return;
                    require(ThemeLoader.getActiveId().equals(HARBOR) && readSelection().equals(JOURNAL), "Lock overrides and preserves the saved personal theme");
                    setEditing(false);
                    stage = 15;
                }
                case 15 -> {
                    if (ClientQuestFile.INSTANCE.canEdit()) return;
                    tree = ClientQuestFile.INSTANCE.questTreeGui;
                    if (gui() != tree) tree.openGui();
                    openPicker();
                    require(find(gui(), I18n.format("ftbquests.theme.edit_default")) == null, "Theme editor requires editing mode");
                    require(!find(gui(), I18n.format("ftbquests.theme.cloud_harbor")).isEnabled(), "Locked theme row is read-only");
                    VisualSettings.selectTheme(ThemeLoader.CLASSIC);
                    require(ThemeLoader.getActiveId().equals(HARBOR) && readSelection().equals(JOURNAL), "Personal picker cannot bypass the lock");
                    new MessageEditBookTheme(ClientQuestFile.INSTANCE.bookTheme, BookThemeSettings.INHERIT).sendToServer();
                    pendingScreenshot = "locked-theme";
                    waitUntil = ticks + 10;
                    stage = 16;
                }
                case 16 -> {
                    require(ThemeLoader.isLocked(), "Server rejected a theme edit from a player outside editing mode");
                    mc.loadWorld(null);
                    mc.displayGuiScreen(new GuiMainMenu());
                    stage = 17;
                }
                case 17 -> {
                    if (mc.isIntegratedServerRunning()) return;
                    require(ThemeLoader.getActiveId().equals(JOURNAL), "Disconnect restores the personal theme");
                    mc.launchIntegratedServer("theme-acceptance", "Quest Theme Acceptance", null);
                    stage = 18;
                }
                case 18 -> {
                    if (mc.player == null || !ClientQuestFile.existsWithTeam() || !ClientQuestFile.INSTANCE.bookTheme.locked()) return;
                    require(ThemeLoader.getActiveId().equals(HARBOR), "Locked default persisted on disk and synced on rejoin");
                    setEditing(true);
                    stage = 19;
                }
                case 19 -> {
                    if (!ClientQuestFile.INSTANCE.canEdit()) return;
                    tree = ClientQuestFile.INSTANCE.questTreeGui;
                    tree.openGui();
                    openThemeEditor();
                    click(gui(), I18n.format("ftbquests.theme.unlock_default"));
                    click(gui(), I18n.format("ftbquests.theme.save_default"));
                    stage = 20;
                }
                case 20 -> {
                    if (ThemeLoader.isLocked()) return;
                    require(ThemeLoader.getActiveId().equals(JOURNAL) && readSelection().equals(JOURNAL), "Unlock restores the player's saved theme");
                    openThemeEditor();
                    click(gui(), I18n.format("ftbquests.theme.inherit_config"));
                    click(gui(), I18n.format("ftbquests.theme.save_default"));
                    stage = 21;
                }
                case 21 -> {
                    if (!ClientQuestFile.INSTANCE.bookTheme.equals(BookThemeSettings.INHERIT)) return;
                    require(ThemeLoader.getDefaultId().equals(LOCAL), "Author can restore client configuration fallback");
                    AcceptanceMod.report("PASS", "Four rendered presets, grouped chapter navigation, hidden entries, compact layout, custom themes, editor default and lock, player permission, disk persistence and rejoin", null);
                    stage = 100;
                    mc.shutdown();
                }
                default -> throw new IllegalStateException();
            }
        }
        catch (Throwable ex)
        {
            AcceptanceMod.report("FAIL", "Theme validation stage " + stage, ex);
            stage = 100;
            mc.shutdown();
        }
    }

    private void createBook()
    {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        String[] titles = {"星图测绘站", "起航准备与远洋航线档案", "矿物勘探", "内部测试章节", "自动化工坊", "远航补给", "基地扩建", "群星归档"};
        Item[] icons = {Items.COMPASS, Items.BOOK, Items.IRON_PICKAXE, Items.REDSTONE, Items.CLOCK, Items.BOAT, Items.DIAMOND, Items.MAP};
        double[][] positions = {
            {0,0}, {-2.2,-1.5}, {1.7,-2}, {-2.7,.3}, {2.5,-.1}, {-.3,1.9},
            {-3.5,-2.8}, {2,-3.3}, {-3.8,1.8}, {3.6,1.4}, {-1.9,2.8}, {1.5,2.9}, {-.2,3.7}
        };
        String[] nodes = {"校准天文罗盘", "测绘站登记", "绘制初版星图", "山脊测点", "塔台信标", "首条航线", "拾取旧记录", "记录方位角", "布设地平标记", "灯塔照明", "检查航线", "向导与补给", "归档观测数据"};
        for (int i = 0; i < titles.length; i++)
        {
            Chapter chapter = new Chapter(file);
            chapter.id = CHAPTER + i;
            chapter.title = titles[i];
            chapter.icon = new ItemStack(icons[i]);
            if (i >= 1 && i <= 3) chapter.group = file.chapters.get(0);
            if (i == 3) chapter.alwaysInvisible = true;
            if (i == 1) chapter.subtitle.add("在航线档案中记录首航的物资、节点和观测结果。");
            chapter.onCreated();
            for (int n = 0; n < (i == 0 ? positions.length : 1); n++)
            {
                Quest quest = new Quest(chapter);
                quest.id = QUEST + i * 32 + n;
                quest.x = positions[n][0];
                quest.y = positions[n][1];
                quest.title = nodes[n];
                quest.shape = n == 0 ? "rsquare" : n == 3 || n == 4 ? "hexagon" : "circle";
                quest.size = n == 0 ? 1.27 : n <= 5 ? 1.0 : .74;
                quest.icon = new ItemStack(icons[n % icons.length]);
                if (quest.id == QUEST)
                {
                    quest.getTags().add("milestone");
                    quest.description.add("按测绘站的记录校准罗盘。完成后，三条航线将同步开放。");
                }
                quest.onCreated();
                CheckmarkTask task = new CheckmarkTask(quest);
                task.id = quest.id + 0x1000;
                if (quest.id == QUEST) task.title = "读完站内导航手册";
                task.onCreated();
                if (quest.id == QUEST)
                {
                    ItemTask item = new ItemTask(quest);
                    item.id = QUEST + 0x1800;
                    item.title = "准备一枚罗盘";
                    item.onlyFromCrafting = EnumTristate.DEFAULT;
                    item.items.add(new ItemStack(Items.COMPASS));
                    item.onCreated();
                }
                ItemReward reward = new ItemReward(quest);
                reward.id = quest.id + 0x2000;
                reward.item = n == 0 ? new ItemStack(Items.MAP) : new ItemStack(Items.PAPER);
                if (quest.id == QUEST) reward.title = "航线草图";
                reward.onCreated();
            }
        }
        file.refreshIDMap();
        int[][] dependencies = {{0,1},{0,2},{1,6},{2,7},{3,0},{4,0},{5,0},{8,3},{9,4},{10,5},{11,5},{12,10},{12,11}};
        for (int[] link : dependencies) file.getQuest(QUEST + link[0]).dependencies.add(file.getQuest(QUEST + link[1]));
        file.clearCachedData();
        var player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
        for (int done : new int[]{1, 2, 6, 7, 32, 64}) file.getTask(QUEST + 0x1000 + done).changeProgress(file.getData(player), ChangeProgress.COMPLETE);
        file.getTask(QUEST + 0x1000).changeProgress(file.getData(player), ChangeProgress.COMPLETE);
        file.save();
        ServerQuestData.onPlayerLoggedIn(new ForgePlayerLoggedInEvent(Universe.get().getPlayer(player)));
    }

    private void openPicker()
    {
        click(tree, I18n.format("ftbquests.theme.choose"));
        require(gui() instanceof GuiSelectTheme, "Theme button opened the picker");
    }

    private GuiBase gui() { return ((GuiWrapper) mc.currentScreen).getGui(); }

    private void openThemeEditor()
    {
        openPicker();
        click(gui(), I18n.format("ftbquests.theme.edit_default"));
    }

    private ButtonChapter chapterButton(int id)
    {
        return tree.chapterPanel.widgets.stream().filter(widget -> widget instanceof ButtonChapter row && row.chapter.id == id)
                .map(ButtonChapter.class::cast).findFirst().orElse(null);
    }

    private void setEditing(boolean enabled)
    {
        mc.getIntegratedServer().addScheduledTask(() -> {
            try
            {
                var player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                NBTUtils.getPersistedData(player, true).setBoolean("ftbquests_editing_mode", enabled);
                new MessageSyncEditingMode(enabled).sendTo(player);
            }
            catch (Throwable ex) { failure = ex; }
        });
    }

    private void click(GuiBase screen, String title)
    {
        require(gui() == screen, "Wrong screen for " + title);
        screen.updateGui(-1, -1, 0);
        Button button = find(screen, title);
        require(button != null, "Missing button " + title);
        clickAt(screen, button, button.width / 2, button.height / 2);
    }

    private void clickAt(GuiBase screen, Button button, int localX, int localY)
    {
        int x = button.getX() + localX;
        int y = button.getY() + localY;
        screen.updateGui(x, y, 0);
        require(button.isMouseOver(), "Cannot hover " + button.getTitle() + " at " + x + ", " + y + " in " + screen.width + "x" + screen.height);
        require(screen.mousePressed(MouseButton.LEFT), "Click was not handled for " + button.getTitle());
    }

    private Button find(Panel panel, String title)
    {
        for (Widget widget : panel.widgets)
        {
            if (widget instanceof Button button && button.getTitle().equals(title)) return button;
            if (widget instanceof Panel child)
            {
                Button button = find(child, title);
                if (button != null) return button;
            }
        }
        return null;
    }

    private String readSelection()
    {
        Configuration settings = new Configuration(config.toFile());
        settings.load();
        return settings.get("visual", "theme", "").getString();
    }

    private void screenshot(String name)
    {
        require(GL11.glGetError() == 0, "OpenGL error before " + name);
        ScreenShotHelper.saveScreenshot(mc.gameDir, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }
}
