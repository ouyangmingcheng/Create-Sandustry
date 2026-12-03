package com.minechai.create_sandustry.compat.jei;

import com.minechai.create_sandustry.compat.jei.animation.AnimatedKineticPress;
import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;

import net.minecraft.client.gui.GuiGraphics;

public final class KineticPressAssemblySubCategory extends SequencedAssemblySubCategory {
    private final AnimatedKineticPress press = new AnimatedKineticPress();

    public KineticPressAssemblySubCategory() {
        super(25);
    }

    @Override
    public void draw(SequencedRecipe<?> recipe, GuiGraphics graphics, double mouseX, double mouseY, int index) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(getWidth() / 2.0, 43, 0);
        pose.scale(0.65F, 0.65F, 1.0F);
        press.draw(graphics, 0, 0);
        pose.popPose();
    }
}
