import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

import javax.imageio.ImageIO;

/**
 * Generates placeholder entity textures: 64x64 humanoid skins for the six infected
 * (standard humanoid UV layout) and a 128x64 brown bear coat for the polar bear model.
 * Run from the repo root:  java tools/textures/MakeEntityTextures.java
 */
public class MakeEntityTextures {
    static final String OUT = "src/main/resources/assets/wasteline/textures/entity/";

    record Look(String name, int skin, int shirt, int shirtDetail, int pants, int sleeveRows, boolean visor,
                boolean screamer, int helmet) {
    }

    public static void main(String[] args) throws Exception {
        new File(OUT + "infected").mkdirs();
        Look[] looks = {
                new Look("civilian", 0x7A8C6E, 0x8A4A40, 0x6E3A32, 0x3E4E6A, 6, false, false, -1),
                new Look("police", 0x7A8C6E, 0x22304A, 0xC8A030, 0x1C2638, 12, false, false, -1),
                new Look("soldier", 0x76886A, 0x4E5A34, 0x3A4426, 0x4E5A34, 12, false, false, 0x3E4628),
                new Look("armored", 0x76886A, 0x3A3C40, 0x5A5C60, 0x34363A, 12, false, false, 0x2E3034),
                new Look("screamer", 0x9EA592, 0xCFCBBE, 0xA8A498, 0x5A5650, 4, false, true, -1),
                new Look("hazmat", 0xC8B030, 0xC8B030, 0xA89020, 0xC8B030, 12, true, false, 0xC8B030),
        };
        for (Look l : looks) {
            ImageIO.write(humanoid(l), "png", new File(OUT + "infected/" + l.name() + ".png"));
            System.out.println("wrote infected/" + l.name());
        }
        ImageIO.write(bear(), "png", new File(OUT + "brown_bear.png"));
        System.out.println("wrote brown_bear");
        ImageIO.write(car(), "png", new File(OUT + "car.png"));
        System.out.println("wrote car");
    }

    static BufferedImage humanoid(Look l) {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(l.name().hashCode());
        // Head (box 8x8x8 at 0,0) and the rest of each limb box; skin first.
        fill(img, r, 0, 0, 32, 16, l.helmet() >= 0 ? l.helmet() : l.skin());
        if (l.helmet() >= 0 && !l.visor()) {
            fill(img, r, 8, 8, 8, 8, l.skin()); // face visible under a helmet
            fill(img, r, 8, 8, 8, 2, l.helmet());
        }
        fill(img, r, 16, 16, 24, 16, l.shirt());              // body
        fill(img, r, 0, 16, 16, 16, l.pants());               // right leg
        fill(img, r, 16, 48, 16, 16, l.pants());              // left leg
        limb(img, r, 40, 16, l);                              // right arm
        limb(img, r, 32, 48, l);                              // left arm
        // Shirt details (badge, camo, plates, stains).
        for (int i = 0; i < 14; i++) {
            px(img, 20 + r.nextInt(8), 20 + r.nextInt(12), l.shirtDetail());
        }
        // Face.
        int eye = 0xFF5A0E0E;
        if (l.visor()) {
            fill(img, r, 9, 10, 6, 3, 0x2A2A2A);
        } else {
            px(img, 9, 11, eye); px(img, 10, 11, eye); px(img, 13, 11, eye); px(img, 14, 11, eye);
            int mouth = 0xFF2A1A18;
            if (l.screamer()) {
                fill(img, r, 10, 13, 4, 3, 0x1A0E0E);
            } else {
                px(img, 10, 14, mouth); px(img, 11, 14, mouth); px(img, 12, 14, mouth); px(img, 13, 14, mouth);
            }
        }
        // Blood stains.
        for (int i = 0; i < 10; i++) {
            px(img, 16 + r.nextInt(24), 20 + r.nextInt(12), 0xFF5A1612);
        }
        return img;
    }

    /** An arm box at (u,v): sleeve rows from the top in shirt colour, the rest skin. */
    static void limb(BufferedImage img, Random r, int u, int v, Look l) {
        fill(img, r, u, v, 16, 16, l.skin());
        fill(img, r, u, v, 16, 4 + l.sleeveRows(), l.shirt());
    }

    static BufferedImage bear() {
        BufferedImage img = new BufferedImage(128, 64, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(7);
        fill(img, r, 0, 0, 128, 64, 0x5A3E28);
        fill(img, r, 0, 0, 28, 14, 0x4A3220); // head area darker
        fill(img, r, 2, 8, 6, 4, 0x2A1C12);   // snout tip
        return img;
    }

    /** 256x128 for the car model: chassis (28x6x48) at 0,0, cabin (24x14x22) at 0,64, wheel (4x8x8) at 160,0. */
    static BufferedImage car() {
        BufferedImage img = new BufferedImage(256, 128, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(77);
        int paint = 0x5E6B4A, rust = 0x7A4A2A, glass = 0x26323A, tyre = 0x1C1C1C;
        fill(img, r, 0, 0, 152, 54, paint);                   // chassis
        for (int i = 0; i < 70; i++) {                          // rust patches
            fill(img, r, r.nextInt(150), r.nextInt(52), 1 + r.nextInt(3), 1 + r.nextInt(2), rust);
        }
        fill(img, r, 0, 52, 152, 2, 0x2A2A26);                // dark sills along the bottom edge
        fill(img, r, 50, 49, 4, 3, 0xE8E2B0);                 // headlights (front face)
        fill(img, r, 70, 49, 4, 3, 0xE8E2B0);
        fill(img, r, 57, 50, 10, 4, 0x2E2E2E);                // grille
        fill(img, r, 125, 49, 4, 2, 0x8A1E1E);                // tail lights (back face)
        fill(img, r, 145, 49, 4, 2, 0x8A1E1E);
        fill(img, r, 0, 64, 92, 36, paint);                   // cabin
        fill(img, r, 0, 88, 92, 7, glass);                    // windows all round
        fill(img, r, 0, 88, 2, 7, paint);                     // pillars
        fill(img, r, 20, 88, 4, 7, paint);
        fill(img, r, 44, 88, 4, 7, paint);
        fill(img, r, 66, 88, 4, 7, paint);
        fill(img, r, 90, 88, 2, 7, paint);
        fill(img, r, 160, 0, 24, 16, tyre);                   // wheel
        fill(img, r, 161, 10, 6, 4, 0x6A6A66);                // hubs on both sides
        fill(img, r, 173, 10, 6, 4, 0x6A6A66);
        return img;
    }

    static void fill(BufferedImage img, Random r, int x, int y, int w, int h, int rgb) {
        for (int i = x; i < x + w && i < img.getWidth(); i++) {
            for (int j = y; j < y + h && j < img.getHeight(); j++) {
                int n = r.nextInt(17) - 8;
                int red = Math.clamp(((rgb >> 16) & 0xFF) + n, 0, 255);
                int green = Math.clamp(((rgb >> 8) & 0xFF) + n, 0, 255);
                int blue = Math.clamp((rgb & 0xFF) + n, 0, 255);
                img.setRGB(i, j, 0xFF000000 | (red << 16) | (green << 8) | blue);
            }
        }
    }

    static void px(BufferedImage img, int x, int y, int argb) {
        img.setRGB(x, y, argb);
    }
}
