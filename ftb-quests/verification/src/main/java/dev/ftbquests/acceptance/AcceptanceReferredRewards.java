package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.events.player.ForgePlayerLoggedInEvent;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.ContextMenu;
import com.feed_the_beast.ftblib.lib.gui.GuiBase;
import com.feed_the_beast.ftblib.lib.gui.GuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.TextBox;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.util.NBTUtils;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.block.FTBQuestsBlocks;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.gui.GuiEditRewardTable;
import com.feed_the_beast.ftbquests.gui.GuiRewardTables;
import com.feed_the_beast.ftbquests.item.ItemLootCrate;
import com.feed_the_beast.ftbquests.util.ServerQuestData;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.reward.AllTableReward;
import com.feed_the_beast.ftbquests.quest.reward.LootReward;
import com.feed_the_beast.ftbquests.quest.reward.RandomReward;
import com.feed_the_beast.ftbquests.util.EditHistory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.stream.Stream;

import static dev.ftbquests.acceptance.AcceptanceMod.require;

/** Exercises real reward editor widgets and edit packets, then rolls on the integrated server. */
@SideOnly(Side.CLIENT)
public final class AcceptanceReferredRewards
{
    private static final int TABLE = 0x68000001, EXISTING = 0x68000002;
    private static final String GROUP = "ftbquests.reward_table.weight_group.";
    private static final String PRESET = "ftbquests.reward_table.loot_crate.preset";
    private final Minecraft mc = Minecraft.getMinecraft();
    private int step, ticks;
    private volatile boolean serverDone;
    private volatile boolean passed;
    private volatile Throwable failure;
    private Map<Integer, NBTTagCompound> before;
    private ItemStack originalBox;

    public static void install() { MinecraftForge.EVENT_BUS.register(new AcceptanceReferredRewards()); }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || step == 100) return;
        try
        {
            if (failure != null) throw new AssertionError("Integrated server verification", failure);
            require(++ticks < 1600, "Timed out waiting for editor or server at stage " + step);
            if (step == 0 && mc.currentScreen instanceof GuiMainMenu)
            {
                step = 1;
                mc.launchIntegratedServer("referred-rewards", "Referred reward acceptance",
                        new WorldSettings(17L, GameType.CREATIVE, true, false, WorldType.FLAT));
            }
            else if (step == 1 && mc.player != null && ClientQuestFile.exists())
            {
                step = 2;
                server(player -> {
                    ServerQuestFile file = ServerQuestFile.INSTANCE;
                    before = AcceptanceMod.snapshot(file);
                    originalBox = file.getRewardTable(TABLE).lootCrate.createStack();
                    NBTUtils.getPersistedData(player, true).setBoolean("ftbquests_editing_mode", true);
                    ServerQuestData.onPlayerLoggedIn(new ForgePlayerLoggedInEvent(Universe.get().getPlayer(player)));
                });
            }
            else if (step == 2 && serverDone && ClientQuestFile.INSTANCE.canEdit())
            {
                RewardTable existing = ClientQuestFile.INSTANCE.getRewardTable(EXISTING);
                require(existing.rewards.get(0).getWeightGroup().getId() == 41 && existing.rewards.get(0).getWeight() == 12,
                        "Full book sync did not load existing weight groups");
                require(before.get(EXISTING).equals(EditHistory.snapshot(existing)), "Full book sync lost group extensions");
                edit();
                step = 3;
            }
            else if (step == 3 && ClientQuestFile.INSTANCE.getRewardTable(TABLE).getWeightGroups().size() == 1)
            {
                // The server task runs after the queued edit, or retries on the next tick if the packet has not arrived yet.
                if (!serverDone) return;
                NBTTagCompound expected = EditHistory.snapshot(ClientQuestFile.INSTANCE.getRewardTable(TABLE));
                server(player -> {
                    ServerQuestFile file = ServerQuestFile.INSTANCE;
                    RewardTable table = file.getRewardTable(TABLE);
                    if (!expected.equals(EditHistory.snapshot(table))) return;
                    verifyTable(table);
                    Map<Integer, NBTTagCompound> saved = AcceptanceMod.snapshot(file);
                    before.forEach((id, definition) -> require(id == TABLE || definition.equals(saved.get(id)), "Unrelated definition changed"));
                    file.saveNow();
                    file.readDataFull(file.getFolder());
                    require(saved.equals(AcceptanceMod.snapshot(file)), "Reward-group or crate metadata changed on disk reload");
                    useRewards(player, file.getRewardTable(TABLE));
                    passed = true;
                });
                step = 4;
            }
            else if (step == 4 && serverDone)
            {
                if (passed) finish("PASS", "Reward-table editor: group equal weights, rename, shared weight, join/leave, grouped clipboard, manual rarity presets; complete book sync, edit packet and disk reload; random/all-table rewards, loot reward, hand-opened crate and automated opener", null);
                else step = 3;
            }
        }
        catch (Throwable error) { finish("FAIL", "Reward editor stage " + step, error); }
    }

    private void edit()
    {
        var original = ClientQuestFile.INSTANCE.getRewardTable(TABLE);
        GuiRewardTables tables = new GuiRewardTables();
        tables.openGui();
        click(tables, "Custom crate");
        choose(tables, I18n.format("selectServer.edit"));
        GuiEditRewardTable editor = (GuiEditRewardTable) current();
        require(I18n.hasKey(GROUP + "manage") && I18n.hasKey(PRESET + ".rare"), "The new menu labels were not localized");

        click(editor, I18n.format(GROUP + "manage"));
        GuiBase groups = current();
        click(groups, I18n.format(GROUP + "equal_weights"));
        String defaultGroup = I18n.format(GROUP + "default", 1);
        click(groups, I18n.format(GROUP + "label", defaultGroup, 3));
        choose(groups, I18n.format(GROUP + "rename"));
        enter("Pair");
        click(groups, I18n.format(GROUP + "label", "Pair", 3));
        choose(groups, I18n.format(GROUP + "set_weight"));
        enter("17");
        click(groups, I18n.format(GROUP + "back"));
        require(current() == editor, "Group management did not return to the editor");

        row(editor, "Iron row").onClicked(MouseButton.RIGHT);
        choose(editor, I18n.format(GROUP + "assign"));
        click(current(), I18n.format(GROUP + "label", "Pair", 17));
        List<String> tooltip = new ArrayList<>();
        row(editor, "Iron row").addMouseOverText(tooltip);
        require(tooltip.contains(I18n.format(GROUP + "member_of", "Pair"))
                && tooltip.stream().anyMatch(s -> s.contains(I18n.format("ftbquests.reward_table.weight") + ": 17")),
                "The joined row tooltip did not reflect its new weight group");
        row(editor, "Iron row").onClicked(MouseButton.RIGHT);
        choose(editor, I18n.format(GROUP + "assign"));
        click(current(), I18n.format(GROUP + "unassign"));
        row(editor, "Iron row").onClicked(MouseButton.RIGHT);
        choose(editor, I18n.format("ftbquests.reward_table.set_weight"));
        enter("1");

        row(editor, "Diamond row").onClicked(MouseButton.RIGHT);
        choose(editor, I18n.format("ftbquests.clipboard.copy_reward"));
        click(editor, I18n.format("gui.add"));
        choose(editor, I18n.format("ftbquests.clipboard.paste_reward"));

        click(editor, I18n.format(PRESET));
        choose(editor, I18n.format(PRESET + ".rare"));
        require(before.get(TABLE).equals(EditHistory.snapshot(original)), "Editing the draft changed the live table before saving");
        click(editor, I18n.format("gui.accept"));
        verifyTable(original);
        mc.displayGuiScreen(null);
    }

    private static void verifyTable(RewardTable table)
    {
        var rows = table.rewards;
        var group = table.getWeightGroups().iterator().next();
        require(group.getName().equals("Pair") && group.getWeight() == 17 && rows.size() == 4, "Wrong group name, weight or reward count");
        require(rows.get(0).getWeightGroup() == group && rows.get(1).getWeightGroup() == group
                && rows.get(2).getWeightGroup() == null && rows.get(2).getWeight() == 1
                && rows.get(3).getWeightGroup() == null && rows.get(3).getWeight() == 17,
                "Equal-weight grouping, explicit row assignment or clipboard weight did not persist");
        require(table.getTotalWeightLong(false) == 52 && table.getTotalWeightLong(true) == 57, "Incorrect per-reward group odds or empty odds");
        var box = table.lootCrate;
        require(box.getStringID().equals("custom_crate") && box.itemName.equals("Original box name")
                && box.color.rgb() == 0x0094FF && !box.glow && box.drops.passive == 50 && box.drops.monster == 200 && box.drops.boss == 0,
                "Applying Rare altered crate identity or did not update its visuals and drop weights");
        var definition = EditHistory.snapshot(table);
        var savedBox = definition.getCompoundTag("loot_crate");
        require(definition.hasKey("table_extension") && savedBox.hasKey("crate_extension") && savedBox.getCompoundTag("drops").hasKey("drop_extension")
                && EditHistory.snapshot(rows.get(3).reward).hasKey("row_extension"), "An unknown field was lost while editing the table");
    }

    private void useRewards(EntityPlayerMP player, RewardTable table)
    {
        verifyTable(table);
        player.inventory.clear();
        var world = player.getServerWorld();
        long empty = seed(s -> new Random(s).nextInt(57) < 5 && new Random(s).nextInt(52) < 17);
        long emerald = seed(s -> { int ticket = new Random(s).nextInt(57); return ticket >= 22 && ticket < 39; });
        var random = new RandomReward(table.fakeQuest);
        random.table = table;
        world.rand.setSeed(empty);
        random.claim(player, false);
        require(count(player, Items.DIAMOND) == 1, "Random reward did not exclude the empty slot");

        var loot = new LootReward(table.fakeQuest);
        loot.table = table;
        world.rand.setSeed(empty);
        loot.claim(player, false);
        require(count(player, Items.DIAMOND) == 1 && count(player, Items.EMERALD) == 0 && count(player, Items.IRON_INGOT) == 0,
                "Loot reward ignored the empty slot");
        world.rand.setSeed(emerald);
        loot.claim(player, false);
        require(count(player, Items.EMERALD) == 1, "Loot reward did not choose the expected grouped row");

        require(ItemLootCrate.getCrate(world, originalBox) == table.lootCrate, "An existing crate stopped resolving after a preset change");
        player.inventory.currentItem = java.util.stream.IntStream.range(0, 9)
                .filter(slot -> player.inventory.getStackInSlot(slot).isEmpty()).findFirst().orElseThrow();
        player.setHeldItem(EnumHand.MAIN_HAND, originalBox.copy());
        world.rand.setSeed(empty);
        originalBox.getItem().onItemRightClick(world, player, EnumHand.MAIN_HAND);
        require(player.getHeldItemMainhand().isEmpty() && count(player, Items.DIAMOND) == 1 && count(player, Items.EMERALD) == 1
                && count(player, Items.IRON_INGOT) == 0, "Hand-opened crate ignored the empty slot");

        player.setHeldItem(EnumHand.MAIN_HAND, originalBox.copy());
        world.rand.setSeed(emerald);
        originalBox.getItem().onItemRightClick(world, player, EnumHand.MAIN_HAND);
        require(player.getHeldItemMainhand().isEmpty() && count(player, Items.EMERALD) == 2, "Hand-opened crate did not choose the expected grouped row");

        BlockPos pos = player.getPosition().add(2, 0, 0);
        world.setBlockState(pos, FTBQuestsBlocks.LOOT_CRATE_OPENER.getDefaultState());
        var opener = world.getTileEntity(pos).getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
        world.rand.setSeed(empty);
        require(opener.insertItem(0, originalBox.copy(), false).isEmpty() && opener.getStackInSlot(1).isEmpty(), "Automated opener ignored the empty slot");
        world.rand.setSeed(emerald);
        require(opener.insertItem(0, originalBox.copy(), false).isEmpty()
                && opener.extractItem(1, 1, false).getItem() == Items.EMERALD, "Automated opener missed the expected grouped row");

        var all = new AllTableReward(table.fakeQuest);
        all.table = table;
        all.claim(player, false);
        require(count(player, Items.DIAMOND) == 3 && count(player, Items.EMERALD) == 3 && count(player, Items.IRON_INGOT) == 1,
                "All-table rewards changed from granting every row to selecting a weighted row");
    }

    private static long seed(LongPredicate test)
    {
        for (long seed = 0; seed < 10_000; seed++) if (test.test(seed)) return seed;
        throw new AssertionError("Seed not found");
    }

    private static int count(EntityPlayerMP player, Item item)
    {
        return player.inventory.mainInventory.stream().filter(s -> !s.isEmpty() && s.getItem() == item).mapToInt(ItemStack::getCount).sum();
    }

    private GuiBase current() { return ((GuiWrapper) mc.currentScreen).getGui(); }

    private void enter(String text)
    {
        var dialog = current();
        widgets(dialog).filter(TextBox.class::isInstance).map(TextBox.class::cast).findFirst().orElseThrow().setText(text);
        click(dialog, I18n.format("gui.accept"));
    }

    private static Stream<Widget> widgets(Panel panel)
    {
        return panel.widgets.stream().flatMap(w -> w instanceof Panel children ? widgets(children) : Stream.of(w));
    }

    private static Button row(GuiBase gui, String name)
    {
        return widgets(gui).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getTitle().startsWith(name)).findFirst().orElseThrow(() -> new AssertionError("Missing reward row " + name));
    }

    private static void click(GuiBase gui, String label)
    {
        // Widget refreshes normally happen on the next render tick; initialize before the next scripted click.
        gui.initGui();
        widgets(gui).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> label.equals(TextFormatting.getTextWithoutFormattingCodes(button.getTitle())))
                .findFirst().orElseThrow(() -> new AssertionError("Missing button " + label)).onClicked(MouseButton.LEFT);
    }

    private static void choose(GuiBase gui, String label)
    {
        var menu = (ContextMenu) gui.contextMenu;
        menu.items.stream().filter(item -> item.title.equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing menu item " + label)).onClicked(menu, MouseButton.LEFT);
    }

    private void server(Consumer<EntityPlayerMP> operation)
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
