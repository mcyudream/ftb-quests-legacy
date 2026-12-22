package com.feed_the_beast.ftbquests.util;

import com.feed_the_beast.ftblib.events.player.ForgePlayerLoggedInEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamChangedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamCreatedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamDataEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamDeletedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamLoadedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamPlayerJoinedEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamPlayerLeftEvent;
import com.feed_the_beast.ftblib.events.team.ForgeTeamSavedEvent;
import com.feed_the_beast.ftblib.lib.data.ForgePlayer;
import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import com.feed_the_beast.ftblib.lib.data.NBTDataStorage;
import com.feed_the_beast.ftblib.lib.util.FileUtils;
import com.feed_the_beast.ftblib.lib.util.NBTUtils;
import com.feed_the_beast.ftblib.lib.util.StringUtils;
import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.net.MessageChangedTeam;
import com.feed_the_beast.ftbquests.net.MessageClaimRewardResponse;
import com.feed_the_beast.ftbquests.net.MessageCreateTeamData;
import com.feed_the_beast.ftbquests.net.MessageDeleteTeamData;
import com.feed_the_beast.ftbquests.net.MessageRepeatCooldowns;
import com.feed_the_beast.ftbquests.net.MessageSyncQuests;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.ChangeProgress;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestData;
import com.feed_the_beast.ftbquests.quest.QuestFile;
import com.feed_the_beast.ftbquests.quest.QuestObjectBase;
import com.feed_the_beast.ftbquests.quest.RepeatCooldown;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.reward.Reward;
import com.feed_the_beast.ftbquests.quest.reward.RewardAutoClaim;
import com.feed_the_beast.ftbquests.quest.task.DimensionTask;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskData;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @author LatvianModder
 */
@Mod.EventBusSubscriber(modid = FTBQuests.MOD_ID)
public class ServerQuestData extends QuestData implements NBTDataStorage.Data
{
	public static ServerQuestData get(ForgeTeam team)
	{
		return team.getData().get(FTBQuests.MOD_ID);
	}

	@SubscribeEvent
	public static void registerTeamData(ForgeTeamDataEvent event)
	{
		event.register(new ServerQuestData(event.getTeam()));
	}

	@SubscribeEvent
	public static void onTeamSaved(ForgeTeamSavedEvent event)
	{
		NBTTagCompound nbt = new NBTTagCompound();
		ServerQuestData data = get(event.getTeam());
		data.writeData(nbt);

		File file = event.getTeam().getDataFile("ftbquests");

		try
		{
			java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
			net.minecraft.nbt.CompressedStreamTools.writeCompressed(nbt, bytes);
			TransactionalStorage.writeAtomic(file.toPath(), bytes.toByteArray(), true);
		}
		catch (java.io.IOException ex) { throw new java.io.UncheckedIOException("Could not save quest progress: " + file, ex); }
	}

	@SubscribeEvent
	public static void onTeamLoaded(ForgeTeamLoadedEvent event)
	{
		ServerQuestData data = get(event.getTeam());

		for (Chapter chapter : ServerQuestFile.INSTANCE.chapters)
		{
			for (Quest quest : chapter.quests)
			{
				for (Task task : quest.tasks)
				{
					data.createTaskData(task);
				}
			}
		}

		NBTTagCompound nbt = NBTUtils.readNBT(event.getTeam().getDataFile("ftbquests"));
		if (nbt == null && event.getTeam().getDataFile("ftbquests").exists())
		{
			throw new IllegalStateException("Could not read quest progress; its existing file was retained: " + event.getTeam().getDataFile("ftbquests"));
		}
		data.readData(nbt == null ? new NBTTagCompound() : nbt);
	}

	@SubscribeEvent
	public static void onTeamCreated(ForgeTeamCreatedEvent event)
	{
		ServerQuestData data = get(event.getTeam());

		for (Chapter chapter : ServerQuestFile.INSTANCE.chapters)
		{
			for (Quest quest : chapter.quests)
			{
				for (Task task : quest.tasks)
				{
					data.createTaskData(task);
				}
			}
		}

		new MessageCreateTeamData(event.getTeam()).sendToAll();
	}

	@SubscribeEvent
	public static void onTeamDeleted(ForgeTeamDeletedEvent event)
	{
		try { TransactionalStorage.backupFile(event.getTeam().getDataFile("ftbquests").toPath()); }
		catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
		FileUtils.deleteSafe(event.getTeam().getDataFile("ftbquests"));
		new MessageDeleteTeamData(event.getTeam().getUID()).sendToAll();
	}

	@SubscribeEvent
	public static void onPlayerLeftTeam(ForgeTeamPlayerLeftEvent event)
	{
		if (event.getPlayer().isOnline())
		{
			new MessageChangedTeam(event.getPlayer().getId(), 0).sendTo(event.getPlayer().getPlayer());
		}
	}

	@SubscribeEvent
	public static void onPlayerJoinedTeam(ForgeTeamPlayerJoinedEvent event)
	{
		if (event.getPlayer().isOnline())
		{
			EntityPlayerMP player = event.getPlayer().getPlayer();
			new MessageChangedTeam(event.getPlayer().getId(), event.getTeam().getUID()).sendTo(player);
			get(event.getTeam()).syncRepeatCooldowns(player);
		}
	}

	@SubscribeEvent
	public static void onPlayerLoggedIn(ForgePlayerLoggedInEvent event)
	{
		ServerQuestData teamData = ServerQuestData.get(event.getTeam());
		EntityPlayerMP player = event.getPlayer().getPlayer();

		MessageSyncQuests m = new MessageSyncQuests();
		m.file = ServerQuestFile.INSTANCE;
		m.team = teamData.getTeamUID();
		m.teamData = new ArrayList<>();

		for (ForgeTeam team : event.getUniverse().getTeams())
		{
			ServerQuestData data = get(team);
			MessageSyncQuests.TeamInst t = new MessageSyncQuests.TeamInst();
			t.uid = team.getUID();
			t.id = team.getId();
			t.name = team.getTitle();

			int size = 0;

			for (TaskData taskData : data.taskData.values())
			{
				if (taskData.isStarted())
				{
					size++;
				}
			}

			t.taskKeys = new int[size];
			t.taskValues = new long[size];
			int i = 0;

			for (TaskData taskData : data.taskData.values())
			{
				if (taskData.isStarted())
				{
					t.taskKeys[i] = taskData.task.id;
					t.taskValues[i] = taskData.progress;
					i++;
				}
			}

			size = 0;

			for (Map.Entry<UUID, IntOpenHashSet> entry : data.claimedPlayerRewards.entrySet())
			{
				if (!entry.getValue().isEmpty())
				{
					size++;
				}
			}

			t.playerRewardUUIDs = new UUID[size];
			t.playerRewardIDs = new int[size][];
			i = 0;

			for (Map.Entry<UUID, IntOpenHashSet> entry : data.claimedPlayerRewards.entrySet())
			{
				if (!entry.getValue().isEmpty())
				{
					t.playerRewardUUIDs[i] = entry.getKey();
					t.playerRewardIDs[i] = entry.getValue().toIntArray();
					i++;
				}
			}

			t.teamRewards = data.claimedTeamRewards.toIntArray();
			m.teamData.add(t);
		}

		m.editingMode = FTBQuests.canEdit(player);
		m.playerIDs = new UUID[event.getUniverse().getPlayers().size()];
		m.playerTeams = new int[m.playerIDs.length];

		int i = 0;

		for (ForgePlayer p : event.getUniverse().getPlayers())
		{
			m.playerIDs[i] = p.getId();
			m.playerTeams[i] = p.team.getUID();
			i++;
		}

		m.favorites = NBTUtils.getPersistedData(player, false).getIntArray("ftbquests_pinned");

		m.sendTo(player);
		teamData.syncRepeatCooldowns(player);
		event.getPlayer().getPlayer().inventoryContainer.addListener(new FTBQuestsInventoryListener(event.getPlayer().getPlayer()));

		for (Chapter chapter : ServerQuestFile.INSTANCE.chapters)
		{
			for (Quest quest : chapter.quests)
			{
				teamData.checkAutoCompletion(quest);
			}
		}
	}

	@SubscribeEvent
	public static void onPlayerClone(PlayerEvent.Clone event)
	{
		if (event.getEntityPlayer() instanceof EntityPlayerMP)
		{
			event.getEntityPlayer().inventoryContainer.addListener(new FTBQuestsInventoryListener((EntityPlayerMP) event.getEntityPlayer()));
		}
	}

	@SubscribeEvent
	public static void onPlayerChangedDimension(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent event)
	{
		if (event.player instanceof EntityPlayerMP)
		{
			QuestData data = ServerQuestFile.INSTANCE.getData(event.player);

			if (data != null)
			{
				for (Chapter chapter : ServerQuestFile.INSTANCE.chapters)
				{
					for (Quest quest : chapter.quests)
					{
						for (Task task : quest.tasks)
						{
							if (task instanceof DimensionTask)
							{
								data.getTaskData(task).submitTask((EntityPlayerMP) event.player);
							}
						}
					}
				}
			}
		}
	}

	@SubscribeEvent
	public static void onContainerOpened(PlayerContainerEvent.Open event)
	{
		if (event.getEntityPlayer() instanceof EntityPlayerMP && !(event.getContainer() instanceof ContainerPlayer))
		{
			event.getContainer().addListener(new FTBQuestsInventoryListener((EntityPlayerMP) event.getEntityPlayer()));
		}
	}

	@SubscribeEvent
	public static void onTeamChanged(ForgeTeamChangedEvent event)
	{
		ServerQuestData oldData = get(event.getOldTeam());
		ServerQuestData newData = get(event.getTeam());
		newData.progressCache = null;
		newData.areDependenciesCompleteCache = null;

		for (TaskData oldTaskData : oldData.taskData.values())
		{
			// Timed runs and their claim ledger belong to the original team. Importing just the
			// completed tasks would let the same run pay out again in the destination team.
			if (oldTaskData.task.quest.hasRepeatCooldown()) continue;
			TaskData newTaskData = newData.getTaskData(oldTaskData.task);
			newTaskData.setProgress(Math.max(oldTaskData.progress, newTaskData.progress));
		}
	}

	public final ForgeTeam team;
	private final Int2ObjectOpenHashMap<RepeatCooldown> repeatCooldowns = new Int2ObjectOpenHashMap<>();

	private ServerQuestData(ForgeTeam t)
	{
		team = t;
	}

	@Override
	public String getId()
	{
		return FTBQuests.MOD_ID;
	}

	@Override
	public int getTeamUID()
	{
		return team.getUID();
	}

	@Override
	public String getTeamID()
	{
		return team.getId();
	}

	@Override
	public ITextComponent getDisplayName()
	{
		return team.getTitle();
	}

	@Override
	public QuestFile getFile()
	{
		return ServerQuestFile.INSTANCE;
	}

	@Override
	public List<EntityPlayerMP> getOnlineMembers()
	{
		return team.getOnlineMembers();
	}

	@Override
	public void markDirty()
	{
		team.markDirty();
	}

	@Override
	public boolean setRewardClaimed(UUID player, Reward reward)
	{
		if (!reward.isAvailable() || (reward.quest.hasRepeatCooldown() && !reward.quest.isComplete(this))) return false;
		if (super.setRewardClaimed(player, reward))
		{
			markDirty();
			new MessageClaimRewardResponse(getTeamUID(), player, reward.id).sendToAll();
			if (reward.quest.hasRepeatCooldown())
			{
				updateRepeatCooldown(reward.quest, memberIds(), System.currentTimeMillis());
			}
			return true;
		}

		return false;
	}

	private Set<UUID> memberIds()
	{
		Set<UUID> members = new HashSet<>();
		for (ForgePlayer player : team.getMembers()) members.add(player.getId());
		return members;
	}

	private boolean hasAllRewards(Quest quest, UUID member)
	{
		for (Reward reward : quest.rewards) if (!isRewardClaimed(member, reward)) return false;
		return true;
	}

	private RepeatCooldown updateRepeatCooldown(Quest quest, Set<UUID> members, long now)
	{
		RepeatCooldown cooldown = repeatCooldowns.computeIfAbsent(quest.id, id -> new RepeatCooldown());
		if (cooldown.update(members, member -> hasAllRewards(quest, member), quest.rewards.isEmpty(), now, quest.getRepeatCooldownSeconds()))
		{
			markDirty();
			for (EntityPlayerMP player : getOnlineMembers())
			{
				new MessageRepeatCooldowns(getTeamUID(), quest.id, cooldown.remainingMillis(player.getUniqueID(), now)).sendTo(player);
			}
		}
		if (cooldown.isEmpty()) repeatCooldowns.remove(quest.id);
		return cooldown;
	}

	/** Called on the server thread, never from a claim packet or while delivering a reward. */
	void tickRepeatCooldowns(List<Quest> quests, long now)
	{
		for (int id : repeatCooldowns.keySet().toIntArray())
		{
			Quest quest = getFile().getQuest(id);
			if (quest == null || !quest.hasRepeatCooldown()) clearRepeatCooldown(id);
		}

		Set<UUID> members = null;
		for (Quest quest : quests)
		{
			if (quest.invalid || !quest.isComplete(this)) continue;
			boolean rewardless = quest.rewards.isEmpty();
			// With no rewards or required tasks, there is nothing to repeat.
			if (rewardless && quest.tasks.stream().allMatch(task -> task.optionalTask)) continue;
			if (!rewardless && members == null) members = memberIds();
			Set<UUID> roster = rewardless ? Collections.emptySet() : members;
			if (updateRepeatCooldown(quest, roster, now).canReset(roster.size(), now))
			{
				// Broadcast task resets AND unclaims, not just task progress updates.
				quest.forceProgress(this, ChangeProgress.RESET, false);
				members = null; // A task reset event can synchronously change team membership.
			}
		}
	}

	@Override
	public void clearRepeatCooldown(int questId)
	{
		if (repeatCooldowns.remove(questId) == null) return;
		markDirty();
		for (EntityPlayerMP player : getOnlineMembers())
		{
			new MessageRepeatCooldowns(getTeamUID(), questId, -1).sendTo(player);
		}
	}

	private void syncRepeatCooldowns(EntityPlayerMP player)
	{
		Int2LongOpenHashMap remaining = new Int2LongOpenHashMap();
		long now = System.currentTimeMillis();
		for (var entry : repeatCooldowns.int2ObjectEntrySet())
		{
			long time = entry.getValue().remainingMillis(player.getUniqueID(), now);
			if (time >= 0) remaining.put(entry.getIntKey(), time);
		}
		new MessageRepeatCooldowns(getTeamUID(), remaining).sendTo(player);
	}

	public void claimReward(EntityPlayerMP player, Reward reward, boolean notify)
	{ claimReward(player,reward,notify,false); }

	public void claimReward(EntityPlayerMP player, Reward reward, boolean notify, boolean animate)
	{
		if (!(reward instanceof com.feed_the_beast.ftbquests.quest.reward.ChoiceReward) && reward.quest.isComplete(this) && setRewardClaimed(player.getUniqueID(), reward))
		{
			boolean opening=animate&&notify&&reward instanceof com.feed_the_beast.ftbquests.quest.reward.RandomReward&&!(reward instanceof com.feed_the_beast.ftbquests.quest.reward.AllTableReward);
			try(RewardOpening.Session session=opening?RewardOpening.begin(player,((com.feed_the_beast.ftbquests.quest.reward.RandomReward)reward).getTable(),1):null)
			{reward.claim(player,notify);}
		}
	}

	private NBTTagCompound originalProgress = new NBTTagCompound();

	public void writeData(NBTTagCompound nbt)
	{
		TrackedNBT.mergeMissing(nbt, originalProgress);
		nbt.removeTag("RepeatCooldowns");
		if (!repeatCooldowns.isEmpty())
		{
			NBTTagCompound cooldowns = new NBTTagCompound();
			for (var entry : repeatCooldowns.int2ObjectEntrySet())
			{
				cooldowns.setTag(QuestObjectBase.getCodeString(entry.getIntKey()), entry.getValue().write());
			}
			nbt.setTag("RepeatCooldowns", cooldowns);
		}
		NBTTagCompound nbt1 = originalProgress.getCompoundTag("Tasks").copy();

		for (TaskData data : taskData.values())
		{
			if (data.task instanceof com.feed_the_beast.ftbquests.quest.task.MissingTask) continue;
			String key = QuestObjectBase.getCodeString(data.task);
			nbt1.removeTag(key);
			if (data.progress > 0)
			{

				if (data.progress <= Byte.MAX_VALUE)
				{
					nbt1.setByte(key, (byte) data.progress);
				}
				else if (data.progress <= Short.MAX_VALUE)
				{
					nbt1.setShort(key, (short) data.progress);
				}
				else if (data.progress <= Integer.MAX_VALUE)
				{
					nbt1.setInteger(key, (int) data.progress);
				}
				else
				{
					nbt1.setLong(key, data.progress);
				}
			}
		}

		nbt.setTag("Tasks", nbt1);
		nbt.removeTag("ClaimedTeamRewards");
		nbt.removeTag("ClaimedPlayerRewards");
		nbt.setIntArray("CompletedQuests", completedQuests.toIntArray());
		NBTTagCompound states = originalProgress.getCompoundTag("TaskState").copy();
		for (it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry<NBTTagCompound> entry : taskStates.int2ObjectEntrySet())
		{
			String key = QuestObjectBase.getCodeString(entry.getIntKey());
			if (entry.getValue().isEmpty()) states.removeTag(key);
			else states.setTag(key, entry.getValue().copy());
		}
		if (!states.isEmpty()) nbt.setTag("TaskState", states);
		else nbt.removeTag("TaskState");

		if (!claimedTeamRewards.isEmpty())
		{
			nbt.setIntArray("ClaimedTeamRewards", claimedTeamRewards.toIntArray());
		}

		{
			nbt1 = originalProgress.getCompoundTag("ClaimedPlayerRewards").copy();
			for (String key : new java.util.HashSet<>(nbt1.getKeySet()))
			{
				if (StringUtils.fromString(key) != null) nbt1.removeTag(key);
			}

			for (Map.Entry<UUID, IntOpenHashSet> entry : claimedPlayerRewards.entrySet())
			{
				if (!entry.getValue().isEmpty())
				{
					String key = StringUtils.fromUUID(entry.getKey());
					for (String previous : originalProgress.getCompoundTag("ClaimedPlayerRewards").getKeySet())
					{
						if (entry.getKey().equals(StringUtils.fromString(previous))) { key = previous; break; }
					}
					nbt1.setIntArray(key, entry.getValue().toIntArray());
				}
			}

			if (!nbt1.isEmpty())
			{
				nbt.setTag("ClaimedPlayerRewards", nbt1);
			}
		}
	}

	public void readData(NBTTagCompound nbt)
	{
		originalProgress = nbt.copy();
		progressCache = null;
		areDependenciesCompleteCache = null;
		repeatCooldowns.clear();
		NBTTagCompound cooldowns = nbt.getCompoundTag("RepeatCooldowns");
		for (String key : cooldowns.getKeySet())
		{
			Quest quest = getFile().getQuest(getFile().getID(key));
			if (quest == null || !quest.hasRepeatCooldown()) continue;
			RepeatCooldown cooldown = RepeatCooldown.read(cooldowns.getCompoundTag(key));
			if (!cooldown.isEmpty()) repeatCooldowns.put(quest.id, cooldown);
		}
		taskStates.clear();
		NBTTagCompound states = nbt.getCompoundTag("TaskState");
		for (String key : states.getKeySet()) taskStates.put(getFile().getID(key), states.getCompoundTag(key).copy());
		NBTTagCompound nbt1 = nbt.getCompoundTag("Tasks");

		for (String s : nbt1.getKeySet())
		{
			Task task = ServerQuestFile.INSTANCE.getTask(ServerQuestFile.INSTANCE.getID(s));

			if (task != null)
			{
				getTaskData(task).readProgress(nbt1.getLong(s));
			}
		}

		claimedTeamRewards.clear();

		for (int r : nbt.getIntArray("ClaimedTeamRewards"))
		{
			claimedTeamRewards.add(r);
		}

		claimedPlayerRewards.clear();

		nbt1 = nbt.getCompoundTag("ClaimedPlayerRewards");

		for (String s : nbt1.getKeySet())
		{
			UUID id = StringUtils.fromString(s);

			if (id != null)
			{
				int[] ar = nbt1.getIntArray(s);

				if (ar.length > 0)
				{
					IntOpenHashSet set = new IntOpenHashSet(ar.length);

					for (int r : ar)
					{
						set.add(r);
					}

					claimedPlayerRewards.put(id, set);
				}
			}
		}
		completedQuests.clear();
		for (int id : nbt.getIntArray("CompletedQuests")) completedQuests.add(id);
		for (Chapter chapter : getFile().chapters)
		{
			for (Quest quest : chapter.quests) if (quest.isComplete(this)) completedQuests.add(quest.id);
		}
	}

	@Override
	public void checkAutoCompletion(Quest quest)
	{
		if (quest.hasRepeatCooldown() && quest.rewards.isEmpty() && quest.isComplete(this)
				&& quest.tasks.stream().anyMatch(task -> !task.optionalTask))
		{
			updateRepeatCooldown(quest, Collections.emptySet(), System.currentTimeMillis());
		}
		if (quest.rewards.isEmpty() || !quest.isComplete(this))
		{
			return;
		}

		List<EntityPlayerMP> online = null;

		for (Reward reward : quest.rewards)
		{
			RewardAutoClaim auto = reward.getAutoClaimType();

			if (auto != RewardAutoClaim.DISABLED)
			{
				if (online == null)
				{
					online = new ArrayList<>();

					for (ForgePlayer player : team.getMembers())
					{
						if (player.isOnline())
						{
							online.add(player.getPlayer());
						}
					}

					if (online.isEmpty())
					{
						return;
					}
				}

				for (EntityPlayerMP player : online)
				{
					claimReward(player, reward, auto == RewardAutoClaim.ENABLED);
				}
			}
		}
	}
}
