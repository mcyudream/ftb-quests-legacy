package com.feed_the_beast.ftbquests.quest;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Deadlines for one completed team run. Zero means no deadline, not an expired one. */
public final class RepeatCooldown
{
	public static final int MAX_SECONDS = 31_536_000;
	private final Map<UUID, Long> players = new HashMap<>();
	private long teamDeadline;

	public boolean update(Set<UUID> members, Predicate<UUID> hasAllRewards, boolean rewardless, long now, int seconds)
	{
		long due = now + seconds * 1_000L;
		if (rewardless)
		{
			boolean changed = teamDeadline == 0 || !players.isEmpty();
			players.clear();
			if (teamDeadline == 0) teamDeadline = due;
			return changed;
		}

		boolean changed = teamDeadline != 0;
		teamDeadline = 0;
		changed |= players.keySet().retainAll(members);
		for (UUID member : members)
		{
			if (hasAllRewards.test(member)) changed |= players.putIfAbsent(member, due) == null;
			else changed |= players.remove(member) != null;
		}
		return changed;
	}

	// Until held rewards are implemented, an outstanding reward (including a choice) blocks reset.
	public boolean canReset(int memberCount, long now)
	{
		if (teamDeadline != 0) return teamDeadline <= now;
		if (players.size() != memberCount) return false;
		for (long due : players.values()) if (due <= now) return true;
		return false;
	}

	public long getDeadline(UUID player)
	{
		return teamDeadline != 0 ? teamDeadline : players.getOrDefault(player, 0L);
	}

	public long remainingMillis(UUID player, long now)
	{
		long deadline = getDeadline(player);
		return deadline == 0 ? -1 : Math.min(MAX_SECONDS * 1_000L, Math.max(0, deadline - now));
	}

	public boolean isEmpty()
	{
		return teamDeadline == 0 && players.isEmpty();
	}

	public NBTTagCompound write()
	{
		NBTTagCompound tag = new NBTTagCompound();
		if (teamDeadline != 0) tag.setLong("Team", teamDeadline);
		if (!players.isEmpty())
		{
			NBTTagCompound deadlines = new NBTTagCompound();
			players.forEach((player, due) -> deadlines.setLong(player.toString(), due));
			tag.setTag("Players", deadlines);
		}
		return tag;
	}

	public static RepeatCooldown read(NBTTagCompound tag)
	{
		RepeatCooldown cooldown = new RepeatCooldown();
		cooldown.teamDeadline = Math.max(0L, tag.getLong("Team"));
		NBTTagCompound deadlines = tag.getCompoundTag("Players");
		for (String key : deadlines.getKeySet())
		{
			if (!deadlines.hasKey(key, Constants.NBT.TAG_LONG) || deadlines.getLong(key) <= 0) continue;
			try { cooldown.players.put(UUID.fromString(key), deadlines.getLong(key)); }
			catch (IllegalArgumentException ignored) { /* Not a player deadline. */ }
		}
		return cooldown;
	}
}
