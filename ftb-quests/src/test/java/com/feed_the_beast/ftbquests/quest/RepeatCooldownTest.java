package com.feed_the_beast.ftbquests.quest;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RepeatCooldownTest
{
	private static final UUID A = new UUID(0L, 1L), B = new UUID(0L, 2L);
	private static final Set<UUID> TEAM = Set.of(A, B);
	private static final long START = 124_000L;

	@Test void onlyStartsForSettledMembersAndDoesNotDropOfflineOrChoiceRewards()
	{
		RepeatCooldown cooldown = new RepeatCooldown();
		assertTrue(cooldown.update(TEAM, A::equals, false, START, 10));
		assertEquals(START + 10_000L, cooldown.getDeadline(A));
		assertEquals(-1, cooldown.remainingMillis(B, START));
		assertFalse(cooldown.update(TEAM, A::equals, false, START + 12_000L, 10));
		assertFalse(cooldown.canReset(2, START + 12_000L));
		assertEquals(0, cooldown.remainingMillis(A, START + 12_000L));

		assertTrue(cooldown.update(TEAM, id -> true, false, START + 14_000L, 10));
		assertEquals(START + 10_000L, cooldown.getDeadline(A));
		assertEquals(START + 24_000L, cooldown.getDeadline(B));
		assertFalse(cooldown.canReset(2, START + 9_999L));
		assertTrue(cooldown.canReset(2, START + 14_000L));
	}

	@Test void rechecksMembershipAndUnclaimsBeforeReset()
	{
		RepeatCooldown cooldown = new RepeatCooldown();
		cooldown.update(Set.of(A), id -> true, false, START, 1);
		assertTrue(cooldown.canReset(1, START + 1_000L));
		cooldown.update(TEAM, A::equals, false, START + 1_000L, 1);
		assertFalse(cooldown.canReset(2, START + 1_000L)); // New member has an unclaimed reward.
		cooldown.update(Set.of(B), B::equals, false, START + 1_000L, 1);
		assertEquals(0, cooldown.getDeadline(A)); // Departed member cannot trigger a reset.
		assertFalse(cooldown.canReset(1, START + 1_000L));
		cooldown.update(Set.of(B), id -> false, false, START + 2_000L, 1);
		assertTrue(cooldown.isEmpty()); // Unclaimed by an admin.
		assertFalse(cooldown.canReset(1, START + 2_000L));
		assertFalse(cooldown.canReset(0, START + 2_000L));
	}

	@Test void absoluteDeadlinesSurviveReloadIncludingElapsedOfflineTime()
	{
		RepeatCooldown original = new RepeatCooldown();
		original.update(TEAM, id -> true, false, START, 10);
		RepeatCooldown loaded = RepeatCooldown.read(original.write());
		assertEquals(original.write(), loaded.write());
		assertEquals(1, loaded.remainingMillis(A, START + 9_999L));
		assertFalse(loaded.canReset(2, START + 9_999L));
		assertTrue(loaded.canReset(2, START + 10_000L));
		assertFalse(loaded.update(TEAM, id -> true, false, START + 20_000L, 30));
		assertEquals(START + 10_000L, loaded.getDeadline(B));
	}

	@Test void rewardlessRunUsesOneTeamDeadlineEvenWithoutOnlineMembers()
	{
		RepeatCooldown cooldown = new RepeatCooldown();
		assertTrue(cooldown.update(Set.of(), id -> fail("not a rewarded run"), true, START, 5));
		assertFalse(cooldown.update(TEAM, id -> fail("not a rewarded run"), true, START + 3_000L, 5));
		RepeatCooldown loaded = RepeatCooldown.read(cooldown.write());
		assertEquals(START + 5_000L, loaded.getDeadline(A));
		assertEquals(loaded.getDeadline(A), loaded.getDeadline(B));
		assertFalse(loaded.canReset(2, START + 4_999L));
		assertTrue(loaded.canReset(2, START + 5_000L));
	}

	@Test void emptyOrInvalidSavedTimersCannotAuthorizeReset()
	{
		NBTTagCompound tag = new NBTTagCompound(), players = new NBTTagCompound();
		players.setLong("invalid", START);
		players.setLong(A.toString(), -24L);
		players.setString(B.toString(), "12345");
		tag.setTag("Players", players);
		tag.setLong("Team", -10L);
		RepeatCooldown loaded = RepeatCooldown.read(tag);
		assertTrue(loaded.isEmpty());
		assertFalse(loaded.canReset(0, START + 10_000L));
	}
}
