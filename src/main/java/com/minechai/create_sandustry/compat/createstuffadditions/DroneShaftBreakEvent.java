package com.minechai.create_sandustry.compat.createstuffadditions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Permission check attributed to the owner, with no player-held tool involved. */
public final class DroneShaftBreakEvent extends BlockEvent.BreakEvent {
    public DroneShaftBreakEvent(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer owner) {
        super(level, pos, state, owner);
    }
}
