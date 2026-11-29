package com.crystalobsidian.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class CrystalObsidianMod implements ClientModInitializer {

    public static boolean enabled = true;
    private static boolean busy = false;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("aç")
                .executes(context -> {
                    enabled = true;
                    context.getSource().sendFeedback(Text.literal("§a[Crystal Obsidyen] Özellik açıldı."));
                    return 1;
                }));

            dispatcher.register(ClientCommandManager.literal("kapa")
                .executes(context -> {
                    enabled = false;
                    context.getSource().sendFeedback(Text.literal("§c[Crystal Obsidyen] Özellik kapatıldı."));
                    return 1;
                }));
        });

        UseBlockCallback.EVENT.register(this::onUseBlock);
    }

    private ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (busy || !world.isClient || !enabled) return ActionResult.PASS;

        ItemStack stack = player.getStackInHand(hand);
        if (stack.getItem() != Items.END_CRYSTAL) return ActionResult.PASS;

        BlockPos pos = hitResult.getBlockPos();
        Direction side = hitResult.getSide();
        BlockPos placePos = pos.offset(side);

        if (world.getBlockState(pos).isOf(Blocks.OBSIDIAN) || world.getBlockState(pos).isOf(Blocks.BEDROCK)) {
            return ActionResult.PASS;
        }

        if (!world.getBlockState(placePos).isAir() || !world.getBlockState(placePos.up()).isAir()) {
            return ActionResult.PASS;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.interactionManager == null || client.player == null || client.getNetworkHandler() == null) {
            return ActionResult.PASS;
        }

        int obsidianSlot = findObsidianSlot(client.player);
        if (obsidianSlot == -1) return ActionResult.PASS;

        int previousSlot = client.player.getInventory().selectedSlot;

        busy = true;
        try {
            client.player.getInventory().selectedSlot = obsidianSlot;
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(obsidianSlot));
            client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hitResult);

            client.player.getInventory().selectedSlot = previousSlot;
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(previousSlot));

            if (world.getBlockState(placePos).isOf(Blocks.OBSIDIAN)) {
                Vec3d crystalHitVec = Vec3d.ofCenter(placePos).add(0, 0.5, 0);
                client.interactionManager.interactBlock(client.player, hand,
                        new BlockHitResult(crystalHitVec, Direction.UP, placePos, false));
            }
        } finally {
            busy = false;
        }

        return ActionResult.SUCCESS;
    }

    private int findObsidianSlot(PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.getItem() == Items.OBSIDIAN) {
                return i;
            }
        }
        return -1;
    }
}
