package com.wasteline.hazard;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.wasteline.WastelineMod;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Admin commands (permission 2):
 * <pre>
 * /wasteline hazard gas &lt;radius&gt; &lt;seconds&gt;   gas zone where you stand (no warning phase)
 * /wasteline hazard event &lt;heli_crash|police_wreck|convoy&gt;   start an event where you stand
 * /wasteline hazard status
 * </pre>
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class HazardCommands {
    private HazardCommands() {
    }

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("wasteline")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("hazard")
                        .then(Commands.literal("gas").then(Commands.argument("radius", IntegerArgumentType.integer(1, 512))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 86400)).executes(c -> {
                                    ServerLevel level = c.getSource().getLevel();
                                    BlockPos pos = BlockPos.containing(c.getSource().getPosition());
                                    long now = level.getGameTime();
                                    GasZones.get(level).addDynamic(new GasRules.Zone(pos.getX(), pos.getZ(),
                                            IntegerArgumentType.getInteger(c, "radius"), now,
                                            now + IntegerArgumentType.getInteger(c, "seconds") * 20L));
                                    var all = GasZones.get(level).all(now);
                                    level.players().forEach(p -> HazardEvents.sync(p, all));
                                    c.getSource().sendSuccess(() -> Component.literal("Gas zone created at " + pos.toShortString()), true);
                                    return 1;
                                }))))
                        .then(Commands.literal("event").then(Commands.argument("kind", StringArgumentType.word()).executes(c -> {
                            DynamicEvents.Kind kind;
                            try {
                                kind = DynamicEvents.Kind.valueOf(StringArgumentType.getString(c, "kind").toUpperCase(java.util.Locale.ROOT));
                            } catch (IllegalArgumentException e) {
                                c.getSource().sendFailure(Component.literal("Kinds: heli_crash, police_wreck, convoy"));
                                return 0;
                            }
                            ServerLevel level = c.getSource().getLevel();
                            var a = DynamicEvents.get(level).start(level, kind, BlockPos.containing(c.getSource().getPosition()), level.getGameTime());
                            c.getSource().sendSuccess(() -> Component.literal("Started " + kind.getSerializedName() + " at "
                                    + a.center().toShortString() + " (" + a.entities().size() + " guards and loot)"), true);
                            return 1;
                        })))
                        .then(Commands.literal("status").executes(c -> {
                            ServerLevel level = c.getSource().getServer().overworld();
                            long now = level.getGameTime();
                            c.getSource().sendSuccess(() -> Component.literal("Gas zones: " + GasZones.get(level).all(now).size()
                                    + ", active events: " + DynamicEvents.get(level).active().size()), false);
                            return 1;
                        }))));
    }
}
