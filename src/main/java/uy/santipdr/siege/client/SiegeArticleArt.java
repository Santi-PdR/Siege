package uy.santipdr.siege.client;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/**
 * Ilustración de un artículo de la enciclopedia.
 *
 * El fondo documental era solo texto: ni una imagen en setenta y tres fichas. Esta
 * tabla es editorial y corta a propósito —no adivina escenas por palabras— y usa
 * material que ya existe en el proyecto: las escenas oficiales de SIEGE y las
 * capturas del manual. Solo se ilustra lo que la propia imagen representa.
 */
final class SiegeArticleArt {
    private SiegeArticleArt() { }

    /**
     * Ilustración montada: escena del catálogo (índice &gt;= 0) o textura del mod.
     */
    record Art(int scene, ResourceLocation texture, int sourceW, int sourceH,
               String captionEs, String captionEn, String sourceEs, String sourceEn) {
        String caption(boolean spanish) { return spanish ? captionEs : captionEn; }

        String source(boolean spanish) {
            if (scene >= 0) return SiegeBackgrounds.sourceTag(scene, spanish);
            return spanish ? sourceEs : sourceEn;
        }
    }

    private static Art scene(String sceneId, String captionEs, String captionEn) {
        return new Art(SiegeSceneCatalog.indexOfId(sceneId), null, 0, 0, captionEs, captionEn, "", "");
    }

    private static Art capture(String path, int sourceW, int sourceH,
                               String captionEs, String captionEn, String sourceEs, String sourceEn) {
        ResourceLocation texture = ResourceLocation.tryParse(SiegeMod.MOD_ID + ":textures/gui/" + path + ".png");
        return new Art(-1, texture, sourceW, sourceH, captionEs, captionEn, sourceEs, sourceEn);
    }

    private static final Map<String, Art> PLATES = Map.of(
            "el-nucleo", scene("nucleus_interference", "Interferencia del Núcleo", "Nucleus Interference"),
            "stronghold-55", scene("stronghold_red_alert", "Stronghold en alerta roja", "Stronghold Red Alert"),
            // La captura enseña el giro de raza, que es justo lo que explica el
            // artículo: sirve para el sistema de razas y para su catálogo.
            "race-system", capture("guide/race_reroll", 1360, 768,
                    "Giro de raza", "Race reroll", "MANUAL", "MANUAL"),
            "race-catalog", capture("guide/race_reroll", 1360, 768,
                    "Selección de raza", "Race selection", "MANUAL", "MANUAL"),
            "relic-third-justice", capture("guide/third_justice_field", 1024, 579,
                    "Third Justice · campo", "Third Justice · field", "ORIGINAL", "ORIGINAL")
    );

    static Art forEntry(String id) {
        return id == null ? null : PLATES.get(id);
    }
}
