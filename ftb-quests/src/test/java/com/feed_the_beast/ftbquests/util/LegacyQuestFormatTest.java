package com.feed_the_beast.ftbquests.util;

import com.feed_the_beast.ftbquests.FTBQuests;
import com.feed_the_beast.ftbquests.FTBQuestsCommon;
import com.feed_the_beast.ftbquests.client.QuestEntryClipboard;
import com.feed_the_beast.ftbquests.quest.loot.LootCrate;
import com.feed_the_beast.ftbquests.quest.loot.LootCratePreset;
import com.feed_the_beast.ftbquests.quest.loot.RewardTable;
import com.feed_the_beast.ftbquests.quest.loot.WeightedReward;
import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftbquests.quest.*;
import com.feed_the_beast.ftbquests.quest.task.*;
import com.feed_the_beast.ftbquests.quest.reward.*;
import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LegacyQuestFormatTest
{
    @TempDir Path root;

    @BeforeAll static void bootstrap()
    {
        Bootstrap.register();
        FTBQuests.PROXY = new FTBQuestsCommon();
        TaskType.createRegistry();
        RewardType.createRegistry();
        FTBQuestsTasks.KILL = new TaskType(KillTask::new).setRegistryName("ftbquests:kill");
        FTBQuestsTasks.CHECKMARK = new TaskType(CheckmarkTask::new).setRegistryName("ftbquests:checkmark");
        FTBQuestsTasks.MISSING = new TaskType(MissingTask::new).setRegistryName("ftbquests:missing_task");
        FTBQuestsRewards.MISSING = new RewardType(MissingReward::new).setRegistryName("ftbquests:missing_reward");
        FTBQuestsRewards.RANDOM = new RewardType(RandomReward::new).setRegistryName("ftbquests:random");
        FTBQuestsTasks.ITEM = new TaskType(ItemTask::new).setRegistryName("ftbquests:item");
        FTBQuestsTasks.OBSERVATION = new TaskType(ObservationTask::new).setRegistryName("ftbquests:observation");
        FTBQuestsTasks.FIND_STRUCTURE = new TaskType(FindStructureTask::new).setRegistryName("ftbquests:find_structure");
        FTBQuestsRewards.ITEM = new RewardType(ItemReward::new).setRegistryName("ftbquests:item");
        TaskType.getRegistry().registerAll(FTBQuestsTasks.KILL, FTBQuestsTasks.CHECKMARK, FTBQuestsTasks.MISSING,
                FTBQuestsTasks.ITEM, FTBQuestsTasks.OBSERVATION, FTBQuestsTasks.FIND_STRUCTURE);
        RewardType.getRegistry().register(FTBQuestsRewards.ITEM);
        RewardType.getRegistry().register(FTBQuestsRewards.MISSING);
        RewardType.getRegistry().register(FTBQuestsRewards.RANDOM);
    }

    private FixtureFile oldBook() throws Exception
    {
        Path folder = root.resolve("normal");
        write(folder.resolve("file.snbt"), "{version:9, title:\"旧任务书\", external_file:{list:[1,2,3]}}");
        write(folder.resolve("chapters/index.snbt"), "{index:[\"12345678\"]}");
        write(folder.resolve("reward_tables/index.snbt"), "{index:[]}");
        write(folder.resolve("chapters/12345678/chapter.snbt"), "{title:\"章节\", external_chapter:42L}");
        write(folder.resolve("chapters/12345678/fffffffe.snbt"), """
            {title:"任务", x:1.0d, y:2.0d, external_quest:{text:"保留"},
             tasks:[{uid:"10000001",type:"kill",entity:"minecraft:zombie",value:4000000000L,external_task:"保留"},
                    {uid:"10000002",type:"uninstalled:task",value:9000000000L,nested:{array:[I;1,2]}}],
             rewards:[{uid:"20000001",type:"uninstalled:reward",amount:64,extension:{name:"保留"}}]}
            """);
        write(folder.resolve("text/zh_cn/fffffffe.txt"), "[description]\n原始文本\n第二行");
        FixtureFile book = new FixtureFile(folder.toFile());
        ServerQuestFile.INSTANCE = book;
        book.readDataFull(folder.toFile());
        return book;
    }

    private static void write(Path path, String text) throws Exception
    { Files.createDirectories(path.getParent()); Files.writeString(path, text); }

    @Test void readsEditsSavesAndReloadsLegacyIDsAndUnavailableAddonData() throws Exception
    {
        FixtureFile first = oldBook();
        Quest quest = first.getQuest(-2);
        assertNotNull(quest);
        assertEquals(4000000000L, quest.tasks.get(0).getMaxProgress());
        assertInstanceOf(MissingTask.class, quest.tasks.get(1));
        assertInstanceOf(MissingReward.class, quest.rewards.get(0));
        assertFalse(quest.rewards.get(0).isAvailable());
        quest.title = "修改后";
        first.writeDataFull(first.getFolder());
        FixtureFile second = new FixtureFile(first.getFolder());
        ServerQuestFile.INSTANCE = second;
        second.readDataFull(second.getFolder());
        assertEquals("修改后", second.getQuest(-2).title);
        assertEquals(0x10000001, second.getQuest(-2).tasks.get(0).id);
        assertEquals(4000000000L, second.getQuest(-2).tasks.get(0).getMaxProgress());
        NBTTagCompound saved = SNBT.read(root.resolve("normal/chapters/12345678/fffffffe.snbt").toFile());
        assertEquals("保留", saved.getCompoundTag("external_quest").getString("text"));
        NBTTagList tasks = saved.getTagList("tasks", 10);
        assertEquals("uninstalled:task", tasks.getCompoundTagAt(1).getString("type"));
        assertEquals(9000000000L, tasks.getCompoundTagAt(1).getLong("value"));
        assertArrayEquals(new int[]{1,2}, tasks.getCompoundTagAt(1).getCompoundTag("nested").getIntArray("array"));
        assertEquals("uninstalled:reward", saved.getTagList("rewards",10).getCompoundTagAt(0).getString("type"));
        assertEquals("[description]\n原始文本\n第二行", Files.readString(root.resolve("normal/text/zh_cn/fffffffe.txt")));
        assertNotNull(SNBT.read(root.resolve("normal/file.snbt").toFile()).getTag("external_file"));
    }

    @Test void mergesTaskOptionsWithoutChangingLegacyDefaults() throws Exception
    {
        Quest quest = oldBook().getQuest(-2);
        ItemTask task = new ItemTask(quest);
        ItemStack red = new ItemStack(Items.DYE, 1, 1);
        ItemStack black = new ItemStack(Items.DYE, 1, 0);
        red.setStackDisplayName("red");
        black.setStackDisplayName("black");
        task.items.add(red);
        task.items.add(black);
        assertTrue(task.test(black)); // The first same-item alternative may fail NBT matching.
        ItemStack otherMeta = new ItemStack(Items.DYE, 1, 2);
        otherMeta.setStackDisplayName("black");
        assertFalse(task.test(otherMeta));
        task.ignoreMetadata = true;
        assertTrue(task.test(otherMeta));
        task.taskScreenOnly = true;
        assertTrue(task.canInsertItem());
        assertFalse(task.canInsertItemFromQuestChest());
        assertFalse(task.submitItemsOnInventoryChange());
        NBTTagCompound tag = EditHistory.snapshot(task);
        ItemTask disk = new ItemTask(quest);
        disk.readDataPreservingUnknown(tag);
        assertTrue(disk.taskScreenOnly);
        assertTrue(disk.ignoreMetadata);
        var buffer = io.netty.buffer.Unpooled.buffer();
        try
        {
            task.writeNetData(new DataOut(buffer));
            ItemTask network = new ItemTask(quest);
            network.readNetData(new DataIn(buffer));
            assertTrue(network.taskScreenOnly);
            assertTrue(network.ignoreMetadata);
            assertTrue(network.test(otherMeta));
        }
        finally { buffer.release(); }
        tag.removeTag("task_screen_only");
        tag.removeTag("ignore_metadata");
        disk.readDataPreservingUnknown(tag);
        assertFalse(disk.taskScreenOnly);
        assertFalse(disk.ignoreMetadata);
        assertFalse(disk.test(otherMeta));
    }

    @Test void optionalRepeatCooldownRoundTripsAndKeepsLegacyClaimRulesAtZero() throws Exception
    {
        Quest quest = oldBook().getQuest(-2);
        NBTTagCompound original = EditHistory.snapshot(quest);
        assertFalse(original.hasKey("repeat_cooldown"));
        original.setBoolean("can_repeat", true);
        quest.readDataPreservingUnknown(original);
        Reward personal = new ItemReward(quest);
        personal.id = 0x20000002;
        personal.team = com.feed_the_beast.ftblib.lib.config.EnumTristate.FALSE;
        assertFalse(quest.hasRepeatCooldown());
        assertTrue(personal.isTeamReward()); // Legacy canRepeat forces the old team scope.

        original.setInteger("repeat_cooldown", 55);
        quest.readDataPreservingUnknown(original);
        assertEquals(55, quest.getRepeatCooldownSeconds());
        assertFalse(personal.isTeamReward());
        assertEquals(55, EditHistory.snapshot(quest).getInteger("repeat_cooldown"));
        var buffer = io.netty.buffer.Unpooled.buffer();
        try
        {
            quest.writeNetData(new DataOut(buffer));
            Quest synced = new Quest(quest.chapter);
            synced.readNetData(new DataIn(buffer));
            assertEquals(55, synced.getRepeatCooldownSeconds());
            assertEquals(0, buffer.readableBytes());
        }
        finally { buffer.release(); }

        var data = new com.feed_the_beast.ftbquests.client.ClientQuestData(1, "test", new TextComponentString("Test"));
        UUID claimant = new UUID(0, 1), teammate = new UUID(0, 2);
        data.claimedTeamRewards.add(personal.id); // A paid team reward from a pre-cooldown save.
        assertTrue(data.isRewardClaimed(claimant, personal));
        assertFalse(data.setRewardClaimed(teammate, personal));
        data.unclaimRewards(List.of(personal));
        assertTrue(data.setRewardClaimed(claimant, personal));
        assertFalse(data.isRewardClaimed(teammate, personal));
        assertFalse(data.setRewardClaimed(claimant, personal));

        original.setLong("repeat_cooldown", Long.MAX_VALUE);
        quest.readDataPreservingUnknown(original);
        assertEquals(RepeatCooldown.MAX_SECONDS, quest.getRepeatCooldownSeconds());
        original.setInteger("repeat_cooldown", -1);
        quest.readDataPreservingUnknown(original);
        assertFalse(quest.hasRepeatCooldown());
        assertFalse(EditHistory.snapshot(quest).hasKey("repeat_cooldown"));
    }

    @Test void preservesClipboardDefinitionsWithoutCopyingIds() throws Exception
    {
        FixtureFile file = oldBook();
        Quest original = file.getQuest(-2);
        Quest destination = new Quest(original.chapter);
        var clipboard = new QuestEntryClipboard();
        Task source = original.tasks.get(0);
        clipboard.copyTask(source);
        source.title = "later change";
        Task duplicated = clipboard.pasteTask(destination);
        assertInstanceOf(KillTask.class, duplicated);
        assertSame(destination, duplicated.quest);
        assertNotEquals(source.id, duplicated.id);
        assertNotEquals(source.title, duplicated.title);
        assertEquals("保留", EditHistory.snapshot(duplicated).getString("external_task"));

        RewardTable table = new RewardTable(file);
        ItemReward row = new ItemReward(table.fakeQuest);
        row.item = new ItemStack(Items.DIAMOND);
        row.count = 3;
        clipboard.copyReward(new WeightedReward(row, 7));
        row.count = 1;
        var pastedRow = clipboard.pasteReward(table);
        assertEquals(7, pastedRow.weight);
        ItemReward pastedReward = assertInstanceOf(ItemReward.class, pastedRow.reward);
        assertEquals(3, pastedReward.count);
        assertTrue(ItemStack.areItemStacksEqual(new ItemStack(Items.DIAMOND), pastedReward.item));
        assertSame(destination, clipboard.pasteReward(destination).quest);
    }

    @Test void recognizesNewObservationAndStructureTypesWithoutExposingMissingType() throws Exception
    {
        Quest quest = oldBook().getQuest(-2);
        assertTrue(TaskType.getCreatableTypes().contains(FTBQuestsTasks.FIND_STRUCTURE));
        assertFalse(TaskType.getCreatableTypes().contains(FTBQuestsTasks.MISSING));
        assertSame(FTBQuestsTasks.MISSING, TaskType.getRegistry().getValue(new net.minecraft.util.ResourceLocation("ftbquests:missing_task")));
        FindStructureTask structure = assertInstanceOf(FindStructureTask.class, TaskType.createTask(quest, "find_structure"));
        structure.readDataPreservingUnknown(JsonToNBT.getTagFromJson("{structure:\"desert_pyramid\"}"));
        assertEquals(FindStructureTask.Target.DESERT_PYRAMID, structure.target);
        assertEquals("desert_pyramid", EditHistory.snapshot(structure).getString("structure"));

        ObservationTask observation = new ObservationTask(quest);
        RayMatcher.Data water = RayMatcher.Data.get(Blocks.FLOWING_WATER.getDefaultState(), null, null);
        observation.matcher.match = "minecraft:water";
        assertTrue(observation.matcher.observesLiquid());
        assertTrue(observation.matcher.matchesLiquid(water));
        observation.readDataPreservingUnknown(JsonToNBT.getTagFromJson("{match_type:\"fluid\",match:\"water\",timer:40L}"));
        assertEquals(40L, observation.requiredLookTicks());
        assertTrue(observation.matcher.matchesLiquid(water));
        assertFalse(observation.matcher.matchesLiquid(RayMatcher.Data.get(Blocks.LAVA.getDefaultState(), null, null)));
        assertFalse(RayMatcher.Type.INTERACTION_TYPES.values.contains(RayMatcher.Type.FLUID));
    }

    @Test void clearedKnownOptionalFieldsDoNotReappearFromPreservedData() throws Exception
    {
        FixtureFile book = oldBook();
        Task task = book.getTask(0x10000001);
        NBTTagCompound input = new NBTTagCompound();
        task.writeData(input);
        input.setBoolean("optional_task", true);
        task.readDataPreservingUnknown(input);
        task.optionalTask = false;
        NBTTagCompound output = new NBTTagCompound();
        task.writeData(output);
        assertFalse(output.hasKey("optional_task"));
        assertEquals("保留", output.getString("external_task"));
    }

    @Test void textActionsRequireAnExplicitDeclarationInTheirSource() throws Exception
    {
        Quest quest = oldBook().getQuest(-2);
        quest.description.clear();
        assertFalse(ScriptTextActions.declared(quest, "shop/open"));
        quest.description.add("{\"type\":\"zs\",\"value\":\"shop/open\"}");
        assertTrue(ScriptTextActions.declared(quest, "shop/open"));
        assertFalse(ScriptTextActions.declared(quest, "shop/admin"));
        quest.description.clear();
        quest.description.add("{\"text\":\"Open\",\"extra\":[{\"text\":\"shop\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"zs:shop/open\"}}]}");
        assertTrue(ScriptTextActions.declared(quest, "shop/open"));
        assertFalse(ScriptTextActions.valid("a".repeat(129)));
        assertFalse(ScriptTextActions.valid("command with spaces"));
    }

    @Test void retainsOrphanProgressClaimRecordsAndLargeCounts() throws Exception
    {
        FixtureFile book = oldBook();
        var constructor = ServerQuestData.class.getDeclaredConstructor(ForgeTeam.class);
        constructor.setAccessible(true);
        ServerQuestData data = constructor.newInstance((ForgeTeam) null);
        NBTTagCompound input = JsonToNBT.getTagFromJson("""
            {Tasks:{10000001:3500000000L,10000002:7000000000L,99999999:17},
             ClaimedTeamRewards:[I;536870913],
             ClaimedPlayerRewards:{"00000000-0000-0000-0000-000000000001":[I;536870914]},
             addon_progress:{timer:1234567890123L}}
            """);
        data.readData(input);
        NBTTagCompound output = new NBTTagCompound();
        data.writeData(output);
        for (String key : input.getKeySet()) assertEquals(input.getTag(key), output.getTag(key), key);
        assertEquals(3500000000L, data.getTaskData(book.getTask(0x10000001)).progress);
    }

    @Test void markdownScriptLinksAreDeclaredOnlyWhenTheyRenderAsActions() throws Exception
    {
        Quest quest = oldBook().getQuest(-2);
        var doc = new com.feed_the_beast.ftbquests.texteditor.DescriptionDocument(List.of());
        quest.description.clear();
        quest.description.addAll(doc.encode("[Open](zs:shop/open)\n```\n[Hidden](zs:shop/admin)\n```\n`[Code](zs:shop/code)`", true));
        assertTrue(ScriptTextActions.declared(quest, "shop/open"));
        assertFalse(ScriptTextActions.declared(quest, "shop/admin"));
        assertFalse(ScriptTextActions.declared(quest, "shop/code"));
    }

    @Test void corruptInputCannotBeSilentlyOverwritten() throws Exception
    {
        FixtureFile book = oldBook();
        Path file = root.resolve("normal/chapters/12345678/fffffffe.snbt");
        Files.writeString(file, "{broken");
        assertThrows(IllegalStateException.class, () -> book.readDataFull(book.getFolder()));
        assertEquals("{broken", Files.readString(file));
    }

    @Test void unresolvedDependencyMetadataAndIndexExtensionsSurviveSaveAndReload() throws Exception
    {
        FixtureFile book = oldBook();
        Path index = root.resolve("normal/chapters/index.snbt");
        write(index, "{index:[\"12345678\"],external_order:{hidden:[\"missing\"]}}");
        write(root.resolve("normal/chapters/12345678/60000001.snbt"), "{title:\"前置\"}");
        book.readDataFull(book.getFolder());
        Quest quest = book.getQuest(-2);
        NBTTagCompound definition = EditHistory.snapshot(quest);
        NBTTagList deps = JsonToNBT.getTagFromJson("{d:[{id:\"60000001\",line:{color:12}},{id:\"deadbeef\",addon:42L}]}").getTagList("d",10);
        definition.setTag("dependencies", deps);
        quest.readDataPreservingUnknown(definition);
        assertEquals(1, quest.dependencies.size());
        book.writeDataFull(book.getFolder());
        assertEquals(JsonToNBT.getTagFromJson("{hidden:[\"missing\"]}"), SNBT.read(index.toFile()).getCompoundTag("external_order"));
        FixtureFile second = new FixtureFile(book.getFolder());
        ServerQuestFile.INSTANCE = second;
        second.readDataFull(second.getFolder());
        assertEquals(deps, EditHistory.snapshot(second.getQuest(-2)).getTag("dependencies"));
        second.getQuest(-2).dependencies.clear();
        NBTTagList remaining = EditHistory.snapshot(second.getQuest(-2)).getTagList("dependencies",10);
        assertEquals(1, remaining.tagCount());
        assertEquals("deadbeef", remaining.getCompoundTagAt(0).getString("id"));
    }

    @Test void multiCopyRemapsDependenciesPreservesUnknownChildrenAndCopiesAllTextFiles() throws Exception
    {
        FixtureFile book = oldBook();
        Quest original = book.getQuest(-2);
        Quest dependent = new Quest(original.chapter);
        dependent.id = 0x60000001; dependent.x = 4; dependent.y = 3;
        dependent.dependencies.add(original.tasks.get(0));
        original.chapter.quests.add(dependent); book.refreshIDMap();
        NBTTagCompound clipboard = QuestCopies.capture(Arrays.asList(original, dependent));
        var created = QuestCopies.paste(original.chapter, clipboard, 10, 20);
        Quest copied = (Quest)created.get(0);
        Quest copiedDependent = created.stream().filter(o -> o instanceof Quest && o != copied).map(o -> (Quest)o).findFirst().orElseThrow();
        assertNotEquals(original.id, copied.id);
        assertNotEquals(original.tasks.get(0).id, copied.tasks.get(0).id);
        assertTrue(copiedDependent.dependencies.contains(copied.tasks.get(0)));
        assertFalse(copiedDependent.dependencies.contains(original.tasks.get(0)));
        assertEquals("uninstalled:task", copied.tasks.get(1).getTypeForNBT());
        assertEquals(9000000000L, EditHistory.snapshot(copied.tasks.get(1)).getLong("value"));
        assertEquals(Files.readString(root.resolve("normal/text/zh_cn/fffffffe.txt")), Files.readString(root.resolve("normal/text/zh_cn/" + copied.getCodeString() + ".txt")));
    }

    @Test void failedPasteRollsBackAllObjectsAndImages() throws Exception
    {
        FixtureFile book = oldBook();
        Chapter chapter = book.getQuest(-2).chapter;
        var before = new HashSet<>(book.getAllObjects());
        NBTTagCompound clipboard = QuestCopies.capture(List.of(book.getQuest(-2)));
        NBTTagList images = new NBTTagList();
        NBTTagCompound valid = new NBTTagCompound(); new ChapterImage(chapter).writeData(valid); images.appendTag(valid);
        NBTTagCompound invalid = valid.copy(); invalid.setDouble("x", Double.NaN); images.appendTag(invalid);
        clipboard.setTag("images", images);
        assertThrows(IllegalArgumentException.class, () -> QuestCopies.paste(chapter, clipboard, 0, 0));
        assertEquals(before, new HashSet<>(book.getAllObjects()));
        assertTrue(chapter.images.isEmpty());
    }

    @Test void nestedLootExtensionsAndUnresolvedRewardTablesSurviveTheWire() throws Exception
    {
        FixtureFile book = oldBook();
        var crate = new com.feed_the_beast.ftbquests.quest.loot.LootCrate(new com.feed_the_beast.ftbquests.quest.loot.RewardTable(book));
        crate.readData(JsonToNBT.getTagFromJson("{string_id:\"crate\",external:{x:1L},drops:{monster:2,other:[I;3,4]}}"));
        var buffer = io.netty.buffer.Unpooled.buffer();
        try
        {
            crate.writeNetData(new com.feed_the_beast.ftblib.lib.io.DataOut(buffer));
            var copy = new com.feed_the_beast.ftbquests.quest.loot.LootCrate(crate.table);
            copy.readNetData(new com.feed_the_beast.ftblib.lib.io.DataIn(buffer));
            NBTTagCompound output = new NBTTagCompound(); copy.writeData(output);
            assertEquals(1L, output.getCompoundTag("external").getLong("x"));
            assertArrayEquals(new int[]{3,4}, output.getCompoundTag("drops").getIntArray("other"));
            buffer.clear();
            RandomReward reward = new RandomReward(book.getQuest(-2)); reward.readDataPreservingUnknown(JsonToNBT.getTagFromJson("{table:9876}"));
            reward.writeNetData(new com.feed_the_beast.ftblib.lib.io.DataOut(buffer));
            RandomReward copied = new RandomReward(book.getQuest(-2)); copied.readNetData(new com.feed_the_beast.ftblib.lib.io.DataIn(buffer));
            assertEquals(9876, EditHistory.snapshot(copied).getInteger("table"));
            assertNull(copied.getTable()); assertFalse(copied.isAvailable());
        }
        finally { buffer.release(); }
    }

    @Test void compressedTeamDataIsAtomicBackedUpAndNeverTreatsCorruptionAsEmpty() throws Exception
    {
        Path path = root.resolve("teams/team.dat");
        NBTTagCompound first = JsonToNBT.getTagFromJson("{UID:-1234567,Data:{addon:{progress:9000000000L}}}");
        com.feed_the_beast.ftblib.lib.util.AtomicNBT.write(path.toFile(), first);
        NBTTagCompound second = first.copy(); second.setString("Title", "修改后");
        com.feed_the_beast.ftblib.lib.util.AtomicNBT.write(path.toFile(), second);
        assertEquals(second, com.feed_the_beast.ftblib.lib.util.AtomicNBT.read(path.toFile()));
        try (var backups = Files.list(path.getParent().resolve(".backups")))
        { assertEquals(first, com.feed_the_beast.ftblib.lib.util.AtomicNBT.read(backups.findFirst().orElseThrow().toFile())); }
        Files.writeString(path, "corrupt");
        assertThrows(java.io.UncheckedIOException.class, () -> com.feed_the_beast.ftblib.lib.util.AtomicNBT.read(path.toFile()));
        assertEquals("corrupt", Files.readString(path));
    }

    @Test void missingChapterGroupSurvivesRepeatedReadsAndNetwork() throws Exception
    {
        FixtureFile book = oldBook(); Chapter chapter = book.getChapter(0x12345678);
        NBTTagCompound tag = EditHistory.snapshot(chapter); tag.setString("group", "deadbeef");
        chapter.readDataPreservingUnknown(tag); chapter.readDataPreservingUnknown(EditHistory.snapshot(chapter));
        assertEquals("deadbeef", EditHistory.snapshot(chapter).getString("group"));
        var buffer = io.netty.buffer.Unpooled.buffer();
        try
        {
            chapter.writeNetData(new com.feed_the_beast.ftblib.lib.io.DataOut(buffer));
            Chapter copy = new Chapter(book); copy.readNetData(new com.feed_the_beast.ftblib.lib.io.DataIn(buffer));
            assertEquals(tag.getTag("group"), EditHistory.snapshot(copy).getTag("group"));
        }
        finally { buffer.release(); }
    }

    @Test void teamSaveRejectsSymbolicLinkWithoutChangingTheTarget() throws Exception
    {
        Path original = root.resolve("original.dat"), link = root.resolve("link.dat");
        NBTTagCompound data = JsonToNBT.getTagFromJson("{UID:42}");
        com.feed_the_beast.ftblib.lib.util.AtomicNBT.write(original.toFile(), data);
        Files.createSymbolicLink(link, original);
        assertThrows(java.io.UncheckedIOException.class, () -> com.feed_the_beast.ftblib.lib.util.AtomicNBT.write(link.toFile(), new NBTTagCompound()));
        assertEquals(data, com.feed_the_beast.ftblib.lib.util.AtomicNBT.read(original.toFile()));
    }

    @Test void incrementalCreationKeepsExistingIdsDefinitionsAndSiblingDisplayCaches()throws Exception
    {
        FixtureFile book=oldBook();Quest sibling=book.getQuest(-2);
        var before=EditHistory.snapshot(sibling);var title=QuestObjectBase.class.getDeclaredField("cachedTitle");title.setAccessible(true);
        String cached=new String("cached sibling title");title.set(sibling,cached);
        Quest added=new Quest(sibling.chapter);added.id=book.newID();added.onCreated();book.registerCreatedObject(added);
        assertSame(added,book.getQuest(added.id));assertSame(sibling,book.getQuest(-2));
        assertSame(cached,title.get(sibling));assertEquals(before,EditHistory.snapshot(sibling));
        var task=new com.feed_the_beast.ftbquests.quest.task.CheckmarkTask(added);task.id=book.newID();task.onCreated();book.registerCreatedObject(task);
        assertSame(task,book.getTask(task.id));assertNotEquals(added.id,task.id);assertSame(cached,title.get(sibling));
    }
    @Test void incrementalCreationCannotOverwriteAnExistingIdOrUseReservedIds()throws Exception
    {
        FixtureFile book=oldBook();Quest original=book.getQuest(-2);
        for(int id:new int[]{0,1,-2}){
            Quest duplicate=new Quest(original.chapter);duplicate.id=id;
            assertThrows(IllegalArgumentException.class,()->book.registerCreatedObject(duplicate));assertSame(original,book.getQuest(-2));
        }
        FixtureFile other=new FixtureFile(root.resolve("other").toFile());Quest foreign=new Quest(new Chapter(other));foreign.id=42;
        assertThrows(IllegalArgumentException.class,()->book.registerCreatedObject(foreign));assertNull(book.getBase(42));
    }
    @Test void incrementalCreationSurvivesFullSaveAndReloadWithUnknownLegacyFields()throws Exception
    {
        FixtureFile book=oldBook();Quest added=new Quest(book.getQuest(-2).chapter);added.id=book.newID();
        NBTTagCompound fields=new NBTTagCompound();fields.setString("title","新增");fields.setLong("addon",9_000_000_001L);added.readDataPreservingUnknown(fields);
        added.onCreated();book.registerCreatedObject(added);book.writeDataFull(book.getFolder());
        FixtureFile loaded=new FixtureFile(book.getFolder());loaded.readDataFull(loaded.getFolder());
        assertEquals(EditHistory.snapshot(added),EditHistory.snapshot(loaded.getQuest(added.id)));
        assertNotNull(loaded.getQuest(-2));
    }

    @Test void failedAutosaveRetainsDirtyEditsAndRetriesAfterBackoff() throws Exception
    {
        FixtureFile book = oldBook();
        book.getQuest(-2).title = "等待重试的中文任务";
        Path blocker = Files.createDirectory(root.resolve(".normal.transaction"));
        assertFalse(book.trySaveNow());
        assertTrue(book.shouldSave);
        Files.delete(blocker);
        book.savePendingEditsIfDue();
        assertTrue(book.shouldSave);
        assertEquals("任务", SNBT.read(root.resolve("normal/chapters/12345678/fffffffe.snbt").toFile()).getString("title"));
        book.clock += java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        book.savePendingEditsIfDue();
        assertFalse(book.shouldSave);
        FixtureFile reloaded = new FixtureFile(book.getFolder());
        reloaded.readDataFull(reloaded.getFolder());
        assertEquals("等待重试的中文任务", reloaded.getQuest(-2).title);
        assertEquals(EditHistory.snapshot(book.getQuest(-2)), EditHistory.snapshot(reloaded.getQuest(-2)));
    }

    @Test void explicitSaveFailureAlsoRetainsDirtyState() throws Exception
    {
        FixtureFile book = oldBook();
        Path blocker = Files.createDirectory(root.resolve(".normal.transaction"));
        assertThrows(RuntimeException.class, book::saveNow);
        assertTrue(book.shouldSave);
        Files.delete(blocker);
        book.saveNow();
        assertFalse(book.shouldSave);
    }

    private RewardTable rewardTable(String snbt) throws Exception
    {
        RewardTable table = new RewardTable(new FixtureFile(root.toFile()));
        table.readDataPreservingUnknown(JsonToNBT.getTagFromJson(snbt));
        return table;
    }

    private static Random ticket(long value, long expectedBound)
    {
        return new Random()
        {
            @Override public int nextInt(int bound)
            {
                assertTrue(expectedBound <= Integer.MAX_VALUE);
                assertEquals(expectedBound, bound);
                return (int) value;
            }

            @Override public long nextLong(long bound)
            {
                assertTrue(expectedBound > Integer.MAX_VALUE);
                assertEquals(expectedBound, bound);
                return value;
            }
        };
    }

    @Test void ungroupedTablesKeepLegacyTicketOrderAndEmptyHandling() throws Exception
    {
        RewardTable table = rewardTable("{loot_size:1,empty_weight:3,rewards:[{title:A},{title:B,weight:4}]}");
        WeightedReward a = table.rewards.get(0), b = table.rewards.get(1);
        assertTrue(table.getWeightGroups().isEmpty());
        assertFalse(EditHistory.snapshot(table).hasKey("weight_groups"));
        assertSame(a, table.roll(ticket(0, 5), false));
        assertSame(b, table.roll(ticket(1, 5), false));
        assertNull(table.roll(ticket(2, 8), true));
        assertSame(a, table.roll(ticket(3, 8), true));
        assertSame(b, table.roll(ticket(7, 8), true));
        assertNull(rewardTable("{rewards:[]}").roll(ticket(0, -1), true));
    }

    @Test void groupsShareOneWeightPerRowAndLeavingOrDissolvingDoesNotChangeOdds() throws Exception
    {
        RewardTable table = rewardTable("{loot_size:1,empty_weight:5,rewards:[{weight:2},{weight:3},{weight:5}]}");
        WeightedReward a = table.rewards.get(0), b = table.rewards.get(1), c = table.rewards.get(2);
        var group = table.addWeightGroup("Pair", 10);
        table.setWeightGroup(a, group);
        table.setWeightGroup(b, group);
        assertEquals(25L, table.getTotalWeightLong(false));
        assertEquals(30L, table.getTotalWeightLong(true));
        assertSame(a, table.roll(ticket(9, 25), false));
        assertSame(b, table.roll(ticket(10, 25), false));
        assertSame(c, table.roll(ticket(20, 25), false));
        assertNull(table.roll(ticket(4, 30), true));
        assertSame(a, table.roll(ticket(5, 30), true));

        table.editWeightGroup(group, "Renamed", 6);
        assertEquals(6, a.getWeight());
        assertEquals(6, b.getWeight());
        table.setWeightGroup(a, null);
        table.editWeightGroup(group, "Renamed", 8);
        assertEquals(6, a.getWeight());
        assertEquals(8, b.getWeight());
        table.removeWeightGroup(group);
        assertNull(b.getWeightGroup());
        assertEquals(8, b.getWeight());
        assertEquals(List.of(a, b, c), table.rewards);
        var foreign = new RewardTable(table.file).addWeightGroup("Outside", 5);
        assertThrows(IllegalArgumentException.class, () -> table.setWeightGroup(a, foreign));
    }

    @Test void groupingEqualWeightsSkipsSingletonsAndKeepsTheDrawIntervals() throws Exception
    {
        RewardTable table = rewardTable("{empty_weight:4,rewards:[{weight:3},{weight:2},{weight:3},{weight:2},{weight:1},{weight:2}]}");
        var order = List.copyOf(table.rewards);
        var existing = table.addWeightGroup("Existing", 2);
        table.setWeightGroup(order.get(5), existing);
        var original = new ArrayList<WeightedReward>();
        for (int i = 0; i < 17; i++) original.add(table.roll(ticket(i, 17), true));
        table.groupEqualWeights();
        table.groupEqualWeights();
        assertEquals(3, table.getWeightGroups().size());
        assertEquals(order, table.rewards);
        assertSame(order.get(0).getWeightGroup(), order.get(2).getWeightGroup());
        assertSame(order.get(1).getWeightGroup(), order.get(3).getWeightGroup());
        assertNull(order.get(4).getWeightGroup());
        assertSame(existing, order.get(5).getWeightGroup());
        for (int i = 0; i < 17; i++) assertSame(original.get(i), table.roll(ticket(i, 17), true));
    }

    @Test void hugeGroupWeightsUseLongTicketsAndFormatWithoutOverflow() throws Exception
    {
        RewardTable table = rewardTable("{empty_weight:2147483647,rewards:[{},{}]}");
        var group = table.addWeightGroup("Large", Integer.MAX_VALUE);
        table.rewards.forEach(row -> table.setWeightGroup(row, group));
        long w = Integer.MAX_VALUE;
        assertEquals(w * 3, table.getTotalWeightLong(true));
        assertSame(table.rewards.get(1), table.roll(ticket(w, w * 2), false));
        assertNull(table.roll(ticket(w - 1, w * 3), true));
        assertSame(table.rewards.get(0), table.roll(ticket(w, w * 3), true));
        assertSame(table.rewards.get(1), table.roll(ticket(w * 2, w * 3), true));
        assertEquals("50%", WeightedReward.chanceString(Integer.MAX_VALUE, w * 2));
        assertEquals("<0.01%", WeightedReward.chanceString(1, w * 3));
    }

    @Test void groupIdsAndExtensionsRoundTripWithoutLeakingWrapperKeysIntoRewards() throws Exception
    {
        RewardTable table = rewardTable("""
                {loot_size:1,book_ext:{x:1L},weight_groups:[{id:41,name:Pair,weight:9,group_ext:[kept]},{id:42,weight:2}],
                rewards:[{type:"absent:special",title:A,weight:2,weight_group:41,row_ext:{x:7L}},
                         {title:B,weight:5,weight_group:99},{title:C,weight:17}]}
                """);
        var a = table.rewards.get(0);
        assertInstanceOf(MissingReward.class, a.reward);
        assertEquals(9, a.getWeight());
        assertEquals(5, table.rewards.get(1).getWeight()); // dangling key: use the stored row weight
        assertNull(table.rewards.get(1).getWeightGroup());
        table.rewards.get(2).weight = 1;
        Collections.swap(table.rewards, 0, 2);
        var serialized = EditHistory.snapshot(table);
        var rows = serialized.getTagList("rewards", 10);
        assertFalse(rows.getCompoundTagAt(0).hasKey("weight"));
        assertFalse(rows.getCompoundTagAt(1).hasKey("weight_group"));
        assertEquals(9, rows.getCompoundTagAt(2).getInteger("weight"));
        assertEquals(41, rows.getCompoundTagAt(2).getInteger("weight_group"));
        assertFalse(EditHistory.snapshot(a.reward).hasKey("weight"));
        assertFalse(EditHistory.snapshot(a.reward).hasKey("weight_group"));

        RewardTable decoded = new RewardTable(table.file);
        decoded.readDataPreservingUnknown(serialized);
        assertEquals(serialized, EditHistory.snapshot(decoded));
        var buffer = io.netty.buffer.Unpooled.buffer();
        try
        {
            table.writeNetData(new DataOut(buffer));
            decoded.readNetData(new DataIn(buffer));
            assertEquals(0, buffer.readableBytes());
            assertEquals(serialized, EditHistory.snapshot(decoded));
            assertEquals(2, decoded.getWeightGroups().size());
            assertEquals(41, decoded.rewards.get(2).getWeightGroup().getId());

            var plain = rewardTable("{loot_size:1,rewards:[{weight:5}]}");
            plain.writeNetData(new DataOut(buffer.clear()));
            decoded.readNetData(new DataIn(buffer));
            assertEquals(0, buffer.readableBytes());
            assertTrue(decoded.getWeightGroups().isEmpty());
            assertEquals(EditHistory.snapshot(plain), EditHistory.snapshot(decoded));
        }
        finally { buffer.release(); }
    }

    @Test void clipboardFlattensGroupedWeightWithoutImportingMembership() throws Exception
    {
        var source = rewardTable("{rewards:[{weight:3,ext_value:91L}]}");
        var row = source.rewards.get(0);
        var group = source.addWeightGroup("A", 24);
        source.setWeightGroup(row, group);
        var clipboard = new QuestEntryClipboard();
        clipboard.copyReward(row);
        source.editWeightGroup(group, "Changed later", 45);
        var destination = new RewardTable(source.file);
        assertEquals(group.getId(), destination.addWeightGroup("Different group", 8).getId());
        var pasted = clipboard.pasteReward(destination);
        assertEquals(24, pasted.getWeight());
        assertNull(pasted.getWeightGroup());
        assertSame(destination.fakeQuest, pasted.reward.quest);
        assertEquals(91L, EditHistory.snapshot(pasted.reward).getLong("ext_value"));
    }

    @Test void rarityPresetsKeepLegacyDefaultsAndDoNotReplaceCrateIdentityOrExtras() throws Exception
    {
        var table = rewardTable("""
                {loot_size:1,rewards:[{weight:5}],loot_crate:{string_id:custom_loot,item_name:"Custom crate",color:12,glow:1b,
                crate_ext:{kept:1b},drops:{boss:28,"#boss":99,drop_ext:[kept]}}}
                """);
        var crate = table.lootCrate;
        var row = table.rewards.get(0);
        LootCratePreset.applyCreationDefaults(crate);
        assertEquals(12, crate.color.rgb()); // custom IDs are not auto-configured
        LootCratePreset.RARE.apply(crate);
        table.readDataPreservingUnknown(EditHistory.snapshot(table));
        var savedCrate = EditHistory.snapshot(table).getCompoundTag("loot_crate");
        assertEquals("custom_loot", table.lootCrate.getStringID());
        assertEquals("Custom crate", table.lootCrate.itemName);
        assertEquals(0x0094FF, table.lootCrate.color.rgb());
        assertFalse(table.lootCrate.glow);
        assertEquals(0, table.lootCrate.drops.boss);
        assertEquals(row.getWeight(), table.rewards.get(0).getWeight());
        assertTrue(savedCrate.getCompoundTag("crate_ext").getBoolean("kept"));
        assertEquals("kept", savedCrate.getCompoundTag("drops").getTagList("drop_ext", 8).getStringTagAt(0));

        String[] names = {"common", "uncommon", "rare", "epic", "legendary"};
        int[][] expected = {{0x92999A, 350, 10, 0}, {0x37AA69, 200, 90, 0}, {0x0094FF, 50, 200, 0},
                {0x8000FF, 9, 10, 10}, {0xFFC147, 1, 1, 190}};
        for (int i = 0; i < names.length; i++)
        {
            LootCrate legacy = new LootCrate(table);
            legacy.stringID = names[i];
            LootCratePreset.applyCreationDefaults(legacy);
            assertArrayEquals(expected[i], new int[]{legacy.color.rgb(), legacy.drops.passive, legacy.drops.monster, legacy.drops.boss});
            assertEquals(i == 4, legacy.glow);
        }
    }

    static class FixtureFile extends ServerQuestFile
    {
        private final File directory;
        long clock = 1;
        @Override protected long saveTimeNanos() { return clock; }
        FixtureFile(File directory) { super(null); this.directory = directory; }
        @Override public File getFolder() { return directory; }
        @Override public Collection<ServerQuestData> getAllData() { return Collections.emptyList(); }
        @Override public void save() {}
    }
}
