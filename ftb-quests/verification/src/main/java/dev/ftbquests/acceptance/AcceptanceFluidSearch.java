package dev.ftbquests.acceptance;

import com.feed_the_beast.ftblib.lib.gui.Button;
import com.feed_the_beast.ftblib.lib.gui.GuiWrapper;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.TextBox;
import com.feed_the_beast.ftblib.lib.gui.misc.GuiSelectFluid;
import com.feed_the_beast.ftblib.lib.util.PinyinSearch;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import com.feed_the_beast.ftbquests.client.ClientQuestFile;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.task.FTBQuestsTasks;
import com.feed_the_beast.ftbquests.quest.task.FluidTask;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.concurrent.CompletableFuture;

@SideOnly(Side.CLIENT)
public final class AcceptanceFluidSearch
{
    private static final String DISPLAY_NAME = "浓缩硫酸";
    private static final String REGISTRY_NAME = "ftbquests_acceptance_acid";
    private static final Fluid ACID = new Fluid(REGISTRY_NAME, new ResourceLocation("blocks/lava_still"),
        new ResourceLocation("blocks/lava_flow"))
    {
        @Override public String getLocalizedName(FluidStack stack) { return DISPLAY_NAME; }
    };

    private final Minecraft mc = Minecraft.getMinecraft();
    private boolean launched;
    private int ticks, openedAt;
    private GuiScreen previous;
    private TextBox searchBox;
    private Panel results;
    private FluidTask selected;

    public static void register()
    {
        AcceptanceMod.require(FluidRegistry.registerFluid(ACID), "Fluid search fixture name is already registered");
    }

    public static void install()
    {
        MinecraftForge.EVENT_BUS.register(new AcceptanceFluidSearch());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END) return;
        try
        {
            AcceptanceMod.require(++ticks <= 900, "Fluid search fixture timed out");
            if (!launched && mc.currentScreen instanceof GuiMainMenu)
            {
                launched = true;
                mc.launchIntegratedServer("fluid-search-acceptance", "Fluid search",
                    new WorldSettings(23, GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            else if (searchBox == null && mc.player != null && ClientQuestFile.exists())
            {
                openSelector();
            }
            else if (searchBox != null)
            {
                if (fluidButton(ACID) == null)
                {
                    AcceptanceMod.require(ticks - openedAt < 160, "Full pinyin did not refresh the fluid results");
                    return;
                }
                verifyQueries();
                finish("PASS", "Fluid task selector matches Chinese, full pinyin, initials and registry names, then returns the registered fluid", null);
            }
        }
        catch (Throwable error)
        {
            finish("FAIL", "Fluid task selector search", error);
        }
    }

    private void openSelector()
    {
        CompletableFuture<Void> resumeIndexing = new CompletableFuture<>();
        PinyinSearch.executor().execute(resumeIndexing::join);
        try
        {
            previous = mc.currentScreen;
            FTBQuestsTasks.FLUID.getGuiProvider().openCreationGui(() -> mc.displayGuiScreen(previous),
                new Quest(new Chapter(ClientQuestFile.INSTANCE)), task -> selected = (FluidTask) task);
            GuiSelectFluid selector = (GuiSelectFluid) ((GuiWrapper) mc.currentScreen).getGui();
            searchBox = selector.widgets.stream().filter(TextBox.class::isInstance).map(TextBox.class::cast).findFirst().orElseThrow();
            results = selector.widgets.stream().filter(Panel.class::isInstance).map(Panel.class::cast).findFirst().orElseThrow();
            searchBox.setText(DISPLAY_NAME);
            AcceptanceMod.require(fluidButton(ACID) != null, "Chinese name did not match while the index was preparing");
            searchBox.setText("nongsuoliusuan");
            AcceptanceMod.require(fluidButton(ACID) == null, "Cold pinyin query unexpectedly matched");
            openedAt = ticks;
        }
        finally
        {
            resumeIndexing.complete(null);
        }
    }

    private void verifyQueries()
    {
        searchBox.setText("nong suo liu suan");
        AcceptanceMod.require(fluidButton(ACID) != null, "Spaced pinyin did not match");
        searchBox.setText(REGISTRY_NAME);
        AcceptanceMod.require(fluidButton(ACID) != null, "Registry name did not match");
        searchBox.setText("unrelated_fluid");
        AcceptanceMod.require(results.widgets.isEmpty(), "Unrelated fluid query left visible rows");
        searchBox.setText("shui");
        AcceptanceMod.require(fluidButton(FluidRegistry.WATER) != null, "Pinyin did not match vanilla water in Chinese");
        searchBox.setText("NSLS");
        Button match = fluidButton(ACID);
        AcceptanceMod.require(match != null, "Pinyin initials did not match");
        match.onClicked(MouseButton.LEFT);
        AcceptanceMod.require(selected != null && selected.fluid == ACID && mc.currentScreen == previous,
            "Selecting the match did not return the registered fluid to the previous screen");
    }

    private Button fluidButton(Fluid fluid)
    {
        for (var widget : results.widgets)
        {
            if (widget instanceof Button button && button.getIngredientUnderMouse() instanceof FluidStack stack
                && stack.getFluid() == fluid) return button;
        }
        return null;
    }

    private void finish(String result, String detail, Throwable error)
    {
        MinecraftForge.EVENT_BUS.unregister(this);
        AcceptanceMod.report(result, detail, error);
        mc.shutdown();
    }
}
