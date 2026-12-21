package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import gay.carhti.world_tweaks.utils.TweakRegistry.RemoteChunkLoadType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Remote Pressure Plates: link a pressure plate to a Fishing Rod or Totem of Undying so it
 * can be triggered remotely. Triggering keeps the target chunk loaded (optionally as a
 * cheaper, block-ticking "lazy" chunk) and holds the plate pressed for a set duration.
 */
public final class RemotePlateManager {
    private static final String LINK_TAG_KEY = "world_tweaks_remote_plate";
    private static final int RADIUS_LOADED = 2; // Level 31: entity-ticking chunk
    private static final int RADIUS_LAZY = 1;   // Level 32: block/redstone-ticking (lazy) chunk

    public record RemotePlateLink(String dimensionId, BlockPos pos) {}

    private record ChunkKey(String dimensionId, long packedChunk) {}

    private static final class ActivePulse {
        final String dimensionId;
        final BlockPos pos;
        int remainingTicks;

        ActivePulse(String dimensionId, BlockPos pos, int remainingTicks) {
            this.dimensionId = dimensionId;
            this.pos = pos;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ChunkLease {
        final ServerLevel level;
        final ChunkPos chunkPos;
        final boolean ticketAddedByMod;
        int radius;
        int remainingTicks;

        ChunkLease(ServerLevel level, ChunkPos chunkPos, int radius, boolean ticketAddedByMod, int remainingTicks) {
            this.level = level;
            this.chunkPos = chunkPos;
            this.radius = radius;
            this.ticketAddedByMod = ticketAddedByMod;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final Map<String, ActivePulse> ACTIVE_PULSES = new HashMap<>();
    private static final Map<ChunkKey, ChunkLease> CHUNK_LEASES = new HashMap<>();

    private RemotePlateManager() {}

    /**
     * Fabric UseBlockCallback handler: Shift-right-click a pressure plate with a Fishing Rod or Totem to link it.
     */
    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (player == null || level == null || hitResult == null || player.isSpectator() || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hitResult.getBlockPos();
        if (!(level.getBlockState(pos).getBlock() instanceof BasePressurePlateBlock)) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        boolean isRod = stack.getItem() instanceof FishingRodItem
                && TweakRegistry.REMOTE_FISHING_ROD != null
                && TweakRegistry.REMOTE_FISHING_ROD.isEnabled();
        boolean isTotem = stack.is(Items.TOTEM_OF_UNDYING)
                && TweakRegistry.REMOTE_TOTEM != null
                && TweakRegistry.REMOTE_TOTEM.isEnabled();

        if (!isRod && !isTotem) {
            return InteractionResult.PASS;
        }

        // Consume on client so the rod does not cast while linking
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            String dimId = serverLevel.dimension().identifier().toString();
            writeLink(stack, dimId, pos);

            serverLevel.playSound(
                    null,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS,
                    0.7f,
                    1.25f
            );

            Component msg = Component.translatable(
                    "message.world_tweaks.remote_plate.linked",
                    stack.getHoverName(),
                    pos.getX(), pos.getY(), pos.getZ()
            );
            serverPlayer.sendOverlayMessage(msg);
        }

        return InteractionResult.SUCCESS;
    }

    /**
     * Triggered when a player reels in a linked Fishing Rod.
     */
    public static void onFishingRodReel(ServerPlayer player, ItemStack stack) {
        Tweak tweak = TweakRegistry.REMOTE_FISHING_ROD;
        if (tweak == null || !tweak.isEnabled() || player == null || stack.isEmpty()
                || !WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }

        RemotePlateLink link = readLink(stack);
        if (link == null) {
            return;
        }

        int chunkLoadTicks = tweak.getInt("chunk_loading_duration", 20);
        RemoteChunkLoadType loadType = tweak.getEnum("chunk_loading_type", RemoteChunkLoadType.LOADED);
        int pulseTicks = tweak.getInt("pulse_duration", 10);

        triggerPulse(
                player.level().getServer(),
                link,
                chunkLoadTicks,
                loadType,
                pulseTicks,
                player,
                stack
        );
    }

    /**
     * Triggered right after a linked Totem of Undying pops to save the player from death.
     */
    public static void onTotemPopped(ServerPlayer player, RemotePlateLink link, ItemStack stack) {
        Tweak tweak = TweakRegistry.REMOTE_TOTEM;
        if (tweak == null || !tweak.isEnabled() || player == null || link == null
                || !WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }

        int chunkLoadTicks = tweak.getInt("chunk_loading_duration", 20);
        RemoteChunkLoadType loadType = tweak.getEnum("chunk_loading_type", RemoteChunkLoadType.LOADED);
        int pulseTicks = tweak.getInt("pulse_duration", 10);

        triggerPulse(
                player.level().getServer(),
                link,
                chunkLoadTicks,
                loadType,
                pulseTicks,
                player,
                stack
        );
    }

    public static RemotePlateLink readLink(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return null;
        }
        CompoundTag root = customData.copyTag();
        Optional<CompoundTag> linkOpt = root.getCompound(LINK_TAG_KEY);
        if (linkOpt.isEmpty()) {
            return null;
        }
        CompoundTag tag = linkOpt.get();
        String dim = tag.getStringOr("dimension", "");
        if (dim.isEmpty()) {
            return null;
        }
        int x = tag.getIntOr("x", 0);
        int y = tag.getIntOr("y", 0);
        int z = tag.getIntOr("z", 0);
        return new RemotePlateLink(dim, new BlockPos(x, y, z));
    }

    private static void writeLink(ItemStack stack, String dimensionId, BlockPos pos) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("dimension", dimensionId);
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            root.put(LINK_TAG_KEY, tag);
        });
    }

    private static void clearLink(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return;
        }
        CompoundTag root = customData.copyTag();
        if (root.getCompound(LINK_TAG_KEY).isEmpty()) {
            return;
        }
        root.remove(LINK_TAG_KEY);
        if (root.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        }
    }

    private static void triggerPulse(MinecraftServer server, RemotePlateLink link,
                                     int chunkLoadTicks, RemoteChunkLoadType loadType, int pulseTicks,
                                     ServerPlayer sourcePlayer, ItemStack sourceStack) {
        if (server == null || link == null) {
            return;
        }

        BlockPos pos = link.pos().immutable();
        ServerLevel targetLevel = findLevelByDimensionId(server, link.dimensionId());
        if (targetLevel == null) {
            handleMissingPlate(sourcePlayer, sourceStack);
            return;
        }

        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        ChunkPos chunkPos = new ChunkPos(chunkX, chunkZ);
        long packedChunk = ChunkPos.pack(chunkX, chunkZ);
        ChunkKey chunkKey = new ChunkKey(link.dimensionId(), packedChunk);

        int radius = (loadType == RemoteChunkLoadType.LAZY) ? RADIUS_LAZY : RADIUS_LOADED;
        int leaseTicks = Math.max(chunkLoadTicks, pulseTicks + 1);
        boolean createdNewLease = acquireChunkLease(targetLevel, chunkKey, chunkPos, radius, leaseTicks);

        // Verify the linked block is still a pressure plate once loaded
        BlockState state = targetLevel.getBlockState(pos);
        if (!(state.getBlock() instanceof BasePressurePlateBlock)) {
            if (createdNewLease) {
                releaseChunkLease(chunkKey);
            }
            handleMissingPlate(sourcePlayer, sourceStack);
            return;
        }

        String pulseKey = link.dimensionId() + "|" + pos.asLong();
        ActivePulse existing = ACTIVE_PULSES.get(pulseKey);
        if (existing != null) {
            existing.remainingTicks = Math.max(existing.remainingTicks, pulseTicks);
        } else {
            ACTIVE_PULSES.put(pulseKey, new ActivePulse(link.dimensionId(), pos, pulseTicks));
        }

        setPlatePressed(targetLevel, pos, true);

        if (sourcePlayer != null) {
            sourcePlayer.sendOverlayMessage(
                    Component.translatable("message.world_tweaks.remote_plate.triggered")
                            .withColor(TextColor.GRAY).withStyle(ChatFormatting.ITALIC)
            );
        }
    }

    private static void handleMissingPlate(ServerPlayer sourcePlayer, ItemStack sourceStack) {
        if (sourcePlayer != null) {
            sourcePlayer.sendOverlayMessage(
                    Component.translatable("message.world_tweaks.remote_plate.missing")
            );
        }
        clearLink(sourceStack);
        if (sourcePlayer != null) {
            sourcePlayer.inventoryMenu.broadcastChanges();
        }
    }

    public static void onServerTick(MinecraftServer server) {
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }
        if (!ACTIVE_PULSES.isEmpty()) {
            var pulseIt = ACTIVE_PULSES.entrySet().iterator();
            while (pulseIt.hasNext()) {
                ActivePulse pulse = pulseIt.next().getValue();
                ServerLevel targetLevel = findLevelByDimensionId(server, pulse.dimensionId);

                if (targetLevel == null) {
                    pulseIt.remove();
                    continue;
                }

                pulse.remainingTicks--;
                if (pulse.remainingTicks > 0) {
                    setPlatePressed(targetLevel, pulse.pos, true);
                } else {
                    setPlatePressed(targetLevel, pulse.pos, false);
                    pulseIt.remove();
                }
            }
        }

        if (!CHUNK_LEASES.isEmpty()) {
            var leaseIt = CHUNK_LEASES.entrySet().iterator();
            while (leaseIt.hasNext()) {
                ChunkLease lease = leaseIt.next().getValue();
                lease.remainingTicks--;
                if (lease.remainingTicks <= 0) {
                    if (lease.ticketAddedByMod) {
                        lease.level.getChunkSource().removeTicketWithRadius(
                                TicketType.FORCED, lease.chunkPos, lease.radius
                        );
                    }
                    leaseIt.remove();
                }
            }
        }
    }

    public static void onServerStopping(MinecraftServer server) {
        for (ActivePulse pulse : ACTIVE_PULSES.values()) {
            ServerLevel level = findLevelByDimensionId(server, pulse.dimensionId);
            if (level != null) {
                setPlatePressed(level, pulse.pos, false);
            }
        }
        ACTIVE_PULSES.clear();

        for (ChunkLease lease : CHUNK_LEASES.values()) {
            if (lease.ticketAddedByMod) {
                lease.level.getChunkSource().removeTicketWithRadius(
                        TicketType.FORCED, lease.chunkPos, lease.radius
                );
            }
        }
        CHUNK_LEASES.clear();
    }

    private static boolean acquireChunkLease(ServerLevel level, ChunkKey key, ChunkPos chunkPos,
                                             int desiredRadius, int leaseTicks) {
        ChunkLease existing = CHUNK_LEASES.get(key);
        if (existing != null) {
            existing.remainingTicks = Math.max(existing.remainingTicks, leaseTicks);
            // Upgrade Lazy -> Loaded if a stronger load type is requested on the same chunk
            if (existing.ticketAddedByMod && desiredRadius > existing.radius) {
                level.getChunkSource().addTicketWithRadius(TicketType.FORCED, chunkPos, desiredRadius);
                level.getChunkSource().removeTicketWithRadius(TicketType.FORCED, chunkPos, existing.radius);
                existing.radius = desiredRadius;
            }
            return false;
        }

        boolean alreadyForced = level.getForceLoadedChunks().contains(key.packedChunk());
        if (!alreadyForced) {
            level.getChunkSource().addTicketWithRadius(TicketType.FORCED, chunkPos, desiredRadius);
        }
        CHUNK_LEASES.put(key, new ChunkLease(level, chunkPos, desiredRadius, !alreadyForced, leaseTicks));
        return true;
    }

    private static void releaseChunkLease(ChunkKey key) {
        ChunkLease lease = CHUNK_LEASES.remove(key);
        if (lease != null && lease.ticketAddedByMod) {
            lease.level.getChunkSource().removeTicketWithRadius(
                    TicketType.FORCED, lease.chunkPos, lease.radius
            );
        }
    }

    private static void setPlatePressed(ServerLevel level, BlockPos pos, boolean pressed) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block instanceof BasePressurePlateBlock)) {
            return;
        }

        BlockState nextState = state;
        if (state.hasProperty(PressurePlateBlock.POWERED)) {
            if (state.getValue(PressurePlateBlock.POWERED) != pressed) {
                nextState = state.setValue(PressurePlateBlock.POWERED, pressed);
            }
        } else if (state.hasProperty(WeightedPressurePlateBlock.POWER)) {
            int desiredPower = pressed ? 15 : 0;
            if (state.getValue(WeightedPressurePlateBlock.POWER) != desiredPower) {
                nextState = state.setValue(WeightedPressurePlateBlock.POWER, desiredPower);
            }
        }

        if (nextState != state) {
            level.setBlock(pos, nextState, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos.below(), block);
        }

        if (!pressed) {
            level.scheduleTick(pos, block, 1);
        }
    }

    private static ServerLevel findLevelByDimensionId(MinecraftServer server, String dimensionId) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().toString().equals(dimensionId)) {
                return level;
            }
        }
        return null;
    }
}