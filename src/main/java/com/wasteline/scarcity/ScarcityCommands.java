package com.wasteline.scarcity;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.scarcity.ScarcityData.LootType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.commands.ReloadCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Admin commands (permission level 2):
 * <pre>
 * /wasteline economy status       per-type counts against nominal, spawn points, last tick's work
 * /wasteline economy reload       reload datapacks (loot types, zones, starter kits)
 * /wasteline economy wipe         despawn all engine loot and reset the books
 * /wasteline spawnpoint add &lt;usage[,usage...]&gt;   add a point where you stand
 * /wasteline spawnpoint remove [radius]          remove points near you (default 2)
 * /wasteline spawnpoint count
 * </pre>
 * Also gives fresh survivors their starter kit.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class ScarcityCommands {
    private ScarcityCommands() {
    }

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("wasteline")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("economy")
                        .then(Commands.literal("status").executes(ScarcityCommands::status))
                        .then(Commands.literal("reload").executes(c -> {
                            ReloadCommand.reloadPacks(c.getSource().getServer().getPackRepository().getSelectedIds(), c.getSource());
                            return 1;
                        }))
                        .then(Commands.literal("wipe").executes(ScarcityCommands::wipe)))
                .then(Commands.literal("spawnpoint")
                        .then(Commands.literal("add").then(Commands.argument("usage", StringArgumentType.greedyString())
                                .executes(ScarcityCommands::addPoint)))
                        .then(Commands.literal("remove").executes(c -> removePoints(c, 2))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(0, 512))
                                        .executes(c -> removePoints(c, IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("count").executes(ScarcityCommands::countPoints))));
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getServer().overworld();
        LootLedger ledger = LootLedger.get(level);
        Map<Identifier, LootType> types = ScarcityData.lootTypes();
        ScarcityEngine.Report r = ScarcityEvents.lastReport();
        c.getSource().sendSuccess(() -> Component.literal("Scarcity Engine: " + types.size() + " loot types, "
                + ledger.total() + " items on the ground, " + SpawnPoints.get(level).size() + " spawn points "
                + SpawnPoints.get(level).countsByUsage() + "; last tick: " + r), false);
        ScarcityEngine.Budget b = ScarcityEvents.budgetFromConfig();
        types.forEach((id, t) -> c.getSource().sendSuccess(() -> Component.literal("  " + id + ": "
                + ledger.count(id) + "/" + b.scaled(t.nominal()) + " (min " + b.scaled(t.min()) + ")"), false));
        return types.size();
    }

    private static int wipe(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getServer().overworld();
        LootLedger ledger = LootLedger.get(level);
        ScarcityEvents.LevelWorld world = new ScarcityEvents.LevelWorld(level);
        for (LootLedger.Entry e : List.copyOf(ledger.entries())) {
            world.discard(e.entity(), e.pos());
        }
        int n = ledger.total();
        ledger.clear();
        c.getSource().sendSuccess(() -> Component.literal("Removed " + n + " loot items."), true);
        return n;
    }

    private static int addPoint(CommandContext<CommandSourceStack> c) {
        List<String> usage = Arrays.stream(StringArgumentType.getString(c, "usage").split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        boolean added = SpawnPoints.get(c.getSource().getLevel()).add(pos, usage);
        c.getSource().sendSuccess(() -> Component.literal(added ? "Spawn point added at " + pos.toShortString() + " " + usage
                : "There is already a spawn point here."), false);
        return added ? 1 : 0;
    }

    private static int removePoints(CommandContext<CommandSourceStack> c, int radius) {
        int n = SpawnPoints.get(c.getSource().getLevel()).removeNear(BlockPos.containing(c.getSource().getPosition()), radius);
        c.getSource().sendSuccess(() -> Component.literal("Removed " + n + " spawn points."), false);
        return n;
    }

    private static int countPoints(CommandContext<CommandSourceStack> c) {
        SpawnPoints p = SpawnPoints.get(c.getSource().getLevel());
        c.getSource().sendSuccess(() -> Component.literal(p.size() + " spawn points " + p.countsByUsage()), false);
        return p.size();
    }

    // ------------------------------------------------------------ starter kit

    /** Gives a random starter kit (if any are defined and the feature is on). */
    public static void giveStarterKit(ServerPlayer player) {
        var kits = ScarcityData.starterKits();
        if (!WastelineConfig.STARTER_KIT.get() || kits.isEmpty()) {
            return;
        }
        Inventory inv = player.getInventory();
        for (var s : kits.get(player.getRandom().nextInt(kits.size())).items()) {
            ItemStack copy = s.create();
            if (!inv.add(copy)) {
                player.drop(copy, false);
            }
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player
                && !player.isCreative() && !player.isSpectator()) {
            giveStarterKit(player);
        }
    }

    /** First login of a brand-new survivor (body never initialised). Runs before the body ticks. */
    @SubscribeEvent
    static void onFirstLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isCreative()
                && !player.isSpectator() && !player.getData(WastelineAttachments.BODY).isInitialized()) {
            giveStarterKit(player);
        }
    }
}
