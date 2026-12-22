package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.events.player.ForgePlayerLoggedInEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamLoadedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamSavedEvent;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.ContextMenu;
import com.feed_the_beast.ftblib.lib.gui.GuiBase;
import com.feed_the_beast.ftblib.lib.gui.IGuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.gui.misc.GuiSelectFluid;
import com.feed_the_beast.ftblib.lib.math.Ticks;
import com.feed_the_beast.ftblib.lib.util.NBTUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.block.FTBQuestsBlocks;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.gui.GuiEditRewardTable;
import com.feed_the_beast.ftbquests.gui.tree.ButtonAddReward;
import com.feed_the_beast.ftbquests.gui.tree.ButtonAddTask;
import com.feed_the_beast.ftbquests.gui.tree.ButtonReward;
import com.feed_the_beast.ftbquests.gui.tree.ButtonTask;
import com.feed_the_beast.ftbquests.gui.tree.GuiQuestTree;
import com.feed_the_beast.ftbquests.net.MessageSubmitTask;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.loot.WeightedReward;
import com.feed_the_beast.ftbquests.quest.reward.ItemReward;
import com.feed_the_beast.ftbquests.quest.task.FindStructureTask;
import com.feed_the_beast.ftbquests.quest.task.ItemTask;
import com.feed_the_beast.ftbquests.quest.task.MissingTask;
import com.feed_the_beast.ftbquests.quest.task.ObservationTask;
import com.feed_the_beast.ftbquests.tile.TileQuestChest;
import com.feed_the_beast.ftbquests.tile.TileTaskScreenCore;
import com.feed_the_beast.ftbquests.util.EditHistory;
import com.feed_the_beast.ftbquests.util.FTBQuestsInventoryListener;
import com.feed_the_beast.ftbquests.util.ObservationRay;
import com.feed_the_beast.ftbquests.util.RayMatcher;
import com.feed_the_beast.ftbquests.util.ServerQuestData;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;

import java.util.Map;
import java.util.stream.Stream;

import static dev.ftbquests.acceptance.AcceptanceMod.require;

/** Runs on the reobfuscated product, with a real integrated world and server packet handling. */
@SideOnly(Side.CLIENT)
public final class AcceptanceReferred
{
    private static final int LEGACY = 0x67000002, LEGACY_TASK = 0x67000003, MISSING = 0x67000004, LEGACY_REWARD = 0x67000005;
    private static final int CHAPTER = 0x66000001, SOURCE = 0x66000002, ITEM = 0x66000003, PASTE = 0x66000004;
    private static final int LOOK_QUEST = 0x66000005, LOOK = 0x66000006, FIND_QUEST = 0x66000007, FIND = 0x66000008;
    private static final int LOOK_TICKS = 32;
    private final Minecraft mc = Minecraft.getMinecraft();
    private int step, ticks, waitUntil;
    private volatile boolean serverDone;
    private volatile Throwable failure;
    private Map<Integer, NBTTagCompound> oldDefinitions;
    private BlockPos platform;
    private long occludedSince;

    public static void install() { MinecraftForge.EVENT_BUS.register(new AcceptanceReferred()); }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || step == 100) return;
        ticks++;
        try
        {
            if (failure != null) throw new AssertionError("Integrated server check failed", failure);
            require(ticks < 2400, "Timed out at stage " + step);
            if (step == 0 && mc.currentScreen instanceof GuiMainMenu)
            {
                step = 1;
                mc.launchIntegratedServer("referred-acceptance", "Referred feature acceptance",
                        new WorldSettings(8L, GameType.CREATIVE, true, false, WorldType.FLAT));
            }
            else if (step == 1 && mc.player != null && ClientQuestFile.exists())
            {
                step = 2;
                server(this::setup);
            }
            else if (step == 2 && serverDone && ClientQuestFile.INSTANCE.getTask(ITEM) instanceof ItemTask item)
            {
                require(item.taskScreenOnly && item.ignoreMetadata && ClientQuestFile.INSTANCE.canEdit(), "The new item options or editor state were not synchronized");
                selectWater();
                new MessageSubmitTask(ITEM).sendToServer();
                new MessageSubmitTask(LOOK).sendToServer();
                new MessageSubmitTask(FIND).sendToServer();
                waitUntil = ticks + 90;
                step = 3;
            }
            else if (step == 3 && ticks >= waitUntil)
            {
                server(this::testDeliveryAndExposeLiquid);
                step = 4;
            }
            else if (step == 4 && serverDone && progressOnClient(LOOK) == 1L)
            {
                copyAndPasteEntries();
                copyWeightedRow();
                step = 5;
            }
            else if (step == 5 && ClientQuestFile.INSTANCE.getQuest(PASTE).tasks.size() == 1
                    && ClientQuestFile.INSTANCE.getQuest(PASTE).rewards.size() == 1)
            {
                server(this::testGeneratedVillage);
                step = 6;
            }
            else if (step == 6 && serverDone && progressOnClient(FIND) == 1L)
            {
                server(this::saveAndReload);
                step = 7;
            }
            else if (step == 7 && serverDone)
            {
                finish("PASS", "Task screen hand and item capability delivery; inventory/book/chest rejection; fluid selector, flowing and occluded liquid rays, timed observation; generated village; GUI task/reward copies with new IDs, weighted row copy; saved definitions, team progress and claim reloaded", null);
            }
        }
        catch (Throwable error) { finish("FAIL", "Referred feature stage " + step, error); }
    }

    private void setup(EntityPlayerMP player)
    {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        require(file.getQuest(LEGACY) != null && file.getTask(MISSING) instanceof MissingTask, "Legacy fixture or missing-task placeholder was not loaded");
        oldDefinitions = AcceptanceMod.snapshot(file);
        Chapter chapter = new Chapter(file);
        chapter.id = CHAPTER;
        chapter.title = "Referred acceptance";
        chapter.onCreated();
        ItemTask item = new ItemTask(quest(chapter, SOURCE, 0));
        NBTTagCompound itemDefinition = new NBTTagCompound();
        itemDefinition.setString("clipboard_extension", "kept");
        item.readDataPreservingUnknown(itemDefinition);
        item.items.add(new ItemStack(Items.DYE, 1, 0));
        item.count = 2L;
        item.taskScreenOnly = true;
        item.ignoreMetadata = true;
        item.id = ITEM;
        item.onCreated();
        quest(chapter, PASTE, 4);
        ObservationTask look = new ObservationTask(quest(chapter, LOOK_QUEST, 8));
        look.id = LOOK;
        look.matcher.type = RayMatcher.Type.FLUID;
        look.matcher.match = "lava";
        look.timer = Ticks.get(LOOK_TICKS);
        look.onCreated();
        FindStructureTask find = new FindStructureTask(quest(chapter, FIND_QUEST, 12));
        find.id = FIND;
        find.target = FindStructureTask.Target.VILLAGE;
        find.onCreated();
        file.refreshIDMap();

        var world = player.getServerWorld();
        platform = new BlockPos(player.getPosition().getX(), 75, player.getPosition().getZ());
        world.setBlockState(platform.down(), Blocks.STONE.getDefaultState());
        BlockPos fluid = platform.add(0, 1, 4);
        world.setBlockState(fluid, Blocks.FLOWING_WATER.getDefaultState().withProperty(BlockLiquid.LEVEL, 3), 2);
        Vec3d start = new Vec3d(platform.getX() + .5, platform.getY() + 1.25, platform.getZ() + .5);
        RayMatcher flowing = new RayMatcher();
        flowing.type = RayMatcher.Type.FLUID;
        flowing.match = "water";
        require(flowing.matchesLiquid(ObservationRay.liquid(world, start, start.add(0, 0, 5))), "A shallow flowing water block was not seen");
        world.setBlockState(fluid, Blocks.WATER.getDefaultState(), 2);
        world.setBlockState(platform.add(0, 1, 2), Blocks.STONE.getDefaultState(), 2);
        player.connection.setPlayerLocation(platform.getX() + .5, platform.getY(), platform.getZ() + .5, 0F, 0F);
        occludedSince = world.getTotalWorldTime();

        var data = file.getData(player.getUniqueID());
        data.getTaskData(file.getTask(LEGACY_TASK)).setProgress(1L);
        data.claimReward(player, file.getReward(LEGACY_REWARD), false);
        require(data.isRewardClaimed(player.getUniqueID(), file.getReward(LEGACY_REWARD)), "Legacy claim fixture did not complete");
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.DYE, 1, 2));
        FTBQuestsInventoryListener.detect(player, player.getHeldItemMainhand(), 0);
        NBTUtils.getPersistedData(player, true).setBoolean("ftbquests_editing_mode", true);
        ServerQuestData.onPlayerLoggedIn(new ForgePlayerLoggedInEvent(Universe.get().getPlayer(player)));
    }

    private void testDeliveryAndExposeLiquid(EntityPlayerMP player)
    {
        var file = ServerQuestFile.INSTANCE;
        var data = file.getData(player.getUniqueID());
        var world = player.getServerWorld();
        require(world.getTotalWorldTime() - occludedSince > LOOK_TICKS, "Did not wait long enough to test the occluder");
        require(data.getTaskData(file.getTask(LOOK)).progress == 0L, "Liquid observation accepted a wall or a book submission");
        require(data.getTaskData(file.getTask(FIND)).progress == 0L, "Structure task completed outside a structure");
        var item = file.getTask(ITEM);
        var progress = data.getTaskData(item);
        require(progress.progress == 0L && player.getHeldItemMainhand().getCount() == 1, "Inventory or book submitted a screen-only item");
        BlockPos chestPos = platform.add(-2, 0, 0);
        world.setBlockState(chestPos, FTBQuestsBlocks.CHEST.getDefaultState());
        TileQuestChest chest = (TileQuestChest) world.getTileEntity(chestPos);
        chest.team = data.getTeamID();
        ItemStack dye = new ItemStack(Items.DYE, 1, 2);
        require(chest.insertItem(0, dye, false) == dye && progress.progress == 0L, "Shared quest chest submitted a screen-only item");

        BlockPos pos = platform.add(2, 0, 0);
        world.setBlockState(pos, FTBQuestsBlocks.SCREEN.getDefaultState());
        TileTaskScreenCore screen = (TileTaskScreenCore) world.getTileEntity(pos);
        screen.team = data.getTeamID();
        screen.task = ITEM;
        require(FTBQuestsBlocks.SCREEN.onBlockActivated(world, pos, world.getBlockState(pos), player,
                EnumHand.MAIN_HAND, screen.getFacing(), .5F, .5F, .5F), "Linked task screen did not handle the click");
        require(player.getHeldItemMainhand().isEmpty() && progress.progress == 1L, "Screen click did not consume the held item");
        var capability = screen.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.DOWN);
        require(capability != null && capability.insertItem(0, dye, true).isEmpty() && progress.progress == 1L, "Pipe simulation changed progress or could not insert");
        require(capability.insertItem(0, dye, false).isEmpty() && progress.isComplete(), "Pipe delivery did not finish the screen-only task");
        world.setBlockState(platform.add(0, 1, 2), Blocks.AIR.getDefaultState(), 2);
        var look = (ObservationTask) file.getTask(LOOK);
        require(look.matcher.type == RayMatcher.Type.FLUID && look.matcher.match.equals("water"), "Fluid selector edit did not reach the server");
        require(look.matcher.matchesLiquid(ObservationRay.liquid(player)), "The player's unobstructed view did not hit water");
    }

    private void selectWater()
    {
        var file = ClientQuestFile.INSTANCE;
        GuiQuestTree tree = file.questTreeGui;
        tree.open(file.getQuest(LOOK_QUEST), false);
        ((Button) tree.viewQuestPanel.panelTasks.widgets.stream().filter(ButtonTask.class::isInstance).findFirst().orElseThrow()).onClicked(MouseButton.RIGHT);
        select(tree, "ftbquests.task.ftbquests.observation.select_fluid");
        GuiBase selector = ((IGuiWrapper) mc.currentScreen).getGui();
        require(selector instanceof GuiSelectFluid, "Observation did not open the fluid picker");
        Button water = (Button) widgets(selector).filter(w -> w.getIngredientUnderMouse() instanceof FluidStack stack
                && stack.getFluid() == FluidRegistry.WATER).findFirst().orElseThrow();
        water.onClicked(MouseButton.LEFT);
        mc.displayGuiScreen(null);
    }

    private void copyAndPasteEntries()
    {
        var file = ClientQuestFile.INSTANCE;
        GuiQuestTree tree = file.questTreeGui;
        tree.open(file.getQuest(SOURCE), false);
        ((Button) tree.viewQuestPanel.panelTasks.widgets.stream().filter(ButtonTask.class::isInstance).findFirst().orElseThrow()).onClicked(MouseButton.RIGHT);
        select(tree, "ftbquests.clipboard.copy_task");
        tree.open(file.getQuest(LEGACY), false);
        ((Button) tree.viewQuestPanel.panelRewards.widgets.stream().filter(ButtonReward.class::isInstance).findFirst().orElseThrow()).onClicked(MouseButton.RIGHT);
        select(tree, "ftbquests.clipboard.copy_reward");
        tree.open(file.getQuest(PASTE), false);
        ((Button) tree.viewQuestPanel.panelTasks.widgets.stream().filter(ButtonAddTask.class::isInstance).findFirst().orElseThrow()).onClicked(MouseButton.LEFT);
        select(tree, "ftbquests.clipboard.paste_task");
        ((Button) tree.viewQuestPanel.panelRewards.widgets.stream().filter(ButtonAddReward.class::isInstance).findFirst().orElseThrow()).onClicked(MouseButton.LEFT);
        select(tree, "ftbquests.clipboard.paste_reward");
        mc.displayGuiScreen(null);
    }

    private void copyWeightedRow()
    {
        RewardTable table = new RewardTable(ClientQuestFile.INSTANCE);
        ItemReward item = new ItemReward(table.fakeQuest, new ItemStack(Items.EMERALD));
        item.count = 3;
        table.rewards.add(new WeightedReward(item, 17));
        GuiEditRewardTable gui = new GuiEditRewardTable(table, () -> {});
        gui.openGui();
        button(gui, "ButtonWeightedReward").onClicked(MouseButton.RIGHT);
        select(gui, "ftbquests.clipboard.copy_reward");
        button(gui, "ButtonAddWeightedReward").onClicked(MouseButton.LEFT);
        select(gui, "ftbquests.clipboard.paste_reward");
        button(gui, "ButtonSaveRewardTable").onClicked(MouseButton.LEFT);
        require(table.rewards.size() == 2 && table.rewards.get(1).weight == 17
                && table.rewards.get(1).reward instanceof ItemReward copy && copy.count == 3
                && copy.item.getItem() == Items.EMERALD, "The reward editor did not preserve the copied definition and weight");
        mc.displayGuiScreen(null);
    }

    private static Button button(GuiBase gui, String type)
    {
        return (Button) widgets(gui).filter(w -> w.getClass().getSimpleName().equals(type)).findFirst().orElseThrow();
    }

    private static Stream<Widget> widgets(Panel panel)
    {
        return panel.widgets.stream().flatMap(w -> w instanceof Panel children ? widgets(children) : Stream.of(w));
    }

    private void testGeneratedVillage(EntityPlayerMP player)
    {
        var world = player.getServerWorld();
        BlockPos center = world.getChunkProvider().getNearestStructurePos(world, "Village", player.getPosition(), false);
        require(center != null, "Flat verification world did not have a village");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            world.getChunk((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
        for (int y = 4; y <= 9; y++) for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++)
        {
            BlockPos pos = new BlockPos(center.getX() + x, y, center.getZ() + z);
            if (!world.isAirBlock(pos) || !world.isAirBlock(pos.up()) || world.isAirBlock(pos.down())
                    || !FindStructureTask.Target.VILLAGE.contains(world, pos)) continue;
            player.connection.setPlayerLocation(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0F, 0F);
            return;
        }
        throw new AssertionError("No generated village component found near " + center);
    }

    private void saveAndReload(EntityPlayerMP player)
    {
        var file = ServerQuestFile.INSTANCE;
        var data = file.getData(player.getUniqueID());
        var paste = file.getQuest(PASTE);
        var item = paste.tasks.get(0);
        var reward = paste.rewards.get(0);
        require(item instanceof ItemTask copied && copied.taskScreenOnly && copied.ignoreMetadata && copied.count == 2L
                && item.id != ITEM && EditHistory.snapshot(item).getString("clipboard_extension").equals("kept"), "Pasted task definition or assigned ID was wrong");
        require(reward.id != LEGACY_REWARD && EditHistory.snapshot(reward).equals(EditHistory.snapshot(file.getReward(LEGACY_REWARD))), "Pasted reward definition or assigned ID was wrong");
        var definitions = AcceptanceMod.snapshot(file);
        oldDefinitions.forEach((id, nbt) -> require(nbt.equals(definitions.get(id)), "A legacy definition changed: " + Integer.toHexString(id)));
        ServerQuestData.onTeamSaved(new ForgeTeamSavedEvent(data.team));
        file.saveNow();
        file.readDataFull(file.getFolder());
        ServerQuestData.onTeamLoaded(new ForgeTeamLoadedEvent(data.team));
        require(definitions.equals(AcceptanceMod.snapshot(file)), "Definitions changed after disk reload");
        for (int id : new int[]{LEGACY_TASK, ITEM, LOOK, FIND, item.id})
        {
            long expected = id == item.id ? 0L : id == ITEM ? 2L : 1L;
            require(data.getTaskData(file.getTask(id)).progress == expected, "Progress changed at ID " + Integer.toHexString(id));
        }
        require(data.isRewardClaimed(player.getUniqueID(), file.getReward(LEGACY_REWARD))
                && !data.isRewardClaimed(player.getUniqueID(), file.getReward(reward.id)), "Legacy claim was lost or copied to a new reward");
    }

    private static Quest quest(Chapter chapter, int id, int x)
    {
        Quest quest = new Quest(chapter);
        quest.id = id;
        quest.x = x;
        quest.onCreated();
        return quest;
    }

    private static void select(GuiBase gui, String key)
    {
        var menu = (ContextMenu) gui.contextMenu;
        menu.items.stream().filter(item -> item.title.equals(I18n.format(key))).findFirst().orElseThrow().onClicked(menu, MouseButton.LEFT);
    }

    private long progressOnClient(int id)
    {
        var file = ClientQuestFile.INSTANCE;
        return file.self.getTaskData(file.getTask(id)).progress;
    }

    private void server(java.util.function.Consumer<EntityPlayerMP> operation)
    {
        serverDone = false;
        var server = mc.getIntegratedServer();
        server.addScheduledTask(() -> {
            try { operation.accept(server.getPlayerList().getPlayers().get(0)); serverDone = true; }
            catch (Throwable error) { failure = error; }
        });
    }

    private void finish(String result, String detail, Throwable error)
    {
        step = 100;
        AcceptanceMod.report(result, detail, error);
        mc.shutdown();
    }
}
