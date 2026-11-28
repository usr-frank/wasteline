import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.imageio.ImageIO;

/**
 * Generates Phase 7 base-building assets: block models (posts + planks per build stage),
 * blockstates, item models, and placeholder block/item textures.
 * Run from the repo root:  java tools/textures/MakeBaseAssets.java
 */
public class MakeBaseAssets {
    static final String A = "src/main/resources/assets/wasteline/";

    public static void main(String[] args) throws Exception {
        for (String d : List.of("blockstates", "models/block", "models/item", "items", "textures/block", "textures/item")) {
            new File(A + d).mkdirs();
        }
        // ---- block models
        String posts = box(0, 0, 6, 2, 16, 10, "post") + ",\n" + box(14, 0, 6, 16, 16, 10, "post");
        for (String kind : List.of("fence", "gate")) {
            for (int stage = 0; stage <= 3; stage++) {
                String elements = posts;
                if (stage > 0) {
                    int top = stage == 1 ? 8 : stage == 2 ? 12 : 16;
                    elements += ",\n" + box(2, 0, 7, 14, top, 9, "planks");
                    if (kind.equals("gate") && stage == 3) {
                        elements += ",\n" + box(7, 6, 6.5, 9, 9, 9.5, "post"); // latch
                    }
                }
                model(kind + "_stage" + stage, "planks", "post", elements);
            }
        }
        model("gate_open", "planks", "post", posts + ",\n" + box(14, 0, 9, 16, 16, 16, "planks"));
        model("flagpole", "pole", "pole", box(7, 0, 7, 9, 16, 9, "pole"));
        model("flagpole_raised", "flag", "pole", box(7, 0, 7, 9, 16, 9, "pole") + ",\n" + box(9, 9, 7.5, 16, 15, 8.5, "planks"));

        // ---- blockstates
        List<String> fence = new ArrayList<>(), gate = new ArrayList<>();
        for (String facing : List.of("north", "south", "east", "west")) {
            int y = facing.equals("east") || facing.equals("west") ? 90 : 0;
            for (int stage = 0; stage <= 3; stage++) {
                fence.add(variant("facing=" + facing + ",stage=" + stage, "fence_stage" + stage, y));
                for (boolean open : new boolean[] {false, true}) {
                    String m = open && stage == 3 ? "gate_open" : "gate_stage" + stage;
                    gate.add(variant("facing=" + facing + ",open=" + open + ",stage=" + stage, m, y));
                }
            }
        }
        write("blockstates/fence.json", "{\n  \"variants\": {\n" + String.join(",\n", fence) + "\n  }\n}\n");
        write("blockstates/gate.json", "{\n  \"variants\": {\n" + String.join(",\n", gate) + "\n  }\n}\n");
        write("blockstates/flagpole.json", "{\n  \"variants\": {\n" + variant("raised=false", "flagpole", 0) + ",\n"
                + variant("raised=true", "flagpole_raised", 0) + "\n  }\n}\n");

        // ---- items: kits show their block, tools get icons
        itemModel("fence_kit", "wasteline:block/fence_stage3");
        itemModel("gate_kit", "wasteline:block/gate_stage3");
        itemModel("flagpole_kit", "wasteline:block/flagpole_raised");
        for (String n : List.of("hammer", "nails", "flag", "combination_lock", "code_lock", "sledgehammer", "hacksaw")) {
            write("models/item/" + n + ".json", "{\n  \"parent\": \"minecraft:item/handheld\",\n  \"textures\": {\n    \"layer0\": \"wasteline:item/" + n + "\"\n  }\n}\n");
            write("items/" + n + ".json", "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"wasteline:item/" + n + "\"\n  }\n}\n");
        }

        // ---- textures
        Random r = new Random(11);
        tex("block/fence_planks", r, 0x8A6A44, (img) -> {
            for (int y = 3; y < 16; y += 4) for (int x = 0; x < 16; x++) img.setRGB(x, y, 0xFF5E4630);
            for (int y = 1; y < 16; y += 4) { img.setRGB(2, y, 0xFF9A9EA2); img.setRGB(13, y, 0xFF9A9EA2); }
        });
        tex("block/fence_post", r, 0x5E4630, img -> { for (int y = 0; y < 16; y++) img.setRGB(7, y, 0xFF4A3622); });
        tex("block/flagpole", r, 0x9AA0A6, img -> { });
        tex("block/flag", r, 0x3E6A48, img -> { for (int x = 0; x < 16; x++) for (int y = 6; y < 10; y++) img.setRGB(x, y, 0xFFE8E2D0); });
        icon("hammer", new String[] {
                "................", "...######.......", "...#SSSS#.......", "...#SSSS###.....", "...######.......",
                ".......#B#......", ".......#B#......", ".......#B#......", ".......#B#......", ".......#B#......",
                ".......#B#......", ".......#B#......", ".......#B#......", ".......###......", "................", "................"});
        icon("sledgehammer", new String[] {
                "................", "..##########....", "..#SSSSSSSS#....", "..#SSSSSSSS#....", "..##########....",
                "......#B#.......", "......#B#.......", "......#B#.......", "......#B#.......", "......#B#.......",
                "......#B#.......", "......#B#.......", "......#B#.......", "......#B#.......", "......###.......", "................"});
        icon("hacksaw", new String[] {
                "................", "................", ".############...", ".#BB#.......#...", ".#BB#.......#...",
                ".#BB#.......#...", ".####.......#...", "....#SSSSSSS#...", "....#S.S.S.S#...", "....#########...",
                "................", "................", "................", "................", "................", "................"});
        icon("nails", new String[] {
                "................", "................", "..##..##..##....", "..SS..SS..SS....", "...S...S...S....",
                "...S...S...S....", "...S...S...S....", "...S...S...S....", "...S...S...S....", "................",
                ".##..##..##.....", ".SS..SS..SS.....", "..S...S...S.....", "..S...S...S.....", "..S...S...S.....", "................"});
        icon("flag", new String[] {
                "................", ".#..............", ".#GGGGGGGGGG....", ".#GGGGGGGGGG....", ".#GGGGGGGGGG....",
                ".#WWWWWWWWWW....", ".#WWWWWWWWWW....", ".#GGGGGGGGGG....", ".#GGGGGGGGGG....", ".#..............",
                ".#..............", ".#..............", ".#..............", ".#..............", ".#..............", "................"});
        icon("combination_lock", new String[] {
                "................", ".....####.......", "....#....#......", "....#....#......", "...########.....",
                "...#SSSSSS#.....", "...#S#S#S##.....", "...#SSSSSS#.....", "...#S#S#S##.....", "...#SSSSSS#.....",
                "...########.....", "................", "................", "................", "................", "................"});
        icon("code_lock", new String[] {
                "................", "................", "..##########....", "..#KKKKKKKK#....", "..#KGGGGGGK#....",
                "..#KKKKKKKK#....", "..#KSKSKSKK#....", "..#KKKKKKKK#....", "..#KSKSKSKK#....", "..#KKKKKKKK#....",
                "..#KSKSKSKK#....", "..##########....", "................", "................", "................", "................"});
        System.out.println("base assets written");
    }

    static String face(String tex) {
        return "\"texture\": \"#" + tex + "\"";
    }

    static String box(double x0, double y0, double z0, double x1, double y1, double z1, String tex) {
        StringBuilder f = new StringBuilder();
        for (String side : List.of("north", "south", "east", "west", "up", "down")) {
            if (f.length() > 0) f.append(", ");
            f.append("\"").append(side).append("\": { ").append(face(tex)).append(" }");
        }
        return "    { \"from\": [" + n(x0) + ", " + n(y0) + ", " + n(z0) + "], \"to\": [" + n(x1) + ", " + n(y1) + ", " + n(z1)
                + "], \"faces\": { " + f + " } }";
    }

    static String n(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }

    static void model(String name, String planksTex, String postTex, String elements) throws Exception {
        String planks = planksTex.equals("flag") ? "wasteline:block/flag" : planksTex.equals("pole") ? "wasteline:block/flagpole" : "wasteline:block/fence_planks";
        String post = postTex.equals("pole") ? "wasteline:block/flagpole" : "wasteline:block/fence_post";
        String json = "{\n  \"textures\": {\n    \"particle\": \"" + post + "\",\n    \"planks\": \"" + planks + "\",\n    \"post\": \""
                + post + "\",\n    \"pole\": \"wasteline:block/flagpole\"\n  },\n  \"elements\": [\n" + elements + "\n  ]\n}\n";
        write("models/block/" + name + ".json", json);
    }

    static String variant(String key, String model, int y) {
        return "    \"" + key + "\": { \"model\": \"wasteline:block/" + model + "\"" + (y != 0 ? ", \"y\": " + y : "") + " }";
    }

    static void itemModel(String item, String model) throws Exception {
        write("items/" + item + ".json", "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"" + model + "\"\n  }\n}\n");
    }

    static void write(String path, String content) throws Exception {
        Files.writeString(Path.of(A + path), content);
    }

    interface Paint { void apply(BufferedImage img); }

    static void tex(String name, Random r, int rgb, Paint extra) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int n = r.nextInt(17) - 8;
            int red = Math.clamp(((rgb >> 16) & 0xFF) + n, 0, 255), g = Math.clamp(((rgb >> 8) & 0xFF) + n, 0, 255), b = Math.clamp((rgb & 0xFF) + n, 0, 255);
            img.setRGB(x, y, 0xFF000000 | (red << 16) | (g << 8) | b);
        }
        extra.apply(img);
        ImageIO.write(img, "png", new File(A + "textures/" + name + ".png"));
    }

    static void icon(String name, String[] rows) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int c = switch (rows[y].charAt(x)) {
                case '#' -> 0xFF3E3E3A; case 'S' -> 0xFF9AA0A6; case 'B' -> 0xFF7E5C34; case 'K' -> 0xFF2E3034;
                case 'G' -> 0xFF3E6A48; case 'W' -> 0xFFE8E2D0; default -> 0;
            };
            if (c != 0) img.setRGB(x, y, c);
        }
        ImageIO.write(img, "png", new File(A + "textures/item/" + name + ".png"));
    }
}
