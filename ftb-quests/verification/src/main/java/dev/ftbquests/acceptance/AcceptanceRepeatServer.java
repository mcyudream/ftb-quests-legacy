package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.events.team.ForgeTeamCreatedEvent;
import com.feed_the_beast.ftblib.lib.data.ForgePlayer;
import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import com.feed_the_beast.ftblib.lib.data.TeamType;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftbquests.quest.ChangeProgress;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.util.ServerQuestData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static dev.ftbquests.acceptance.AcceptanceMod.require;

/** The second boot checks real team progress from disk, not a fake NBT-only data object. */
public final class AcceptanceRepeatServer
{
    static final int RUN = 0x69100010, TEAM = RUN + 2, PERSONAL = RUN + 3, CHOICE = RUN + 4;
    static final int REWARDLESS = 0x69100020, AUTO = 0x69100030, COLLECTOR = 0x69100040;
    static final int LEGACY = 0x69100050, LEGACY_CHOICE = 0x69100060;
    static final UUID A = new UUID(0x69100100, 1L), B = new UUID(0x69100100, 2L);
    private static final String TEAM_ID = "repeat_acceptance";
    private static final Path SAVED_DEADLINE = Path.of("saved-deadline.txt");

    static ForgePlayer addOffline(ForgeTeam team, UUID id, String name)
    {
        ForgePlayer player = new ForgePlayer(team.universe, id, name);
        team.universe.players.put(id, player);
        team.setFreeToJoin(true);
        require(team.addMember(player, false) && !player.isOnline(), "Could not register offline test member");
        return player;
    }

    static long deadline(ServerQuestData data, int quest, UUID who)
    {
        return timers(data, quest).getCompoundTag("Players").getLong(who.toString());
    }

    static NBTTagCompound timers(ServerQuestData data, int quest)
    {
        NBTTagCompound nbt = new NBTTagCompound();
        data.writeData(nbt);
        return nbt.getCompoundTag("RepeatCooldowns").getCompoundTag(QuestObjectBase.getCodeString(quest));
    }

    static Quest quest(int id) { return ServerQuestFile.INSTANCE.getQuest(id); }

    static void settleOffline(ServerQuestData data, UUID who)
    {
        require(data.setRewardClaimed(who, ServerQuestFile.INSTANCE.getReward(PERSONAL)), "Offline personal claim not recorded");
        require(deadline(data, RUN, who) == 0, "Unclaimed choice did not block the player's cooldown");
        require(data.setRewardClaimed(who, ServerQuestFile.INSTANCE.getReward(CHOICE)), "Offline choice claim not recorded");
    }

    static void start(MinecraftServer server)
    {
        try
        {
            if (Boolean.getBoolean("ftbquests.acceptance.repeatReload"))
            {
                ServerQuestData data = ServerQuestFile.INSTANCE.getData(TEAM_ID);
                require(data != null && data.team.getMembers().size() == 2, "Offline team roster missing after reboot");
                long due = Long.parseLong(Files.readString(SAVED_DEADLINE));
                require(quest(RUN).isComplete(data), "Shared tasks were reset before offline member got rewards");
                require(data.isRewardClaimed(A, ServerQuestFile.INSTANCE.getReward(CHOICE)), "Claim did not survive reboot");
                require(deadline(data, RUN, A) == due && deadline(data, RUN, B) == 0, "Player deadlines changed on reboot");
                MinecraftForge.EVENT_BUS.register(new AcceptanceRepeatServer(server, data, due));
                return;
            }

            Universe universe = Universe.get();
            ForgeTeam team = new ForgeTeam(universe, universe.generateTeamUID(0), TEAM_ID, TeamType.SERVER);
            universe.addTeam(team);
            new ForgeTeamCreatedEvent(team).post();
            addOffline(team, A, "PreviewEarly");
            addOffline(team, B, "PreviewLate");
            ServerQuestData data = ServerQuestData.get(team);
            quest(RUN).forceProgress(data, ChangeProgress.COMPLETE, false);
            require(data.setRewardClaimed(A, ServerQuestFile.INSTANCE.getReward(TEAM)), "Team claim not recorded");
            require(data.isRewardClaimed(B, ServerQuestFile.INSTANCE.getReward(TEAM)), "Claimed team reward still owed to second member");
            settleOffline(data, A);
            long due = deadline(data, RUN, A);
            require(due > System.currentTimeMillis(), "First personal timer did not start");
            Files.writeString(SAVED_DEADLINE, Long.toString(due));
            universe.markDirty();
            AcceptanceMod.report("PASS", "Dedicated server wrote an unfinished reward run with one offline deadline", null);
        }
        catch (Throwable error) { AcceptanceMod.report("FAIL", "Repeat cooldown dedicated setup", error); }
        server.initiateShutdown();
    }

    private final MinecraftServer server;
    private final ServerQuestData data;
    private final long due;
    private int ticks;
    private boolean settled;

    private AcceptanceRepeatServer(MinecraftServer server, ServerQuestData data, long due)
    {
        this.server = server;
        this.data = data;
        this.due = due;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END) return;
        try
        {
            require(++ticks < 240, "Reset did not arrive from the server tick");
            if (!settled && System.currentTimeMillis() >= due && ticks > 25)
            {
                require(quest(RUN).isComplete(data), "Expired deadline dropped outstanding offline rewards");
                settleOffline(data, B);
                require(deadline(data, RUN, B) > due, "Second player did not get their own deadline");
                require(quest(RUN).isComplete(data), "Server reset synchronously during the claim");
                settled = true;
            }
            else if (settled && !quest(RUN).isComplete(data))
            {
                require(timers(data, RUN).isEmpty(), "Reset left timers behind in persisted progress");
                for (var reward : quest(RUN).rewards)
                    require(!data.isRewardClaimed(A, reward) && !data.isRewardClaimed(B, reward), "Reset left reward claims behind");
                finish("PASS", "Dedicated reboot preserved claims/deadlines and waited for offline choice before ticking a safe reset", null);
            }
        }
        catch (Throwable error) { finish("FAIL", "Repeat cooldown dedicated reload", error); }
    }

    private void finish(String result, String detail, Throwable error)
    {
        MinecraftForge.EVENT_BUS.unregister(this);
        AcceptanceMod.report(result, detail, error);
        server.initiateShutdown();
    }
}
