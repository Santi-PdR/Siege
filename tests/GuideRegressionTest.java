import uy.santipdr.siege.client.SiegeGuideData;
import uy.santipdr.siege.client.SiegeGuideLayout;
import java.nio.file.Path;
import java.util.HashSet;
import javax.imageio.ImageIO;

public final class GuideRegressionTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        int layouts = 0;
        for (int w = 320; w <= 1920; w += 7) for (int h = 180; h <= 1080; h += 7) {
            var l = SiegeGuideLayout.of(w, h, SiegeGuideData.Category.values().length + 1);
            check(l.tabWidth() > 0 && l.capacity() > 0, "positive controls");
            check(l.list().right() < l.article().x(), "columns separated");
            check(l.article().right() <= w - 8, "right margin");
            check(l.article().bottom() < l.footerY(), "footer separated");
            check(l.list().y() >= l.searchY() + 22, "search separated");
            check(l.list().y() + (l.capacity() - 1) * 24 + 20 <= l.list().bottom(), "list rows contained");
            check(l.article().y() + Math.min(21, l.article().h() - 20) + 18 <= l.article().bottom() - 2, "spoiler button contained");
            // Ocho pestanas: siete familias de datos y el Manual de Campo.
            int tabCount = SiegeGuideData.Category.values().length + 1;
            for (int i = 0; i < tabCount; i++) {
                int x = 8 + i % l.columns() * (l.tabWidth() + 4);
                int y = l.tabY(i);
                check(x + l.tabWidth() <= w - 8 && y + l.tabHeight() < l.searchY(), "tab bounds");
            }
            // 5.67: siete secciones en una sola biblioteca. Solo el ancho minimo
            // reparte las pestanas en varias filas; nunca se apilan sin control.
            check(l.columns() >= 1 && l.columns() <= tabCount, "category columns bounded");
            if (w >= 1100) check(l.columns() == tabCount, "wide guide keeps one category row");
            else check(l.columns() <= 4, "narrow guide limits category columns");
            check(l.tabY(tabCount - 1) + l.tabHeight() < l.searchY(), "last tab clears the search box");
            check(l.tabHeight() >= 13, "tab label still readable");
            check(l.article().h() >= 24 && l.capacity() >= 1, "reading area survives short viewports");
            for (int[] image : new int[][] {{1528,918},{353,158},{1280,600},{1360,768}}) {
                var area = l.article();
                var box = SiegeGuideLayout.fit(area, image[0], image[1]);
                check(box.x() >= area.x() && box.y() >= area.y() && box.right() <= area.right() && box.bottom() <= area.bottom(), "image contained");
                double scale = Math.min(area.w() / (double)image[0], area.h() / (double)image[1]);
                check(Math.abs(box.w() - scale * image[0]) < 1.01 && Math.abs(box.h() - scale * image[1]) < 1.01, "aspect fit, no crop");
            }
            layouts++;
        }
        for (int[] fitCase : new int[][] {
                {800, 450, 1024, 579}, {1600, 900, 762, 207}, {1280, 720, 256, 144}, {320, 180, 1024, 579}
        }) {
            var area = new SiegeGuideLayout.Rect(5, 7, fitCase[0], fitCase[1]);
            var nativeFit = SiegeGuideLayout.fitNative(area, fitCase[2], fitCase[3]);
            check(nativeFit.w() <= fitCase[2] && nativeFit.h() <= fitCase[3], "Native viewer must never upscale source pixels");
            check(nativeFit.x() >= area.x() && nativeFit.y() >= area.y()
                    && nativeFit.right() <= area.right() && nativeFit.bottom() <= area.bottom(), "Native fit outside viewport");
            check(nativeFit.w() * fitCase[3] == nativeFit.h() * fitCase[2]
                    || Math.abs(nativeFit.w() * fitCase[3] - nativeFit.h() * fitCase[2]) < Math.max(fitCase[2], fitCase[3]),
                    "Native fit changed original aspect");
        }
        check(SiegeGuideLayout.fitNative(new SiegeGuideLayout.Rect(0, 0, 1600, 900), 762, 207).w() == 762,
                "Larger viewports should retain the original screenshot width");
        var ids = new HashSet<String>();
        var files = new HashSet<String>();
        check(SiegeGuideData.ENTRIES.size() == 30, "30 reference entries");
        // The route itself is assembled in Briefing; these three records are its reference-library detail.
        var expected = java.util.Map.of(
                SiegeGuideData.Category.BRIEFING, 3,
                SiegeGuideData.Category.LORE, 4,
                SiegeGuideData.Category.DIFFICULTY, 2,
                SiegeGuideData.Category.CHRONICLES, 13,
                SiegeGuideData.Category.INSPIRATIONS, 7,
                SiegeGuideData.Category.ITEMS, 1);
        for (var category : SiegeGuideData.Category.values())
            check(SiegeGuideData.entries(category, "", true).size() == expected.get(category),
                    "category count " + category + " = " + SiegeGuideData.entries(category, "", true).size());
        for (var e : SiegeGuideData.ENTRIES) {
            check(ids.add(e.id()), "unique ID " + e.id());
            check(!e.title(true).isBlank() && !e.title(false).isBlank() && !e.body(true).isBlank() && !e.body(false).isBlank(), "bilingual " + e.id());
            check(e.spoiler() == (e.category() == SiegeGuideData.Category.CHRONICLES), "all chronicles gated");
            for (var art : e.images()) {
                check(files.add(art.file()), "unique source " + art.file());
                var png = ImageIO.read(Path.of("src/main/resources/assets/siege/textures/gui/guide", art.file()).toFile());
                check(png != null && png.getWidth() == art.width() && png.getHeight() == art.height(), "PNG dimensions " + art.file());
            }
        }
        check(files.size() == 10, "ten original assets");
        check(SiegeGuideData.entries(SiegeGuideData.Category.CHRONICLES, "Luna", true).isEmpty(), "spoiler body hidden from search");
        check(SiegeGuideData.entries(SiegeGuideData.Category.CHRONICLES, "AURELIONIS", true).size() == 1, "search chronicle title");
        check(SiegeGuideData.entries(SiegeGuideData.Category.ITEMS, "Shadow", true).size() == 1, "search item body");
        check(SiegeGuideData.entries(SiegeGuideData.Category.BRIEFING, "Núcleo", true).size() == 1, "search reactive AI briefing");
        check(SiegeGuideData.entries(SiegeGuideData.Category.BRIEFING, "interdimensional", true).size() == 1, "search Rift briefing");
        check(SiegeGuideData.entries(SiegeGuideData.Category.BRIEFING, "3.000 HP", true).size() == 1, "search Agreement briefing");

        // 0.30 source boundary: unverified Agreement/Gate/Rift material must stay
        // in Briefing, where it can keep provenance without entering Intel.
        var agreementReport = SiegeGuideData.ENTRIES.stream().filter(e -> e.id().equals("agreement-field-report")).findFirst().orElseThrow();
        var gatesRifts = SiegeGuideData.ENTRIES.stream().filter(e -> e.id().equals("gates-rifts")).findFirst().orElseThrow();
        check(agreementReport.category() == SiegeGuideData.Category.BRIEFING && gatesRifts.category() == SiegeGuideData.Category.BRIEFING,
                "Agreement field intelligence moved within Briefing");
        check(agreementReport.body(true).contains("REPORTE SIN VERIFICAR") && agreementReport.body(false).contains("UNVERIFIED REPORT"),
                "Agreement field report lost provenance");
        check(agreementReport.body(true).contains("Rick Sanchez") && agreementReport.body(true).contains("3.000 HP"),
                "Agreement field report lost retained context");
        check(gatesRifts.body(true).contains("GATES") && gatesRifts.body(true).contains("RIFTS") && gatesRifts.body(true).contains("VISORES"),
                "Gate/Rift field briefing incomplete");
        check(gatesRifts.body(false).contains("GATES") && gatesRifts.body(false).contains("RIFTS") && gatesRifts.body(false).contains("VISORS"),
                "English Gate/Rift field briefing incomplete");

        String race = SiegeGuideData.ENTRIES.get(0).body(true);
        for (String word : new String[] {"Shadow", "INDEPENDIENTE", "Bloodluck", "@romax141403"}) check(race.contains(word), "race rule " + word);
        check(!race.contains("Original Cost") && !race.contains("CAPTURA DEL OBJETO"), "no technical screenshot transcription");
        String allSpanish = SiegeGuideData.ENTRIES.stream().map(e -> e.body(true)).reduce("", (a, b) -> a + " " + b);
        for (String forbidden : new String[] {"aportad", "Canal Summary", "skullsitox", "littleskull", "emoji", "Discord"})
            check(!allSpanish.contains(forbidden), "no out-of-world label " + forbidden);
        check(SiegeGuideData.entries(SiegeGuideData.Category.INSPIRATIONS, "economía de guerra", true).size() == 1, "inspiration lore searchable");
        check(SiegeGuideData.ENTRIES.stream().filter(e -> e.id().equals("ending-aurelionis")).findFirst().orElseThrow().body(true).contains("escapar con vida"), "Aurelionis alive");
        check(SiegeGuideData.ENTRIES.stream().filter(e -> e.id().equals("ending-hermes")).findFirst().orElseThrow().body(true).contains("No se encontró su cuerpo"), "Hermes uncertainty");
        System.out.println("Guide: " + layouts + " layouts, 30 bilingual records, 10 original PNGs, operations source boundary, spoiler and source rules passed");
    }
}
