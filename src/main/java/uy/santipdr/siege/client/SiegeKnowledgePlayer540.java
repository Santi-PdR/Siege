package uy.santipdr.siege.client;

import java.util.List;

/**
 * Current player-facing knowledge refinements for SIEGE 5.40.
 *
 * This layer sits after the older encyclopedia files. Reusing an existing ID replaces
 * that older public wording without deleting historical maintenance data. Everything
 * here is server-wide: no player inventories, private progress, names or personal notes.
 */
public final class SiegeKnowledgePlayer540 {
    private SiegeKnowledgePlayer540() { }

    private static SiegeKnowledgeData.Entry e(String id, SiegeKnowledgeData.Domain domain,
                                               String titleEs, String titleEn,
                                               String summaryEs, String summaryEn,
                                               String bodyEs, String bodyEn,
                                               boolean critical, List<String> related) {
        return new SiegeKnowledgeData.Entry(id, SiegeKnowledgeData.Zone.SERVER, domain,
                titleEs, titleEn, summaryEs, summaryEn, bodyEs, bodyEn,
                critical, related, List.of());
    }

    private static final List<SiegeKnowledgeData.Entry> ENTRIES = List.of(
            e("server-overview", SiegeKnowledgeData.Domain.OVERVIEW,
                    "Eternal Craft — SIEGE", "Eternal Craft — SIEGE",
                    "Guerra y supervivencia en 2044: Stronghold 5-5, El Núcleo, facciones, razas, progresión, Trials, Executores, bosses y sistemas propios.",
                    "War and survival in 2044: Stronghold 5-5, the Nucleus, factions, races, progression, Trials, Executors, bosses and server-specific systems.",
                    "SIEGE transcurre en 2044, tras una tercera guerra mundial que dejó un frente dominado por naciones, corporaciones armadas, tecnología extrema y amenazas ajenas a las reglas de una supervivencia convencional. Dominion of Pinzhao y Stronghold 5-5 ocupan la parte central de la resistencia, mientras Nusia, Desperado LLC, World Marshal Inc., SCP Foundation y otras fuerzas figuran como amenazas del conflicto.\n\nEl servidor combina supervivencia con razas, habilidades, progresión, Trials, reliquias, dimensiones, tecnología, raids, bosses, NPC aliados y hostiles, vidas limitadas y sistemas de combate propios. El Núcleo añade otra capa: una IA reactiva que observa lo que ocurre y modifica determinadas situaciones según el desarrollo del servidor.\n\nNo consta una ruta única. El expediente general de sistemas corresponde a la Enciclopedia; las unidades concretas y las amenazas vigentes, a la base Intel.",
                    "SIEGE takes place in 2044, after a third world war left a front dominated by nations, armed corporations, extreme technology and threats outside conventional survival rules. Dominion of Pinzhao and Stronghold 5-5 form the central part of the resistance, while Nusia, Desperado LLC, World Marshal Inc., the SCP Foundation and other forces appear as threats in the conflict.\n\nThe server combines survival with races, abilities, progression, Trials, relics, dimensions, technology, raids, bosses, allied and hostile NPCs, limited lives and its own combat systems. The Nucleus adds another layer: a reactive AI that observes events and changes certain situations according to the server's development.\n\nNo single route is recorded. The general systems record belongs to the Encyclopedia; concrete units and current threats belong to the Intel database.",
                    true, List.of("el-nucleo", "stronghold-55", "factions-current-front", "warfare-pillars", "race-catalog", "death-revive-current")),

            e("el-nucleo", SiegeKnowledgeData.Domain.OVERVIEW,
                    "El Núcleo", "The Nucleus",
                    "IA reactiva del servidor: observa el desarrollo de la partida y puede hacer que eventos, oportunidades o amenazas cambien.",
                    "Reactive server AI: it observes how the game develops and can cause events, opportunities or threats to change.",
                    "El Núcleo observa. Sigue el comportamiento, el progreso y las decisiones de quienes están en el mundo, y responde alterando lo que los rodea. Dependiendo del contexto, esa respuesta puede abrir una oportunidad, complicar una operación, alterar un evento o convertir algo rutinario en un riesgo.\n\nTambién puede relacionarse con sistemas del servidor como estructuras, intercambios, rituales u otras interacciones cuando el evento correspondiente lo permite. No lo controla todo ni responde a cada acto. Dos situaciones idénticas pueden acabar de forma distinta.\n\nUna intervención del Núcleo altera la situación: primero se observa qué ha cambiado; después se decide si la estrategia anterior todavía sirve.",
                    "The Nucleus watches. It follows the behaviour, progress and decisions of those in the world, and answers by altering what surrounds them. Depending on context, that response can create an opportunity, complicate an operation, alter an event or turn something routine into a risk.\n\nIt can also interact with server systems such as structures, exchanges, rituals or other mechanics when the relevant event allows it. It does not control everything, nor answer every act. Two identical situations may end differently.\n\nA Nucleus intervention alters the situation: first observe what has changed, then decide whether the earlier strategy still holds.",
                    true, List.of("server-overview", "warfare-pillars", "raids-basics")),

            e("stronghold-55", SiegeKnowledgeData.Domain.STRUCTURES,
                    "Stronghold 5-5", "Stronghold 5-5",
                    "Punto central del frente de Dominion of Pinzhao y referencia operativa recurrente de SIEGE.",
                    "A central Dominion of Pinzhao front position and a recurring operational reference in SIEGE.",
                    "Stronghold 5-5 todavía mantiene el frente. Desde allí se organizan la defensa, los despliegues, Intel y la respuesta a las amenazas.\n\nEstar en Stronghold 5-5 no es garantía de seguridad. Raids, unidades especiales, sabotaje, teletransportación y amenazas de alto nivel pueden volver peligrosa una zona fortificada. En especial, varias unidades enemigas están diseñadas para castigar grupos inmóviles, posiciones cerradas o planes demasiado repetidos.\n\nAntes de una defensa importante se consulta Intel: hay amenazas ante las que una fortificación no sirve de nada.",
                    "Stronghold 5-5 still holds the front. Defence, deployments, Intel and threat response are run from there.\n\nBeing at Stronghold 5-5 is no guarantee of safety. Raids, special units, sabotage, teleportation and high-level threats can make a fortified area dangerous. Several enemy units are specifically designed to punish stationary groups, enclosed positions or overly repetitive plans.\n\nCheck Intel before a major defence: the type of threat completely changes how useful a fortification is.",
                    true, List.of("server-overview", "factions-current-front", "threat-classes", "raids-basics")),

            e("factions-current-front", SiegeKnowledgeData.Domain.FACTIONS,
                    "Facciones del frente", "Front factions",
                    "Dominion of Pinzhao resiste ante Nusia, Desperado, World Marshal, SCP y otras amenazas.",
                    "Dominion of Pinzhao holds the front against Nusia, Desperado, World Marshal, SCP and other threats.",
                    "Dominion of Pinzhao es la nación que sostiene este lado del frente. La República de Nusia es una de las amenazas militares más visibles y concentra muchas unidades registradas en Intel. Desperado LLC y World Marshal Inc. representan fuerzas corporativas armadas, mientras SCP Foundation añade amenazas que no siempre encajan en una guerra convencional.\n\nQue dos enemigos pertenezcan al mismo bando o aparezcan en la misma zona no significa que compartan tácticas. El registro de Nusia abarca tropas comunes, unidades avanzadas, Tanks, bosses y otras categorías con respuestas distintas.\n\nLa Enciclopedia explica el contexto general; Intel es la referencia para identificar una unidad concreta, sus capacidades conocidas y la respuesta recomendada.",
                    "Dominion of Pinzhao is the central nation on the playable side of the current conflict. The Republic of Nusia is one of the most visible military threats and accounts for many units recorded in Intel. Desperado LLC and World Marshal Inc. represent armed corporate forces, while the SCP Foundation introduces threats that do not always fit conventional warfare.\n\nTwo enemies sharing a side or an area does not mean they use the same tactics. Nusia records include common troops, advanced units, Tanks, bosses and other categories that require distinct responses.\n\nThe Encyclopedia explains the general context; Intel is the reference for identifying a specific unit, its known capabilities and the recommended response.",
                    true, List.of("server-overview", "stronghold-55", "threat-classes")),

            e("warfare-pillars", SiegeKnowledgeData.Domain.OVERVIEW,
                    "Qué hace distinto a SIEGE", "What makes SIEGE different",
                    "Más de cien mods alrededor de guerra, progresión, vidas limitadas, raids, NPC, bosses y combate de alta dificultad.",
                    "More than one hundred mods built around warfare, progression, limited lives, raids, NPCs, bosses and high-difficulty combat.",
                    "En SIEGE casi todo se cruza: razas y evoluciones, habilidades, equipo difícil de recuperar, Trials, Executores, bosses, raids grandes, países y facciones, NPC aliados y hostiles, dimensiones, tecnología y eventos reactivos.\n\nEl combate puede pasar rápidamente de una pelea normal a una situación donde importan posicionamiento, movilidad, lectura de señales y coordinación. Los rangos de batalla y la presentación Hack & Slash refuerzan ese ritmo, pero las reglas reales siguen dependiendo de la unidad o sistema que se tenga enfrente.\n\nLas vidas limitadas hacen que información y preparación tengan valor real. Si un enemigo aparece en Intel, su ficha informa antes de arriesgar una táctica cara por intuición.",
                    "In SIEGE almost everything overlaps: races and evolutions, abilities, hard-to-replace equipment, Trials, Executors, bosses, large raids, countries and factions, allied and hostile NPCs, dimensions, technology and reactive events.\n\nCombat can quickly shift from a normal fight into a situation where positioning, mobility, signal reading and coordination matter. Battle ranks and Hack & Slash presentation reinforce that rhythm, but actual rules still depend on the unit or system in front of you.\n\nLimited lives make information and preparation genuinely valuable. If an enemy appears in Intel, read its file before testing an expensive tactic on intuition alone.",
                    true, List.of("death-revive-current", "executors-basics", "bosses-basics", "el-nucleo", "threat-classes")),

            e("threat-classes", SiegeKnowledgeData.Domain.BOSSES,
                    "Cómo leer las amenazas", "How to read threats",
                    "Intel separa unidades comunes, avanzadas, Tanks, bosses, élites y Super Units porque cada categoría puede exigir una respuesta distinta.",
                    "Intel separates common, advanced, Tank, boss, Elite and Super Unit threats because each category can demand a different response.",
                    "La vida no basta para medir un peligro. La base Intel registra función, equipo, comportamiento conocido y consejo táctico cuando existe información suficiente. La categoría orienta: Zapper aparece como Tank, Tempest como Boss, Agares como Élite y Atlas como Super Unit.\n\nAtlas tiene 125.000.000 HP confirmados, y poco más se sabe de lo que puede hacer. En Intel, un campo desconocido significa que falta información, no que la unidad carezca de esa capacidad.\n\nAntes de entrar en rango, identificar la unidad y consultar su ficha. Las señales previas a un ataque, la necesidad de separación, el uso de cobertura o la prioridad de objetivo pueden importar más que el daño bruto.",
                    "HP alone does not measure danger. Intel records role, equipment, known behaviour and tactical advice when enough information exists. Recorded classifications show why category matters: Zapper is a Tank, Tempest a Boss, Agares an Elite and Atlas a Super Unit.\n\nAtlas has 125,000,000 confirmed HP, and little more is known of what it can do. In Intel, an unknown field means information is missing, not that the unit lacks that capability.\n\nBefore entering range, identify the unit and consult its file. Attack warnings, spacing requirements, cover usage or target priority can matter more than raw damage.",
                    true, List.of("bosses-basics", "factions-current-front", "stronghold-55")),

            e("portal-terminology", SiegeKnowledgeData.Domain.DIMENSIONS,
                    "Gates, Rifts y Agreements", "Gates, Rifts and Agreements",
                    "Gates y Rifts no son lo mismo: Gates se usan como teletransportadores construidos; Rifts se describen como portales interdimensionales.",
                    "Gates and Rifts are not the same: Gates are used as constructed teleporters; Rifts are described as interdimensional portals.",
                    "En la terminología actual de SIEGE, un Gate es un teletransportador construido o casero. Un Rift se trata como una apertura de viaje interdimensional. Confundirlos en un aviso puede costar una operación.\n\nAgreement se relaciona con tecnología de portales y suele compararse de forma informal con una versión menos avanzada de Rick Sanchez. El parecido termina ahí: no comparte todas sus capacidades.\n\nAlcance, coste, recuperación e interacciones sólo se dan por ciertos cuando están confirmados. Los partes de campo sin verificar no entran en los dossiers.",
                    "In current SIEGE terminology, a Gate is a constructed or homemade teleporter. A Rift is treated as an opening for interdimensional travel. Confusing them in a call can cost an operation.\n\nAgreement is associated with portal technology and is often informally compared with a less advanced version of Rick Sanchez. The resemblance ends there: it does not share all of his capabilities.\n\nRange, cost, recovery and interactions are only taken as fact once confirmed. Unverified field reports do not enter the dossiers.",
                    false, List.of("server-overview", "factions-current-front"))
    );

    public static List<SiegeKnowledgeData.Entry> entries() { return ENTRIES; }
}
