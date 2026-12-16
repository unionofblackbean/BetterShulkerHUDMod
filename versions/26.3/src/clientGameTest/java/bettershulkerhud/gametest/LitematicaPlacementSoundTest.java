package bettershulkerhud.gametest;

import fi.dy.masa.malilib.config.options.ConfigBoolean;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;

final class LitematicaPlacementSoundTest {
    private LitematicaPlacementSoundTest() {}

    static void verify(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        BlockPos pos = singleplayer.getServer().computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            BlockPos target = player.blockPosition().east(2);
            player.level().setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
            player.level().setBlockAndUpdate(target.below(), Blocks.STONE.defaultBlockState());
            player.getInventory().setSelectedItem(new ItemStack(Items.GLASS, 2));
            return target;
        });
        context.waitFor(client -> client.level.getBlockState(pos).isAir()
                && client.level.getBlockState(pos.below()).is(Blocks.STONE)
                && client.player.getMainHandItem().is(Items.GLASS));

        AtomicInteger placementSounds = new AtomicInteger();
        context.runOnClient(client -> {
            ConfigBoolean easyPlace = litematicaConfig("EASY_PLACE_MODE");
            ConfigBoolean restriction = litematicaConfig("PLACEMENT_RESTRICTION");
            boolean wasEnabled = easyPlace.getBooleanValue();
            boolean wasRestricted = restriction.getBooleanValue();
            var soundId = Blocks.GLASS.defaultBlockState().getSoundType().getPlaceSound().location();
            SoundEventListener listener = (sound, event, range) -> {
                if (sound.getSource() == SoundSource.BLOCKS && sound.getIdentifier().equals(soundId)
                        && BlockPos.containing(sound.getX(), sound.getY(), sound.getZ()).equals(pos)) {
                    placementSounds.incrementAndGet();
                }
            };
            client.getSoundManager().addListener(listener);
            try {
                easyPlace.setBooleanValue(true);
                restriction.setBooleanValue(false);
                // There is no schematic in this world, so Litematica leaves placement to vanilla.
                BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos),
                        Direction.UP, pos.below(), false);
                client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
            } finally {
                client.getSoundManager().removeListener(listener);
                restriction.setBooleanValue(wasRestricted);
                easyPlace.setBooleanValue(wasEnabled);
            }
        });
        singleplayer.getServer().waitFor(server -> server.getPlayerList().getPlayers().getFirst()
                .level().getBlockState(pos).is(Blocks.GLASS));
        context.waitFor(client -> client.level.getBlockState(pos).is(Blocks.GLASS));
        if (placementSounds.get() != 1) {
            throw new AssertionError("Expected one local glass placement sound with Easy Place enabled, got "
                    + placementSounds.get());
        }
        LoggerFactory.getLogger(LitematicaPlacementSoundTest.class)
                .info("Litematica Easy Place: server confirmed placement and client played one glass placement sound");
    }

    private static ConfigBoolean litematicaConfig(String name) {
        try {
            return (ConfigBoolean) Class.forName("fi.dy.masa.litematica.config.Configs$Generic")
                    .getField(name).get(null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot configure Litematica for the placement sound test", exception);
        }
    }
}
