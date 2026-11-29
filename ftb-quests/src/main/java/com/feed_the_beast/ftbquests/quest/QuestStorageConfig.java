package com.feed_the_beast.ftbquests.quest;

import com.feed_the_beast.ftbquests.FTBQuests;
import net.minecraftforge.common.config.Config;

@Config(modid = FTBQuests.MOD_ID, name = "ftbquests/server", category = "storage")
public final class QuestStorageConfig
{
	@Config.Comment("Number of automatic backups to keep per quest book. 0 keeps no history after a successful save; transaction rollback still works.")
	@Config.RangeInt(min = 0)
	public static int backupRetention = 10;
}
