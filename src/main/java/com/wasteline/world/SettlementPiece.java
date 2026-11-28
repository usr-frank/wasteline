package com.wasteline.world;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.registry.WastelineWorldgen;
import com.wasteline.vehicle.Car;
import com.wasteline.vehicle.CarRules;
import com.wasteline.world.SettlementLayout.Part;
import com.wasteline.world.SettlementLayout.Plan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One building, street, sign or wall segment of a settlement. Drawn in local coordinates with the door
 * side at z = 0; the piece's orientation turns it to face the street. Loot comes from the furniture: chests,
 * barrels, beds, droppers (police), targets (military) and the rest are Scarcity Engine loot points.
 * Everything random here is derived from the piece's position, so a building looks the same in every chunk.
 */
public class SettlementPiece extends StructurePiece {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private final Part part;
    private final String label;

    public SettlementPiece(Plan plan) {
        super(WastelineWorldgen.SETTLEMENT_PIECE.get(), 0, plan.box());
        this.part = plan.part();
        this.label = plan.label();
        setOrientation(plan.facing());
    }

    public SettlementPiece(CompoundTag tag) {
        super(WastelineWorldgen.SETTLEMENT_PIECE.get(), tag);
        this.part = Part.valueOf(tag.getStringOr("Part", "HOUSE"));
        this.label = tag.getStringOr("Label", "");
    }

    public Part part() {
        return part;
    }

    /** A sign's text (lines split by "|"), or empty. */
    public String label() {
        return label;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Part", part.name());
        if (!label.isEmpty()) {
            tag.putString("Label", label);
        }
    }

    /** Deterministic per-position noise in [0, 1). */
    private float noise(int x, int y, int z) {
        long h = BlockPos.asLong(boundingBox.minX() + x * 31, boundingBox.minY() + y * 17, boundingBox.minZ() + z * 13);
        h = h * 0x9E3779B97F4A7C15L + part.ordinal();
        h ^= h >>> 29;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        switch (part) {
            case ROAD -> road(level, chunkBB);
            case STREET -> street(level, chunkBB);
            case WALL -> wall(level, chunkBB);
            case TENT -> tent(level, chunkBB);
            case TOWER -> tower(level, chunkBB);
            case CAR -> car(level, chunkBB);
            case SIGN -> sign(level, chunkBB);
            default -> building(level, chunkBB);
        }
    }

    // ------------------------------------------------------------ roads, streets, signs and walls

    /** A gravel lane (hamlets, military zones). */
    private void road(WorldGenLevel level, BoundingBox bb) {
        for (int x = 0; x < part.width; x++) {
            for (int z = 0; z < part.depth; z++) {
                float n = noise(x, 0, z);
                BlockState s = n < 0.12f ? Blocks.COBBLESTONE.defaultBlockState()
                        : n < 0.22f ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                placeBlock(level, s, x, 0, z, bb);
                fillColumnDown(level, Blocks.DIRT.defaultBlockState(), x, -1, z, bb);
            }
        }
        generateAirBox(level, bb, 0, 1, 0, part.width - 1, part.height - 1, part.depth - 1);
    }

    /**
     * A paved street (towns, cities and the roads between them): cracked asphalt three blocks wide with a
     * dashed yellow centre line, between two raised sidewalks. Local z runs across the street.
     */
    private void street(WorldGenLevel level, BoundingBox bb) {
        BlockState curb = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState walk = Blocks.SMOOTH_STONE_SLAB.defaultBlockState(); // bottom half: a step up from the asphalt
        generateAirBox(level, bb, 0, 1, 0, part.width - 1, part.height - 1, part.depth - 1);
        for (int x = 0; x < part.width; x++) {
            for (int z = 0; z < part.depth; z++) {
                BlockState s;
                if (z == 0 || z == part.depth - 1) {
                    s = curb;
                    placeBlock(level, walk, x, 1, z, bb);
                } else if (z == part.depth / 2 && x % 4 < 2) {
                    s = Blocks.YELLOW_CONCRETE.defaultBlockState();
                } else {
                    float n = noise(x, 0, z);
                    s = n < 0.07f ? Blocks.COBBLESTONE.defaultBlockState()
                            : n < 0.13f ? Blocks.ANDESITE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState();
                }
                placeBlock(level, s, x, 0, z, bb);
                fillColumnDown(level, Blocks.STONE.defaultBlockState(), x, -1, z, bb);
            }
        }
    }

    /** A sign post with the settlement's name (or a warning). Text lines come from the label, split by "|". */
    private void sign(WorldGenLevel level, BoundingBox bb) {
        fillColumnDown(level, Blocks.COBBLESTONE.defaultBlockState(), 0, 0, 0, bb);
        placeBlock(level, Blocks.SPRUCE_FENCE.defaultBlockState(), 0, 1, 0, bb);
        placeBlock(level, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), 0, 2, 0, bb);
        BlockPos pos = getWorldPos(0, 2, 0);
        if (bb.isInside(pos) && level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText().setColor(DyeColor.BLACK);
            String[] lines = label.split("\\|");
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                text = text.setMessage(i, Component.literal(lines[i]));
            }
            // During world generation the sign has no level yet, so setText() (which sends a block update) would
            // crash: load the text as saved data instead.
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            SignText.DIRECT_CODEC.encodeStart(ops, text).ifSuccess(t -> {
                tag.put("front_text", t);
                tag.put("back_text", t);
            });
            sign.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
        }
    }

    private void wall(WorldGenLevel level, BoundingBox bb) {
        BlockState concrete = Blocks.GRAY_CONCRETE.defaultBlockState();
        for (int x = 0; x < part.width; x++) {
            fillColumnDown(level, concrete, x, 0, 0, bb);
            placeBlock(level, concrete, x, 1, 0, bb);
            placeBlock(level, concrete, x, 2, 0, bb);
            placeBlock(level, Blocks.IRON_BARS.defaultBlockState(), x, 3, 0, bb);
        }
    }

    // ------------------------------------------------------------ buildings

    private void building(WorldGenLevel level, BoundingBox bb) {
        int w = part.width, h = part.height, d = part.depth;
        BlockState wall, floor, roof;
        switch (part) {
            case CLINIC -> { wall = Blocks.WHITE_CONCRETE.defaultBlockState(); floor = Blocks.SMOOTH_STONE.defaultBlockState(); roof = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(); }
            case POLICE -> { wall = Blocks.BLUE_TERRACOTTA.defaultBlockState(); floor = Blocks.POLISHED_ANDESITE.defaultBlockState(); roof = Blocks.GRAY_CONCRETE.defaultBlockState(); }
            case SHOP -> { wall = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(); floor = Blocks.SMOOTH_STONE.defaultBlockState(); roof = Blocks.GRAY_CONCRETE.defaultBlockState(); }
            case SUPERMARKET -> { wall = Blocks.WHITE_CONCRETE.defaultBlockState(); floor = Blocks.WHITE_TERRACOTTA.defaultBlockState(); roof = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(); }
            case BARN -> { wall = Blocks.SPRUCE_PLANKS.defaultBlockState(); floor = Blocks.COARSE_DIRT.defaultBlockState(); roof = Blocks.DARK_OAK_PLANKS.defaultBlockState(); }
            case WORKSHOP -> { wall = Blocks.COBBLESTONE.defaultBlockState(); floor = Blocks.STONE.defaultBlockState(); roof = Blocks.GRAY_CONCRETE.defaultBlockState(); }
            case BARRACKS -> { wall = Blocks.STONE_BRICKS.defaultBlockState(); floor = Blocks.POLISHED_ANDESITE.defaultBlockState(); roof = Blocks.GREEN_CONCRETE.defaultBlockState(); }
            case SHED -> { wall = Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState(); floor = Blocks.COARSE_DIRT.defaultBlockState(); roof = Blocks.SPRUCE_PLANKS.defaultBlockState(); }
            case APARTMENT -> {
                float n = noise(0, 0, 0);
                wall = n < 0.5f ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
                floor = Blocks.POLISHED_ANDESITE.defaultBlockState();
                roof = Blocks.GRAY_CONCRETE.defaultBlockState();
            }
            default -> { // houses and townhouses
                float n = noise(0, 0, 0);
                wall = n < 0.4f ? Blocks.BRICKS.defaultBlockState() : n < 0.7f ? Blocks.WHITE_TERRACOTTA.defaultBlockState()
                        : Blocks.SPRUCE_PLANKS.defaultBlockState();
                floor = Blocks.OAK_PLANKS.defaultBlockState();
                roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
            }
        }
        // Shell: hollow walls, floor, flat roof, and a foundation down to the ground.
        generateBox(level, bb, 0, 0, 0, w - 1, h - 1, d - 1, wall, AIR, false);
        generateBox(level, bb, 1, 0, 1, w - 2, 0, d - 2, floor, floor, false);
        generateBox(level, bb, 0, h - 1, 0, w - 1, h - 1, d - 1, roof, roof, false);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                fillColumnDown(level, Blocks.COBBLESTONE.defaultBlockState(), x, -1, z, bb);
            }
        }
        // Upper floors: a slab of floor every STOREY blocks, reached by a ladder in the front-left corner.
        int storey = SettlementLayout.STOREY;
        for (int k = 1; k < part.floors; k++) {
            generateBox(level, bb, 1, k * storey, 1, w - 2, k * storey, d - 2, floor, floor, false);
        }
        if (part.floors > 1) {
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
            for (int y = 1; y <= (part.floors - 1) * storey; y++) {
                placeBlock(level, ladder, 1, y, 1, bb);
            }
        }
        // Windows on every floor (a third of them broken) and the door.
        int door = w / 2;
        for (int k = 0; k < part.floors; k++) {
            int y = k * storey + 2;
            for (int x = 2; x < w - 2; x += 3) {
                if (!(k == 0 && Math.abs(x - door) <= 1)) window(level, bb, x, y, 0);
                window(level, bb, x, y, d - 1);
            }
            for (int z = 2; z < d - 2; z += 3) {
                window(level, bb, 0, y, z);
                window(level, bb, w - 1, y, z);
            }
        }
        if (part == Part.SUPERMARKET) { // a glass shop front
            for (int x = 1; x < w - 1; x++) {
                for (int y = 1; y <= 3; y++) {
                    if (x != door) window(level, bb, x, y, 0);
                }
            }
        }
        if (part == Part.BARN) {
            generateAirBox(level, bb, door - 1, 1, 0, door + 1, 3, 0);
        } else {
            BlockState lower = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
            placeBlock(level, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), door, 1, 0, bb);
            placeBlock(level, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), door, 2, 0, bb);
        }
        for (int k = 0; k < part.floors; k++) {
            furnish(level, bb, w, d, k * storey, k);
        }
    }

    private void window(WorldGenLevel level, BoundingBox bb, int x, int y, int z) {
        placeBlock(level, noise(x, y, z) < 0.33f ? AIR : Blocks.GLASS.defaultBlockState(), x, y, z, bb);
    }

    /**
     * Furniture for the floor whose slab is at {@code yb} (floor number {@code k}), mostly along the back wall
     * (z = d - 2); much of it doubles as loot points.
     */
    private void furnish(WorldGenLevel level, BoundingBox bb, int w, int d, int yb, int k) {
        int back = d - 2, y = yb + 1;
        switch (part) {
            case HOUSE -> {
                bed(level, bb, 1, y, back);
                placeBlock(level, chest(), w - 2, y, back, bb);
                placeBlock(level, Blocks.CRAFTING_TABLE.defaultBlockState(), w - 3, y, back, bb);
            }
            case TOWNHOUSE -> {
                if (k == 0) { // kitchen and living room
                    placeBlock(level, Blocks.BARREL.defaultBlockState(), w - 2, y, back, bb);
                    placeBlock(level, Blocks.CRAFTING_TABLE.defaultBlockState(), w - 3, y, back, bb);
                    placeBlock(level, chest(), 3, y, back, bb);
                } else { // bedrooms
                    bed(level, bb, w - 2, y, back);
                    bed(level, bb, w - 4, y, back);
                    placeBlock(level, chest(), 3, y, back, bb);
                }
            }
            case APARTMENT -> { // two flats per floor
                bed(level, bb, 3, y, back);
                placeBlock(level, chest(), 4, y, back, bb);
                bed(level, bb, w - 3, y, back);
                placeBlock(level, Blocks.BARREL.defaultBlockState(), w - 4, y, back, bb);
                placeBlock(level, Blocks.CRAFTING_TABLE.defaultBlockState(), w - 2, y, 2, bb);
            }
            case SUPERMARKET -> { // shelves: rows of barrels
                for (int z = 3; z <= d - 3; z += 3) {
                    for (int x = 2; x <= w - 3; x += 2) {
                        if (Math.abs(x - w / 2) > 1) {
                            placeBlock(level, Blocks.BARREL.defaultBlockState(), x, y, z, bb);
                        }
                    }
                }
                placeBlock(level, Blocks.LECTERN.defaultBlockState(), 2, y, 1, bb); // the till
            }
            case SHOP -> {
                for (int x = 2; x < w - 1; x += 3) {
                    placeBlock(level, Blocks.BARREL.defaultBlockState(), x, y, back, bb);
                }
                placeBlock(level, Blocks.LECTERN.defaultBlockState(), w / 2, y, 2, bb);
            }
            case CLINIC -> {
                bed(level, bb, 1, y, back);
                bed(level, bb, 3, y, back);
                placeBlock(level, Blocks.BREWING_STAND.defaultBlockState(), w - 3, y, back, bb);
                placeBlock(level, Blocks.CAULDRON.defaultBlockState(), w - 2, y, back, bb);
                placeBlock(level, Blocks.CAULDRON.defaultBlockState(), w - 2, y, 1, bb);
            }
            case POLICE -> {
                placeBlock(level, Blocks.DROPPER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.UP), 2, y, back, bb);
                placeBlock(level, Blocks.DROPPER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.UP), w - 3, y, back, bb);
                placeBlock(level, Blocks.LECTERN.defaultBlockState(), w / 2, y, 2, bb);
                generateBox(level, bb, 1, y, back - 2, 4, y + 2, back - 2, Blocks.IRON_BARS.defaultBlockState(),
                        Blocks.IRON_BARS.defaultBlockState(), false); // a holding cell
            }
            case BARN -> {
                placeBlock(level, Blocks.HAY_BLOCK.defaultBlockState(), 1, y, back, bb);
                placeBlock(level, Blocks.HAY_BLOCK.defaultBlockState(), 2, y, back, bb);
                placeBlock(level, Blocks.HAY_BLOCK.defaultBlockState(), 1, y + 1, back, bb);
                placeBlock(level, Blocks.COMPOSTER.defaultBlockState(), w - 2, y, back, bb);
            }
            case WORKSHOP -> {
                placeBlock(level, Blocks.ANVIL.defaultBlockState(), 1, y, back, bb);
                placeBlock(level, Blocks.SMITHING_TABLE.defaultBlockState(), 3, y, back, bb);
                placeBlock(level, Blocks.GRINDSTONE.defaultBlockState(), 5, y, back, bb);
                placeBlock(level, Blocks.BLAST_FURNACE.defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), w - 2, y, back, bb);
            }
            case BARRACKS -> {
                for (int x = 1; x < w - 2; x += 3) {
                    bed(level, bb, x, y, back);
                }
                placeBlock(level, Blocks.TARGET.defaultBlockState(), 1, y, 1, bb);
                placeBlock(level, Blocks.TARGET.defaultBlockState(), w - 2, y, 1, bb);
                placeBlock(level, chest(), w - 2, y, back, bb);
            }
            case SHED -> {
                placeBlock(level, chest(), 1, y, back, bb);
                placeBlock(level, Blocks.GRINDSTONE.defaultBlockState(), w - 2, y, back, bb);
            }
            default -> {
            }
        }
    }

    private static BlockState chest() {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
    }

    /** A bed against the back wall, head at z = back. */
    private void bed(WorldGenLevel level, BoundingBox bb, int x, int y, int back) {
        BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), x, y, back - 1, bb);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), x, y, back, bb);
    }

    // ------------------------------------------------------------ military pieces

    private void tent(WorldGenLevel level, BoundingBox bb) {
        int w = part.width, d = part.depth;
        BlockState cloth = Blocks.GREEN_WOOL.defaultBlockState();
        generateBox(level, bb, 0, 0, 0, w - 1, 3, d - 1, cloth, AIR, false);
        generateBox(level, bb, 1, 0, 1, w - 2, 0, d - 2, Blocks.COARSE_DIRT.defaultBlockState(),
                Blocks.COARSE_DIRT.defaultBlockState(), false);
        generateAirBox(level, bb, 1, 1, 0, w - 2, 2, 0); // open front
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                fillColumnDown(level, Blocks.DIRT.defaultBlockState(), x, -1, z, bb);
            }
        }
        bed(level, bb, 1, 1, d - 2);
        placeBlock(level, Blocks.TARGET.defaultBlockState(), w - 2, 1, d - 2, bb);
    }

    private void tower(WorldGenLevel level, BoundingBox bb) {
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
        generateBox(level, bb, 0, 0, 0, 4, 8, 4, brick, AIR, false);
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                fillColumnDown(level, brick, x, -1, z, bb);
            }
        }
        generateAirBox(level, bb, 2, 1, 0, 2, 2, 0); // doorway
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = 1; y <= 8; y++) {
            placeBlock(level, ladder, 2, y, 3, bb);
        }
        // Lookout: corner posts, a roof, and a target as the loot point.
        for (int[] c : new int[][] {{0, 0}, {4, 0}, {0, 4}, {4, 4}}) {
            placeBlock(level, Blocks.SPRUCE_FENCE.defaultBlockState(), c[0], 9, c[1], bb);
        }
        generateBox(level, bb, 0, 10, 0, 4, 10, 4, Blocks.SPRUCE_SLAB.defaultBlockState(), Blocks.SPRUCE_SLAB.defaultBlockState(), false);
        placeBlock(level, Blocks.TARGET.defaultBlockState(), 1, 9, 1, bb);
    }

    // ------------------------------------------------------------ cars

    /**
     * Parks a car (an entity) on the road. Only the chunk holding the car's centre spawns it, so it appears
     * once. Most are wrecks; {@code carDrivableChance} of them run. Both are decided by the piece's position.
     */
    private void car(WorldGenLevel level, BoundingBox bb) {
        BlockPos center = new BlockPos(boundingBox.getCenter().getX(), boundingBox.minY() + 1, boundingBox.getCenter().getZ());
        if (!bb.isInside(center)) {
            return;
        }
        Car car = WastelineEntities.CAR.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (car == null) {
            return;
        }
        boolean alongX = boundingBox.getXSpan() > boundingBox.getZSpan();
        float yaw = (alongX ? -90f : 0f) + (noise(1, 1, 1) < 0.5f ? 180f : 0f) + (noise(2, 2, 2) - 0.5f) * 20f;
        double x = (boundingBox.minX() + boundingBox.maxX() + 1) / 2.0, z = (boundingBox.minZ() + boundingBox.maxZ() + 1) / 2.0;
        car.snapTo(x, center.getY(), z, yaw, 0f);
        boolean drivable = noise(3, 3, 3) < WastelineConfig.CAR_DRIVABLE_CHANCE.get();
        RandomSource parts = RandomSource.create(BlockPos.asLong(center.getX(), center.getY(), center.getZ()));
        car.stock(CarRules.found(drivable, parts));
        level.addFreshEntity(car);
    }

    /** For tests: the block this piece's local position maps to. */
    public BlockPos worldPos(int x, int y, int z) {
        return getWorldPos(x, y, z);
    }

    public static Block markerFor(Part part) {
        return switch (part) {
            case POLICE -> Blocks.DROPPER;
            case BARRACKS, TENT, TOWER -> Blocks.TARGET;
            case CLINIC -> Blocks.BREWING_STAND;
            case BARN -> Blocks.HAY_BLOCK;
            case WORKSHOP -> Blocks.ANVIL;
            case SHOP, SUPERMARKET -> Blocks.BARREL;
            default -> Blocks.CHEST;
        };
    }
}
