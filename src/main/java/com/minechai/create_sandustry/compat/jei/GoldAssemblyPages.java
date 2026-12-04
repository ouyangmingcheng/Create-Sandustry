package com.minechai.create_sandustry.compat.jei;

import java.util.List;
import java.util.Optional;

import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory.AssemblyDeploying;
import com.simibubi.create.foundation.utility.CreateLang;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Per-layout page state for Create's sequenced assembly category. */
public final class GoldAssemblyPages implements ISlottedRecipeWidget, IJeiInputHandler {
    private static final int STEPS_PER_PAGE = 6;
    private static final int CATEGORY_WIDTH = 180;
    private static final int CONTROL_Y = 105;
    private static final ScreenRectangle AREA = new ScreenRectangle(0, 0, CATEGORY_WIDTH, 115);
    private static final String[] ORDINALS = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private final GoldAssemblyRecipe recipe;
    private final List<IRecipeSlotDrawable> slots;
    private final AssemblyDeploying deployer = new AssemblyDeploying();
    private int page;

    @SuppressWarnings("removal")
    public GoldAssemblyPages(GoldAssemblyRecipe recipe, List<IRecipeSlotDrawable> slots) {
        this.recipe = recipe;
        this.slots = slots;
        slots.getFirst().addTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(
                "tooltip.createsandustry.gold_part.value", 0).withStyle(ChatFormatting.GOLD)));
        positionSlots();
    }

    @Override
    public ScreenPosition getPosition() {
        return AREA.position();
    }

    @Override
    public ScreenRectangle getArea() {
        return AREA;
    }

    private int firstStep() {
        return page * STEPS_PER_PAGE;
    }

    private int lastStep() {
        return Math.min(slots.size(), firstStep() + STEPS_PER_PAGE);
    }

    private int stepX(int step) {
        int width = deployer.getWidth();
        int spacing = width + 3;
        int rowWidth = (lastStep() - firstStep()) * spacing - 3;
        return (CATEGORY_WIDTH - rowWidth + 1) / 2 + (step - firstStep()) * spacing;
    }

    private void positionSlots() {
        for (int step = firstStep(); step < lastStep(); step++) {
            slots.get(step).setPosition(stepX(step) + 4, 15);
        }
    }

    @Override
    public void drawWidget(GuiGraphics graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        for (int step = firstStep(); step < lastStep(); step++) {
            int x = stepX(step);
            String ordinal = ORDINALS[step];
            graphics.drawString(font, ordinal, x + (deployer.getWidth() - font.width(ordinal) + 1) / 2, 2, 0xFF888888, false);
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(x, 0, 0);
            deployer.draw(recipe.getSequence().get(step), graphics, mouseX - x, mouseY, step);
            pose.popPose();
            var slot = slots.get(step);
            slot.draw(graphics, slot.isMouseOver(mouseX, mouseY));
        }
        graphics.drawString(font, "<", 63, CONTROL_Y, page > 0 ? 0xFF555555 : 0xFFAAAAAA, false);
        graphics.drawString(font, ">", 111, CONTROL_Y, page == 0 ? 0xFF555555 : 0xFFAAAAAA, false);
        String indicator = (page + 1) + " / 2";
        graphics.drawString(font, indicator, (CATEGORY_WIDTH - font.width(indicator)) / 2, CONTROL_Y, 0xFF555555, false);
    }

    @Override
    public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double mouseX, double mouseY) {
        for (int step = firstStep(); step < lastStep(); step++) {
            var slot = slots.get(step);
            if (slot.isMouseOver(mouseX, mouseY)) return Optional.of(new RecipeSlotUnderMouse(slot, 0, 0));
        }
        return Optional.empty();
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (mouseY <= 5 || mouseY >= 84 || getSlotUnderMouse(mouseX, mouseY).isPresent()) return;
        for (int step = firstStep(); step < lastStep(); step++) {
            int x = stepX(step);
            if (mouseX < x || mouseX >= x + deployer.getWidth()) continue;
            tooltip.add(CreateLang.translateDirect("recipe.assembly.step", step + 1));
            tooltip.add(recipe.getSequence().get(step).getAsAssemblyRecipe().getDescriptionForAssembly()
                    .plainCopy().withStyle(ChatFormatting.DARK_GREEN));
            return;
        }
    }

    @Override
    public boolean handleMouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (deltaY == 0) return false;
        return showPage(deltaY < 0 ? 1 : 0, false);
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
        if (!input.getKey().equals(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT))
                || mouseY < CONTROL_Y - 1 || mouseY >= CONTROL_Y + 10) return false;
        if (mouseX >= 59 && mouseX < 75) return showPage(0, input.isSimulate());
        if (mouseX >= 105 && mouseX < 121) return showPage(1, input.isSimulate());
        return false;
    }

    private boolean showPage(int nextPage, boolean simulate) {
        if (page == nextPage) return false;
        if (!simulate) {
            page = nextPage;
            positionSlots();
        }
        return true;
    }
}
