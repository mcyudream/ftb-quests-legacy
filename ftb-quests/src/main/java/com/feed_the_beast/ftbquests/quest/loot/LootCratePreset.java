package com.feed_the_beast.ftbquests.quest.loot;

import com.feed_the_beast.ftblib.lib.icon.Color4I;

import java.util.Locale;

/** The original FTB crate defaults, also available explicitly on crates with custom IDs. */
public enum LootCratePreset
{
	COMMON(0x92999A, false, 350, 10, 0),
	UNCOMMON(0x37AA69, false, 200, 90, 0),
	RARE(0x0094FF, false, 50, 200, 0),
	EPIC(0x8000FF, false, 9, 10, 10),
	LEGENDARY(0xFFC147, true, 1, 1, 190);

	private final String id = name().toLowerCase(Locale.ROOT);
	public final Color4I color;
	public final boolean glow;
	public final int passive, monster, boss;

	LootCratePreset(int color, boolean glow, int passive, int monster, int boss)
	{
		this.color = Color4I.rgb(color);
		this.glow = glow;
		this.passive = passive;
		this.monster = monster;
		this.boss = boss;
	}

	public String getTranslationKey()
	{
		return "ftbquests.reward_table.loot_crate.preset." + id;
	}

	public void apply(LootCrate crate)
	{
		crate.color = color;
		crate.glow = glow;
		crate.drops.passive = passive;
		crate.drops.monster = monster;
		crate.drops.boss = boss;
	}

	public static void applyCreationDefaults(LootCrate crate)
	{
		for (LootCratePreset preset : values())
		{
			if (preset.id.equals(crate.stringID))
			{
				preset.apply(crate);
				return;
			}
		}
	}
}
