package uy.santipdr.siege.client;

import java.util.List;

/** Curated audiovisual direction for the SIEGE Media Room. */
public final class SiegeMediaReferenceData {
    public enum Use {
        LOBBY("LOBBY", "LOBBY"),
        BRIEFING("BRIEFING", "BRIEFING"),
        DEPLOYMENT("DESPLIEGUE", "DEPLOYMENT"),
        COMBAT("COMBATE", "COMBAT"),
        BOSS("BOSS", "BOSS"),
        VICTORY("VICTORIA", "VICTORY"),
        LOSS("DERROTA", "LOSS"),
        REFERENCE("REFERENCIA", "REFERENCE");
        private final String es, en;
        Use(String es, String en) { this.es = es; this.en = en; }
        public String label(boolean spanish) { return spanish ? es : en; }
    }

    public record Track(String title, Use use, String noteEs, String noteEn) {
        public String note(boolean spanish) { return spanish ? noteEs : noteEn; }
    }

    /** A player-facing audiovisual direction. referenceTracks may include reference-only songs. */
    public record Mood(String id, String titleEs, String titleEn,
                       String purposeEs, String purposeEn,
                       String bundledTrack, List<String> referenceTracks) {
        public Mood {
            referenceTracks = referenceTracks == null ? List.of() : List.copyOf(referenceTracks);
        }
        public String title(boolean spanish) { return spanish ? titleEs : titleEn; }
        public String purpose(boolean spanish) { return spanish ? purposeEs : purposeEn; }
    }

    public record Visual(String id, String titleEs, String titleEn,
                         String noteEs, String noteEn, boolean rotationReady) {
        public String title(boolean spanish) { return spanish ? titleEs : titleEn; }
        public String note(boolean spanish) { return spanish ? noteEs : noteEn; }
    }

    private SiegeMediaReferenceData() { }

    private static final List<Track> DVN_TRACKS = List.of(
            new Track("A Stranger I Remain (Maniac Agenda Mix)", Use.BOSS,
                    "Boss, alerta roja y combates en los que una sola amenaza domina la escena.",
                    "Boss fights, red alerts and encounters dominated by a single threat."),
            new Track("Receive You The Hyperactive", Use.COMBAT,
                    "Combates especiales, personajes importantes y escenas de alta energía.",
                    "Special combat, important characters and high-energy scenes."),
            new Track("Arc - Enemy", Use.COMBAT,
                    "Pieza de Potoe dedicada a DVN, para el combate industrial.",
                    "Potoe piece dedicated to DVN, for industrial combat."),
            new Track("Convenience Store", Use.LOBBY,
                    "Entrada tranquila antes del briefing o despliegue.",
                    "Calm entry before briefing or deployment."),
            new Track("Music Box", Use.LOBBY,
                    "Una calma que no termina de tranquilizar.",
                    "A calm that never quite reassures."),
            new Track("New Store", Use.BRIEFING,
                    "Navegación tranquila para Atlas, biblioteca o preparación.",
                    "Calm navigation for Atlas, library or preparation."),
            new Track("Jazz Music", Use.REFERENCE,
                    "Lectura larga en la Enciclopedia o en el archivo.",
                    "Long reading in the Encyclopedia or the archive."),
            new Track("From the Ashes", Use.VICTORY,
                    "Cierre de operación, victoria o confirmación importante.",
                    "Operation completion, victory or major confirmation."),
            new Track("Sad Choir", Use.LOSS,
                    "Estados críticos, derrota o cierre fallido.",
                    "Critical states, defeat or failed outcomes."),
            new Track("Calm Before The Storm A", Use.DEPLOYMENT,
                    "Entre la preparación y la entrada al frente.",
                    "Between preparation and reaching the front."),
            new Track("The Last Flame", Use.DEPLOYMENT,
                    "Tensión de epílogo sin entrar todavía en combate abierto.",
                    "Epilogue tension without moving into full combat yet."),
            new Track("Into The Storm", Use.COMBAT,
                    "Escalada fuerte para una operación o frente que ya entró en combate.",
                    "Strong escalation for an operation or front already in combat."),
            new Track("Grinder", Use.COMBAT,
                    "Combate industrial y agresivo; encaja con escenas de maquinaria y oleadas.",
                    "Aggressive industrial combat; fits machinery and wave-defense scenes."),
            new Track("Hell March (Remastered)", Use.COMBAT,
                    "Marcha pesada para guerra abierta.",
                    "Heavy march for open warfare."),
            new Track("Fight Through Adversity", Use.COMBAT,
                    "Combate sostenido con un tono menos caótico que una pista de boss.",
                    "Sustained combat with a less chaotic tone than a boss track."),
            new Track("Scanning Hostile Biodats", Use.COMBAT,
                    "Buen encaje para amenazas tecnológicas, Intel activo o encuentros de alta presión.",
                    "Fits technological threats, active Intel or high-pressure encounters."),
            new Track("Full Force", Use.COMBAT,
                    "Última línea, o el cierre de una operación grande.",
                    "Last line of defence, or the end of a major operation."),
            new Track("Powerplay", Use.BOSS,
                    "Boss de presión frontal o combate con ritmo muy marcado.",
                    "Boss encounter with direct pressure and a strongly marked rhythm."),
            new Track("Bewitched", Use.BOSS,
                    "Encuentros extraños o con una amenaza menos militar y más anómala.",
                    "Unusual encounters with a less military and more anomalous threat."),
            new Track("Dissonant", Use.BOSS,
                    "Bosses impredecibles, fallas, anomalías o combates que necesitan incomodidad constante.",
                    "Unpredictable bosses, failures, anomalies or fights that need constant unease."),
            new Track("Voltaic Dispatch", Use.BOSS,
                    "Encaja especialmente con amenazas eléctricas, Tesla o tecnológicas.",
                    "Especially suitable for electrical, Tesla or technological threats."),
            new Track("Ablaze", Use.BOSS,
                    "Combate de alta intensidad, incendios o una fase que ya está fuera de control.",
                    "High-intensity combat, fire or a phase that has gone out of control."),
            new Track("Dweller's Fury", Use.BOSS,
                    "Amenaza pesada, criatura grande o pelea cerrada con sensación de persecución.",
                    "Heavy threat, large creature or enclosed fight with a pursuit feel."),
            new Track("Dead Center", Use.BOSS,
                    "Boss directo y limpio para una pelea donde el objetivo principal domina toda la escena.",
                    "Direct boss track for a fight where the main target dominates the whole scene."),
            new Track("Imperishable Valour", Use.BOSS,
                    "Última fase, defensa desesperada o pelea donde el equipo aguanta contra una amenaza superior.",
                    "Final phase, desperate defense or a fight where the squad holds against a superior threat."),
            new Track("Death Sentence", Use.BOSS,
                    "Para encuentros de máximo riesgo, Executores o situaciones donde un error puede cerrar la pelea.",
                    "For maximum-risk encounters, Executors or situations where one mistake can end the fight.")
    );

    private static final List<Mood> MOODS = List.of(
            new Mood("stronghold", "STRONGHOLD", "STRONGHOLD",
                    "Sala de operaciones bajo presión: oscura, militar y contenida.",
                    "Operations room under pressure: dark, military and restrained.",
                    "Arc - Enemy · Potoe", List.of("A Stranger I Remain (Maniac Agenda Mix)", "Music Box", "From the Ashes", "The Last Flame")),
            new Mood("nucleus-signal", "SEÑAL DEL NÚCLEO", "NUCLEUS SIGNAL",
                    "Silencio, ruido de datos y la impresión de que algo observa.",
                    "Silence, data noise and the feeling that something is watching.",
                    "Tale of a Cruel World", List.of("Scanning Hostile Biodats", "Dissonant", "Voltaic Dispatch")),
            new Mood("deployment", "DESPLIEGUE", "DEPLOYMENT",
                    "Los últimos minutos antes de salir.",
                    "The last few minutes before leaving.",
                    "Kaptain Music Box", List.of("Convenience Store", "New Store", "Calm Before The Storm A")),
            new Mood("intel", "INTEL / ARCHIVO", "INTEL / ARCHIVE",
                    "Para leer expedientes sin prisa.",
                    "For reading files unhurried.",
                    "Tale of a Cruel World", List.of("Jazz Music", "Music Box", "Scanning Hostile Biodats")),
            new Mood("last-stand", "ÚLTIMA LÍNEA", "LAST STAND",
                    "Escenas de alto riesgo, bosses y amenazas mayores.",
                    "High-risk scenes, bosses and major threats.",
                    "Heaven's Hell-Sent Gift", List.of("A Stranger I Remain (Maniac Agenda Mix)", "Arc - Enemy", "Sad Choir", "From the Ashes", "Into The Storm", "Full Force")),
            new Mood("industrial-war", "GUERRA INDUSTRIAL", "INDUSTRIAL WAR",
                    "Oleadas, hangares, artillería y zonas industriales con ritmo más agresivo.",
                    "Waves, hangars, artillery and industrial zones with a more aggressive rhythm.",
                    "Arc - Enemy · Potoe", List.of("Receive You The Hyperactive", "Grinder", "Hell March (Remastered)", "Fight Through Adversity")),
            new Mood("tesla-front", "FRENTE TESLA", "TESLA FRONT",
                    "Amenazas eléctricas, bobinas, ruptura de línea y presión tecnológica de Nusia.",
                    "Electrical threats, coils, line breaches and Nusia technological pressure.",
                    "Heaven's Hell-Sent Gift", List.of("A Stranger I Remain (Maniac Agenda Mix)", "Voltaic Dispatch", "Powerplay", "Scanning Hostile Biodats")),
            new Mood("boss-alert", "BOSS / ALERTA ROJA", "BOSS / RED ALERT",
                    "Una sola unidad domina el frente.",
                    "A single unit dominates the front.",
                    "Heaven's Hell-Sent Gift", List.of("A Stranger I Remain (Maniac Agenda Mix)", "Receive You The Hyperactive", "Powerplay", "Ablaze", "Imperishable Valour", "Death Sentence"))
    );

    private static final List<Visual> VISUALS = List.of(
            new Visual("official-gallery-01", "DVN · Escena oficial 01", "DVN · Official Scene 01",
                    "Portada de Dummies vs Noobs: varios combates en viñetas de colores alrededor del título.",
                    "Dummies vs Noobs cover: several fights in coloured panels around the title.", true),
            new Visual("official-gallery-02", "DVN · Escena oficial 02", "DVN · Official Scene 02",
                    "Cañón de piedra rojiza. Dos escuadras se cruzan mientras algo con alas baja sobre ellas.",
                    "A canyon of reddish stone. Two squads cross paths while something winged drops on them.", true),
            new Visual("official-gallery-03", "DVN · Escena oficial 03", "DVN · Official Scene 03",
                    "Azotea en blanco y negro, una aeronave y mucha gente que ya no baja.",
                    "A rooftop in black and white, an aircraft and many who will not be coming down.", true),
            new Visual("official-gallery-04", "DVN · Escena oficial 04", "DVN · Official Scene 04",
                    "Escuadra a contraluz ante una puerta abierta. Nadie ha entrado todavía.",
                    "A squad against the light at an open door. Nobody has gone in yet.", true),
            new Visual("official-gallery-05", "DVN · Escena oficial 05", "DVN · Official Scene 05",
                    "Combate sobre el agua, cable en mano, con otra unidad acercándose por detrás.",
                    "Fighting over water, cable in hand, with another unit closing in from behind.", true),
            new Visual("official-gallery-06", "DVN · Escena oficial 06", "DVN · Official Scene 06",
                    "Barricada en un cruce, de noche. Trazadoras y un destello azul al fondo de la calle.",
                    "A barricade at a crossing, by night. Tracers and a blue flash at the end of the street.", true),
            new Visual("siege-nucleus-interference", "SIEGE · Interferencia del Núcleo", "SIEGE · Nucleus Interference",
                    "La señal se corta y los colores se separan: el Núcleo está mirando. Montaje de SIEGE sobre una escena de DVN.",
                    "The signal breaks and the colours split: the Nucleus is watching. SIEGE composite over a DVN scene.", true),
            new Visual("siege-tesla-breach", "SIEGE · Ruptura Tesla", "SIEGE · Tesla Breach",
                    "Arcos eléctricos sobre una posición tomada. Montaje de SIEGE sobre una escena de DVN.",
                    "Electrical arcs over a captured position. SIEGE composite over a DVN scene.", true),
            new Visual("siege-stronghold-red-alert", "SIEGE · Stronghold en alerta roja", "SIEGE · Stronghold Red Alert",
                    "Luces rojas y ceniza en Stronghold. Montaje de SIEGE sobre una escena de DVN.",
                    "Red lights and ash at Stronghold. SIEGE composite over a DVN scene.", true),
            new Visual("stronghold-defense", "Stronghold / última fortaleza", "Stronghold / last stronghold",
                    "Una escuadra defiende la última fortaleza en pie.",
                    "A squad defends the last fortress standing.", false),
            new Visual("portal-last-stand", "Última defensa del portal", "Last stand at the portal",
                    "Resistencia final alrededor de un portal abierto.",
                    "A final stand around an open portal.", false),
            new Visual("arctic-standoff", "Frente ártico", "Arctic front",
                    "Frente frío y abierto, sin dónde cubrirse.",
                    "A cold, open front with nowhere to take cover.", false),
            new Visual("coastal-assault", "Asalto costero", "Coastal assault",
                    "Desembarco en una costa defendida.",
                    "Landing on a defended coast.", false),
            new Visual("urban-night", "Operación urbana nocturna", "Night urban operation",
                    "Calles a oscuras, focos, humo y señales militares.",
                    "Dark streets, spotlights, smoke and military signs.", false),
            new Visual("city-siege", "Ciudad bajo asedio", "City under siege",
                    "Una ciudad entera convertida en frente.",
                    "A whole city turned into a front.", false),
            new Visual("dune-front", "Frente desértico", "Desert front",
                    "Terreno abierto, convoyes y líneas de fuego en la arena.",
                    "Open ground, convoys and firing lines in the sand.", false),
            new Visual("industrial-zone", "Zona industrial", "Industrial zone",
                    "Tuberías, hangares, hormigón y maquinaria pesada.",
                    "Pipes, hangars, concrete and heavy machinery.", false),
            new Visual("hangar-briefing", "Hangar / briefing", "Hangar / briefing",
                    "La escuadra prepara el equipo dentro de un hangar.",
                    "The squad readies its gear inside a hangar.", false),
            new Visual("wave-defense", "Defensa de oleada", "Wave defense",
                    "La siguiente oleada ya se ve en el horizonte.",
                    "The next wave is already on the horizon.", false),
            new Visual("boss-assault", "Asalto a boss", "Boss assault",
                    "Una amenaza enorme al fondo y una escuadra pequeña delante.",
                    "A huge threat in the distance and a small squad in front.", false),
            new Visual("armory-deployment", "Armería de despliegue", "Deployment armory",
                    "Armas, cajas y luces de emergencia antes de salir.",
                    "Weapons, crates and emergency lights before leaving.", false),
            new Visual("nucleus-command", "Interferencia del Núcleo · concepto", "Nucleus interference · concept",
                    "Terminales y monitores con la señal degradada. Nadie a los mandos.",
                    "Terminals and monitors on a degraded signal. Nobody at the controls.", false),
            new Visual("tesla-breach-concept", "Ruptura Tesla · concepto", "Tesla breach · concept",
                    "Bobinas, arcos y humo: el rastro de Zapper o de Tempest.",
                    "Coils, arcs and smoke: the trail of Zapper or Tempest.", false)
    );

    /** Canonical SIEGE scene associated with an actionable tactical mood. */
    public static String sceneIdForMood(String moodId) {
        if (moodId == null) return "";
        return switch (moodId) {
            case "stronghold", "boss-alert" -> "stronghold_red_alert";
            case "nucleus-signal" -> "nucleus_interference";
            case "deployment", "intel" -> "night_operation";
            case "last-stand" -> "last_stand";
            case "industrial-war" -> "dummies_assault";
            case "tesla-front" -> "tesla_breach";
            default -> "";
        };
    }

    /** Resolve only visual references that truly belong to the installed rotation. */
    public static String sceneIdForVisual(Visual visual) {
        if (visual == null || !visual.rotationReady()) return "";
        String id = visual.id();
        if (id.startsWith("official-gallery-")) return "dvn_official_" + id.substring("official-gallery-".length());
        if (id.startsWith("siege-")) return id.substring("siege-".length()).replace('-', '_');
        return "";
    }

    public static List<Track> dvnTracks() { return DVN_TRACKS; }
    public static List<Mood> moods() { return MOODS; }
    public static List<Visual> visualReferences() { return VISUALS; }
}
