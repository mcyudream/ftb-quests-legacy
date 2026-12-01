package com.feed_the_beast.ftblib.lib.gui.misc;

import com.feed_the_beast.ftblib.lib.gui.GuiHelper;
import com.feed_the_beast.ftblib.lib.gui.GuiIcons;
import com.feed_the_beast.ftblib.lib.gui.IOpenableGui;
import com.feed_the_beast.ftblib.lib.gui.Panel;
import com.feed_the_beast.ftblib.lib.gui.SimpleTextButton;
import com.feed_the_beast.ftblib.lib.gui.Widget;
import com.feed_the_beast.ftblib.lib.icon.Color4I;
import com.feed_the_beast.ftblib.lib.icon.Icon;
import com.feed_the_beast.ftblib.lib.util.PinyinSearch;
import com.feed_the_beast.ftblib.lib.util.misc.MouseButton;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * @author LatvianModder
 */
public class GuiSelectFluid extends GuiButtonListBase
{
	private final IOpenableGui callbackGui;
	private final Supplier<Fluid> defaultFluid;
	private final Consumer<Fluid> callback;
	private final Map<String, PinyinSearch.IndexedKey> searchKeys = new HashMap<>();
	private CompletableFuture<Void> searchIndex;
	private String lastQuery = "";
	private PinyinSearch.Query filterQuery = PinyinSearch.query("");

	public GuiSelectFluid(IOpenableGui g, Supplier<Fluid> def, Consumer<Fluid> c)
	{
		callbackGui = g;
		defaultFluid = def;
		callback = c;
		setTitle(I18n.format("ftblib.select_fluid.gui"));
		setHasSearchBox(true);
	}

	@Override
	public void addButtons(Panel panel)
	{
		List<PinyinSearch.IndexedKey> pending = new ArrayList<>();
		if (defaultFluid.get() == null)
		{
			String title = I18n.format("ftblib.select_fluid.none");
			panel.add(new FluidButton(panel, title, GuiIcons.BARRIER, null, searchKey(title, pending)));
		}

		for (Fluid fluid : FluidRegistry.getRegisteredFluids().values())
		{
			FluidStack fluidStack = new FluidStack(fluid, Fluid.BUCKET_VOLUME);
			String title = fluid.getLocalizedName(fluidStack);
			Icon icon = Icon.getIcon(fluid.getStill(fluidStack).toString()).withTint(Color4I.rgb(fluid.getColor(fluidStack)));
			panel.add(new FluidButton(panel, title, icon, fluid, searchKey(title + " " + fluid.getName(), pending)));
		}

		if (!pending.isEmpty())
		{
			searchIndex = CompletableFuture.runAsync(() -> pending.forEach(PinyinSearch.IndexedKey::prepare), PinyinSearch.executor());
		}
	}

	private PinyinSearch.IndexedKey searchKey(String text, List<PinyinSearch.IndexedKey> pending)
	{
		return searchKeys.computeIfAbsent(text, name -> {
			PinyinSearch.IndexedKey key = new PinyinSearch.IndexedKey(name);
			pending.add(key);
			return key;
		});
	}

	@Override
	public boolean matchesFilter(Widget widget, String query)
	{
		if (super.matchesFilter(widget, query))
		{
			return true;
		}

		if (!(widget instanceof FluidButton button))
		{
			return false;
		}

		if (!lastQuery.equals(query))
		{
			lastQuery = query;
			filterQuery = PinyinSearch.query(query);
		}

		return button.searchKey.matches(filterQuery);
	}

	@Override
	public void tick()
	{
		super.tick();
		if (searchIndex != null && searchIndex.isDone())
		{
			searchIndex = null;
			if (!lastQuery.isEmpty())
			{
				refreshFilter();
			}
		}
	}

	private final class FluidButton extends SimpleTextButton
	{
		@Nullable
		private final Fluid fluid;
		private final PinyinSearch.IndexedKey searchKey;

		private FluidButton(Panel panel, String title, Icon icon, @Nullable Fluid fluid, PinyinSearch.IndexedKey searchKey)
		{
			super(panel, title, icon);
			this.fluid = fluid;
			this.searchKey = searchKey;
		}

		@Override
		public void onClicked(MouseButton button)
		{
			GuiHelper.playClickSound();
			callbackGui.openGui();
			callback.accept(fluid);
		}

		@Override
		public Object getIngredientUnderMouse()
		{
			return fluid == null ? super.getIngredientUnderMouse() : new FluidStack(fluid, Fluid.BUCKET_VOLUME);
		}
	}
}
