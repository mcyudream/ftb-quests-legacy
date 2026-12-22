package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.events.player.ForgePlayerLoggedInEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamLoadedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamSavedEvent;
import com.feed_the_beast.ftblib.lib.config.ConfigGroup;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftbquests.client.ClientQuestData;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.gui.tree.LabelCanRepeatQuest;
import com.feed_the_beast.ftbquests.net.MessageClaimAllRewards;
import com.feed_the_beast.ftbquests.net.MessageClaimChoiceReward;
import com.feed_the_beast.ftbquests.net.MessageClaimReward;
import com.feed_the_beast.ftbquests.net.MessageSubmitTask;
import com.feed_the_beast.ftbquests.quest.ChangeProgress;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.tile.TileRewardCollector;
import com.feed_the_beast.ftbquests.util.ServerQuestData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.ftbquests.acceptance.AcceptanceMod.require;
import static dev.ftbquests.acceptance.AcceptanceRepeatServer.*;

@SideOnly(Side.CLIENT)
public final class AcceptanceRepeatClient
{
    private final Minecraft mc = Minecraft.getMinecraft();
    private int step, ticks;
    private volatile boolean done;
    private volatile Throwable failure;
    private ClientQuestData beforeSync;

    static void install() { MinecraftForge.EVENT_BUS.register(new AcceptanceRepeatClient()); }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || step == 99) return;
        try
        {
            if (failure != null) throw new AssertionError("Integrated server assertion", failure);
            require(++ticks < 1_800, "Timed out at cooldown stage " + step);
            if (step == 0 && mc.currentScreen instanceof GuiMainMenu)
            {
                step = 1;
                mc.launchIntegratedServer("referred-cooldowns", "Repeat cooldown acceptance",
                        new WorldSettings(24L, GameType.CREATIVE, true, false, WorldType.FLAT));
            }
            else if (step == 1 && mc.player != null && ClientQuestFile.exists() && ClientQuestFile.INSTANCE.self != null)
            {
                step = 2;
                server(player -> addOffline(ServerQuestData.get(Universe.get().getPlayer(player).team).team, B, "PreviewOffline"));
            }
            else if (step == 2 && done)
            {
                require(clientQuest(RUN).getRepeatCooldownSeconds() == 2, "Quest sync did not carry cooldown config");
                require(!clientQuest(RUN).rewards.get(1).isTeamReward(), "Personal repeat reward forced to team scope");
                ConfigGroup questConfig = ConfigGroup.newGroup("ftbquests");
                clientQuest(RUN).getConfig(questConfig);
                require(editable(questConfig, "repeat_cooldown") && I18n.hasKey("ftbquests.quest.repeat_cooldown"),
                        "Cooldown is missing or read-only in the editor");
                ConfigGroup timedReward = ConfigGroup.newGroup("ftbquests"), legacyReward = ConfigGroup.newGroup("ftbquests");
                clientQuest(RUN).rewards.get(1).getConfig(timedReward);
                clientQuest(LEGACY).rewards.get(0).getConfig(legacyReward);
                require(editable(timedReward, "team") && !editable(legacyReward, "team"), "Reward scope editor ignored repeat mode");
                step = 3;
                new MessageSubmitTask(RUN + 1).sendToServer();
            }
            else if (step == 3 && clientQuest(RUN).isComplete(self()))
            {
                step = 4;
                new MessageClaimReward(TEAM, true).sendToServer();
                new MessageClaimAllRewards().sendToServer();
            }
            else if (step == 4 && self().isRewardClaimedSelf(clientQuest(RUN).rewards.get(1)))
            {
                require(self().isRewardClaimed(B, clientQuest(RUN).rewards.get(0)), "Team reward did not count for both members");
                require(self().repeatCooldownRemaining(RUN) == -1, "Client started a timer before the choice was claimed");
                step = 5;
                new MessageClaimChoiceReward(CHOICE, -1).sendToServer();
                new MessageClaimChoiceReward(CHOICE, 0).sendToServer();
                new MessageClaimChoiceReward(CHOICE, 0).sendToServer();
            }
            else if (step == 5 && self().repeatCooldownRemaining(RUN) >= 0)
            {
                require(clientQuest(RUN).isComplete(self()), "Claim packet incorrectly reset the client run");
                step = 6;
                beforeSync = self();
                server(player -> {
                    var forgePlayer = Universe.get().getPlayer(player);
                    ServerQuestData data = ServerQuestData.get(forgePlayer.team);
                    long time = deadline(data, RUN, player.getUniqueID());
                    require(time > 0 && deadline(data, RUN, B) == 0, "Timers were not per-player");
                    int emeralds = player.inventory.mainInventory.stream().filter(s -> s.getItem() == Items.EMERALD)
                            .mapToInt(ItemStack::getCount).sum();
                    require(emeralds == 1, "Invalid or duplicate choice paid out more than once");
                    ServerQuestData.onTeamSaved(new ForgeTeamSavedEvent(data.team));
                    ServerQuestData.onTeamLoaded(new ForgeTeamLoadedEvent(data.team));
                    require(deadline(data, RUN, player.getUniqueID()) == time, "Timer drifted on disk reload");
                    ServerQuestData.onPlayerLoggedIn(new ForgePlayerLoggedInEvent(forgePlayer));
                });
            }
            else if (step == 6 && done && self() != beforeSync && self().repeatCooldownRemaining(RUN) == 0)
            {
                require(clientQuest(RUN).isComplete(self()), "Client reset when its local timer elapsed");
                require(!self().isRewardClaimed(B, clientQuest(RUN).rewards.get(2)), "Offline choice was silently consumed");
                assertWaitingTooltip();
                step = 7;
                server(player -> {
                    ServerQuestData data = ServerQuestData.get(Universe.get().getPlayer(player).team);
                    settleOffline(data, B);
                    require(deadline(data, RUN, B) > deadline(data, RUN, player.getUniqueID()), "Staggered timers were not independent");
                    require(quest(RUN).isComplete(data), "Reset happened inside a reward claim");
                });
            }
            else if (step == 7 && done && !clientQuest(RUN).isComplete(self()))
            {
                for (var reward : clientQuest(RUN).rewards)
                    require(!self().isRewardClaimedSelf(reward) && !self().isRewardClaimed(B, reward), "Server reset did not sync unclaims");
                require(self().repeatCooldownRemaining(RUN) == -1, "Server reset left a stale client countdown");
                step = 8;
                server(this::testOtherClaimPaths);
            }
            else if (step == 8 && done && self().repeatCooldownRemaining(REWARDLESS) >= 0)
            {
                require(clientQuest(REWARDLESS).isComplete(self()), "Rewardless quest reset before its team cooldown");
                step = 9;
            }
            else if (step == 9 && !clientQuest(REWARDLESS).isComplete(self()) && self().repeatCooldownRemaining(REWARDLESS) == -1)
            {
                finish("PASS", "Manual/claim-all/choice/auto/collector, duplicate claims, admin and legacy resets, login resync, waiting UI and rewardless timer", null);
            }
        }
        catch (Throwable error) { finish("FAIL", "Repeat cooldown client stage " + step, error); }
    }

    private void assertWaitingTooltip()
    {
        ClientQuestFile.INSTANCE.openQuestGui(mc.player);
        var gui = ClientQuestFile.INSTANCE.questTreeGui;
        gui.viewQuest(clientQuest(RUN));
        var icon = gui.viewQuestPanel.widgets.stream().filter(LabelCanRepeatQuest.class::isInstance).findFirst().orElseThrow();
        List<String> tooltip = new ArrayList<>();
        icon.addMouseOverText(tooltip);
        String key = "ftbquests.quest.repeat_cooldown.waiting";
        require(tooltip.contains(I18n.format(key)) && !tooltip.contains(key), "Cooldown waiting tooltip missing or untranslated");
    }

    private void testOtherClaimPaths(EntityPlayerMP player)
    {
        ServerQuestData data = ServerQuestData.get(Universe.get().getPlayer(player).team);
        quest(AUTO).forceProgress(data, ChangeProgress.COMPLETE, false);
        require(data.isRewardClaimed(B, quest(AUTO).rewards.get(0)), "Team auto-claim did not satisfy offline member");
        require(deadline(data, AUTO, player.getUniqueID()) == deadline(data, AUTO, B) && deadline(data, AUTO, B) > 0,
                "Team auto-claim did not start both timers");
        quest(AUTO).forceProgress(data, ChangeProgress.RESET, false);
        require(timers(data, AUTO).isEmpty() && !quest(AUTO).isComplete(data) && !data.isRewardClaimed(B, quest(AUTO).rewards.get(0)),
                "Admin reset did not clear the completed run");

        quest(COLLECTOR).forceProgress(data, ChangeProgress.COMPLETE, false);
        TileRewardCollector collector = new TileRewardCollector();
        collector.setWorld(player.world);
        collector.setPos(new BlockPos(player));
        collector.owner = B;
        collector.reward = COLLECTOR + 2;
        collector.update();
        collector.update();
        require(collector.inventory.getStackInSlot(0).getItem() == Items.COAL && collector.inventory.getStackInSlot(0).getCount() == 1,
                "Offline collector did not pay exactly once");
        require(deadline(data, COLLECTOR, B) > 0 && deadline(data, COLLECTOR, player.getUniqueID()) == 0,
                "Collector started the wrong player's cooldown");
        require(quest(COLLECTOR).isComplete(data), "Collector reset immediately");

        quest(LEGACY).forceProgress(data, ChangeProgress.COMPLETE, false);
        new MessageClaimReward(LEGACY + 2, false).onMessage(player);
        require(!quest(LEGACY).isComplete(data) && timers(data, LEGACY).isEmpty(), "Zero cooldown no longer resets immediately");
        quest(LEGACY_CHOICE).forceProgress(data, ChangeProgress.COMPLETE, false);
        new MessageClaimChoiceReward(LEGACY_CHOICE + 2, 1).onMessage(player);
        require(!quest(LEGACY_CHOICE).isComplete(data) && timers(data, LEGACY_CHOICE).isEmpty(), "Legacy repeatable choice changed");

        quest(REWARDLESS).forceProgress(data, ChangeProgress.COMPLETE, false);
        require(timers(data, REWARDLESS).getLong("Team") > 0, "Rewardless quest did not start a team timer on completion");
    }

    private ClientQuestData self() { return ClientQuestFile.INSTANCE.self; }
    private Quest clientQuest(int id) { return ClientQuestFile.INSTANCE.getQuest(id); }
    private static boolean editable(ConfigGroup group, String key)
    {
        return group.getValues().stream().anyMatch(entry -> entry.getId().equals(key) && entry.getCanEdit() && !entry.getHidden());
    }

    private void server(Consumer<EntityPlayerMP> action)
    {
        done = false;
        var server = mc.getIntegratedServer();
        var playerId = mc.player.getUniqueID();
        server.addScheduledTask(() -> {
            try { action.accept(server.getPlayerList().getPlayerByUUID(playerId)); }
            catch (Throwable error) { failure = error; }
            finally { done = true; }
        });
    }

    private void finish(String result, String detail, Throwable error)
    {
        step = 99;
        AcceptanceMod.report(result, detail, error);
        mc.shutdown();
    }
}
