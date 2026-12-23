import uy.santipdr.siege.client.SiegeGuideData;
import uy.santipdr.siege.client.SiegeGuideSupplemental;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** SIEGE 5.74: Third Justice is represented by its two original photographs only. */
public final class GuideMediaRegressionTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static BufferedImage decode(Path path) throws Exception {
        BufferedImage image = ImageIO.read(path.toFile());
        check(image != null, "Unreadable photograph: " + path);
        return image;
    }

    public static void main(String[] args) throws Exception {
        List<SiegeGuideData.Entry> items = SiegeGuideSupplemental.entries(
                SiegeGuideData.Category.ITEMS, "", true);
        var third = items.stream().filter(entry -> entry.id().equals("third-justice"))
                .findFirst().orElseThrow(() -> new AssertionError("Third Justice missing from library"));
        check(third.images().size() == 2, "Third Justice must contain exactly two original photographs");
        check(third.images().get(0).file().equals("third_justice_tooltip.png"), "First photograph order changed");
        check(third.images().get(1).file().equals("third_justice_field.png"), "Second photograph order changed");

        Path guide = Path.of("src/main/resources/assets/siege/textures/gui/guide");
        int[][] expected = {{762, 207}, {1024, 579}};
        for (int i = 0; i < third.images().size(); i++) {
            var art = third.images().get(i);
            check(art.width() == expected[i][0] && art.height() == expected[i][1],
                    "Original photograph aspect/dimensions changed: " + art.file());
            BufferedImage image = decode(guide.resolve(art.file()));
            check(image.getWidth() == art.width() && image.getHeight() == art.height(),
                    "Declared dimensions do not match " + art.file());
            Set<Integer> colours = new HashSet<>();
            for (int y = 0; y < image.getHeight(); y += Math.max(1, image.getHeight() / 64))
                for (int x = 0; x < image.getWidth(); x += Math.max(1, image.getWidth() / 64))
                    colours.add(image.getRGB(x, y) & 0x00ffffff);
            check(colours.size() >= 64, "Photograph lost full-colour detail: " + art.file());
        }
        check(!third.bodyEs().toLowerCase().contains("video")
                        && !third.bodyEs().toLowerCase().contains("fotograma")
                        && !third.bodyEs().toLowerCase().contains("reel"),
                "Obsolete playback references remain in the Third Justice article");
        System.out.println("Third Justice: exactly two full-colour photographs with original proportions");
    }
}
