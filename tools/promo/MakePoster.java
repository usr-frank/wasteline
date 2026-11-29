import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

/**
 * Builds the promo poster (docs/promo/wasteline-poster.png) from the in-game screenshots in
 * docs/promo/screens/. Run from the repo root:  java tools/promo/MakePoster.java
 */
public class MakePoster {
    static final int W = 1200, H = 1800;
    static final Color INK = new Color(0xEDE8DC), DIM = new Color(0xA9A79E), RUST = new Color(0xC2652F), BG1 = new Color(0x111417),
            BG2 = new Color(0x1C2419);
    static final String SCREENS = "docs/promo/screens/";

    public static void main(String[] args) throws Exception {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setPaint(new GradientPaint(0, 0, BG1, 0, H, BG2));
        g.fillRect(0, 0, W, H);

        // Title block.
        g.setColor(RUST);
        g.fillRect(80, 92, 90, 8);
        g.setColor(DIM);
        g.setFont(new Font("SansSerif", Font.BOLD, 26));
        spaced(g, "A HARDCORE SURVIVAL MOD FOR MINECRAFT JAVA", 80, 150, 3);
        g.setColor(INK);
        g.setFont(new Font("SansSerif", Font.BOLD, 150));
        spaced(g, "WASTELINE", 72, 300, 6);
        g.setColor(DIM);
        g.setFont(new Font("Serif", Font.ITALIC, 40));
        g.drawString("Wash up on the coast. Survive what's left.", 80, 370);

        // Hero shot and three smaller ones.
        photo(g, SCREENS + "military-zone.png", 80, 420, 1040, 500, "A walled military zone, deep inland");
        photo(g, SCREENS + "city-street.png", 80, 950, 333, 230, "The city at spawn");
        photo(g, SCREENS + "town-car.png", 433, 950, 334, 230, "Wrecks to repair");
        photo(g, SCREENS + "city-skyline.png", 787, 950, 333, 230, "A coast to explore");

        // Features in two columns.
        String[] left = {"Permadeath: start over on the beach", "Blood, shock, wounds and disease",
                "Cold, wet, hungry and thirsty", "Scarce loot that slowly restocks", "Infected that see and hear you"};
        String[] right = {"Cars to find, fix and fuel", "Bases with code locks and raids", "Gas zones, crashes and convoys",
                "Radios through voice chat", "A coast world with cities and roads"};
        g.setFont(new Font("SansSerif", Font.PLAIN, 28));
        for (int i = 0; i < left.length; i++) {
            bullet(g, left[i], 80, 1270 + i * 56);
            bullet(g, right[i], 630, 1270 + i * 56);
        }

        // Footer.
        g.setColor(new Color(255, 255, 255, 30));
        g.fillRect(80, 1580, 1040, 2);
        g.setColor(INK);
        g.setFont(new Font("SansSerif", Font.BOLD, 30));
        g.drawString("Free and open source (MIT)  ·  Minecraft Java 26.1.2  ·  NeoForge", 80, 1640);
        g.setColor(RUST);
        g.setFont(new Font("SansSerif", Font.BOLD, 30));
        g.drawString("github.com/usr-frank/wasteline", 80, 1690);
        g.setColor(DIM);
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        g.drawString("Unofficial fan project. Not affiliated with Mojang Studios or Bohemia Interactive. Screenshots are in-game captures.", 80, 1745);
        g.dispose();
        new File("docs/promo").mkdirs();
        ImageIO.write(img, "png", new File("docs/promo/wasteline-poster.png"));
        System.out.println("wrote docs/promo/wasteline-poster.png");
    }

    /** Draws text with extra letter spacing. */
    static void spaced(Graphics2D g, String s, int x, int y, int gap) {
        FontMetrics fm = g.getFontMetrics();
        for (char c : s.toCharArray()) {
            g.drawString(String.valueOf(c), x, y);
            x += fm.charWidth(c) + gap;
        }
    }

    static void bullet(Graphics2D g, String s, int x, int y) {
        g.setColor(RUST);
        g.fillRect(x, y - 14, 12, 12);
        g.setColor(INK);
        g.drawString(s, x + 26, y);
    }

    /** A screenshot cropped to fill the frame, with rounded corners, a border and a caption. */
    static void photo(Graphics2D g, String path, int x, int y, int w, int h, String caption) throws Exception {
        BufferedImage src = ImageIO.read(new File(path));
        double scale = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
        int sw = (int) (w / scale), sh = (int) (h / scale);
        int sx = (src.getWidth() - sw) / 2, sy = (src.getHeight() - sh) / 2;
        Shape clip = new RoundRectangle2D.Double(x, y, w, h, 18, 18);
        Shape old = g.getClip();
        g.setClip(clip);
        g.drawImage(src, x, y, x + w, y + h, sx, sy, sx + sw, sy + sh, null);
        g.setPaint(new GradientPaint(0, y + h - 70, new Color(0, 0, 0, 0), 0, y + h, new Color(0, 0, 0, 170)));
        g.fillRect(x, y + h - 70, w, 70);
        g.setClip(old);
        g.setColor(new Color(255, 255, 255, 60));
        g.setStroke(new BasicStroke(2f));
        g.draw(clip);
        g.setColor(INK);
        g.setFont(new Font("SansSerif", Font.BOLD, w > 600 ? 26 : 20));
        g.drawString(caption, x + 18, y + h - 18);
    }
}
