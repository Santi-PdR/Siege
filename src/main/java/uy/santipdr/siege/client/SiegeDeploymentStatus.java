package uy.santipdr.siege.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;

/** Shared 1.25 deployment-state presentation. Networking remains vanilla-owned. */
public final class SiegeDeploymentStatus {
    public enum State { QUERYING, OFFLINE, NO_RESPONSE, INCOMPATIBLE, ONLINE }

    private SiegeDeploymentStatus() { }

    public static State state(ServerData server) {
        if (server == null || !server.pinged || server.ping < -1) return State.QUERYING;
        if (offlineMarker(server)) return State.OFFLINE;
        if (server.ping < 0) return State.NO_RESPONSE;
        // Un protocolo distinto ya no es un estado propio: el servidor contestó,
        // está abierto y el jugador puede intentarlo. La diferencia se avisa como
        // nota en la ficha, sin rotular la lista con "VERSIÓN INCOMPATIBLE".
        return State.ONLINE;
    }

    /** El servidor está abierto pero declara otro protocolo que este cliente. */
    public static boolean protocolDiffers(ServerData server) {
        return server != null && server.pinged && server.ping >= 0
                && server.protocol != SharedConstants.getCurrentVersion().getProtocolVersion();
    }

    public static String label(ServerData server, boolean spanish) {
        return switch (state(server)) {
            case QUERYING -> spanish ? "CONSULTANDO…" : "QUERYING…";
            case OFFLINE -> spanish ? "CERRADO" : "CLOSED";
            case NO_RESPONSE -> spanish ? "SIN RESPUESTA · CERRADO O CAÍDO" : "NO RESPONSE · CLOSED OR CRASHED";
            case INCOMPATIBLE -> spanish ? "VERSIÓN INCOMPATIBLE" : "INCOMPATIBLE VERSION";
            case ONLINE -> (spanish ? "ABIERTO" : "OPEN") + " · " + server.ping + " ms"
                    + (protocolDiffers(server) ? spanish ? " · OTRA VERSIÓN" : " · OTHER VERSION" : "");
        };
    }

    public static String deploymentLabel(ServerData server, boolean spanish) {
        return switch (state(server)) {
            case ONLINE -> spanish ? "DESTINO ABIERTO" : "DESTINATION OPEN";
            case QUERYING -> spanish ? "VERIFICANDO DESTINO" : "CHECKING DESTINATION";
            case INCOMPATIBLE -> spanish ? "CLIENTE INCOMPATIBLE" : "CLIENT INCOMPATIBLE";
            case OFFLINE -> spanish ? "DESTINO CERRADO" : "DESTINATION CLOSED";
            case NO_RESPONSE -> spanish ? "SIN RESPUESTA · CERRADO O CAÍDO" : "NO RESPONSE · CLOSED OR CRASHED";
        };
    }

    public static String routeStep(ServerData server, boolean spanish) {
        return switch (state(server)) {
            case QUERYING -> spanish ? "DESTINO → VERIFICANDO" : "DESTINATION → CHECKING";
            case ONLINE -> spanish ? "DESTINO → ESTADO → CONECTAR" : "DESTINATION → STATUS → CONNECT";
            case INCOMPATIBLE -> spanish ? "DESTINO → VERSIÓN → BLOQUEADO" : "DESTINATION → VERSION → BLOCKED";
            case OFFLINE -> spanish ? "DESTINO → CERRADO → ESPERAR" : "DESTINATION → CLOSED → WAIT";
            case NO_RESPONSE -> spanish ? "DESTINO → SIN RESPUESTA → REINTENTAR" : "DESTINATION → NO RESPONSE → RETRY";
        };
    }

    public static String compatibilityLabel(ServerData server, boolean spanish) {
        if (server == null || !server.pinged) return spanish ? "COMPATIBILIDAD —" : "COMPATIBILITY —";
        if (state(server) == State.INCOMPATIBLE) {
            String version = server.version == null ? "" : server.version.getString().trim();
            return (spanish ? "INCOMPATIBLE" : "INCOMPATIBLE") + (version.isEmpty() ? "" : " · " + version);
        }
        if (state(server) == State.ONLINE) return spanish ? "CLIENTE COMPATIBLE" : "CLIENT COMPATIBLE";
        return spanish ? "COMPATIBILIDAD SIN CONFIRMAR" : "COMPATIBILITY UNCONFIRMED";
    }

    /**
     * Cuando contesto por ultima vez este destino.
     *
     * La ficha ya decia el estado de ahora; esto dice desde cuando se sabe. Se
     * guarda por direccion, asi que sobrevive a cerrar el juego.
     */
    public static String lastSeenLabel(ServerData server, boolean spanish) {
        if (server == null || server.ip == null) return spanish ? "VISTO —" : "SEEN —";
        // Con el servidor contestando ahora, "visto hace cinco minutos" seria una
        // contradiccion en la misma ficha: se dice que se lo esta viendo.
        if (state(server) == State.ONLINE) return spanish ? "VISTO AHORA" : "SEEN NOW";
        // Sin respuesta del ping todavia no se sabe si hay registro previo: decir
        // "sin registro" ahi seria afirmar algo que la consulta aun no respondio.
        if (state(server) == State.QUERYING) return spanish ? "VISTO —" : "SEEN —";
        long at = SiegeConfig.serverSeenAt(server.ip);
        if (at <= 0L) return spanish ? "SIN REGISTRO PREVIO" : "NO EARLIER RECORD";
        return (spanish ? "VISTO " : "SEEN ") + SiegeDiagnosticReport.since(at, spanish);
    }

    public static String latencyLabel(ServerData server, boolean spanish) {
        if (state(server) != State.ONLINE) return spanish ? "LATENCIA —" : "LATENCY —";
        long ping = Math.max(0, server.ping);
        return (spanish ? "LATENCIA " : "LATENCY ") + latencyBand(server, spanish) + " · " + ping + " ms";
    }

    public static String latencyBand(ServerData server, boolean spanish) {
        if (state(server) != State.ONLINE) return "—";
        long ping = Math.max(0, server.ping);
        return ping <= 80 ? (spanish ? "BAJA" : "LOW")
                : ping <= 160 ? (spanish ? "MEDIA" : "MEDIUM")
                : ping <= 300 ? (spanish ? "ALTA" : "HIGH")
                : (spanish ? "MUY ALTA" : "VERY HIGH");
    }

    public static int latencyFill(ServerData server, int width) {
        if (width <= 0 || state(server) != State.ONLINE) return 0;
        long ping = Math.max(0, server.ping);
        double ratio = 1.0 - Math.min(1.0, ping / 400.0);
        return Math.max(1, (int)Math.round(width * ratio));
    }

    public static int accent(ServerData server) {
        return switch (state(server)) {
            case ONLINE -> modsDiffer(server) ? SiegeTheme.ORANGE : SiegeTheme.GREEN;
            case QUERYING -> SiegeTheme.GOLD;
            case INCOMPATIBLE -> SiegeTheme.ORANGE;
            case OFFLINE, NO_RESPONSE -> SiegeTheme.RED;
        };
    }

    public static boolean canDeploy(ServerData server) { return state(server) == State.ONLINE; }

    public static boolean offlineMarker(ServerData server) {
        if (server == null) return false;
        String version = server.version == null ? "" : server.version.getString().trim();
        String motd = server.motd == null ? "" : server.motd.getString().trim();
        return version.equalsIgnoreCase("Offline") || motd.equalsIgnoreCase("Offline");
    }

    /**
     * Forge compara mods y canales al consultar y lo avisa con un icono al final del
     * renglon. El registro de SIEGE se escribe encima, asi que lo dice con palabras.
     */
    public static boolean modsDiffer(ServerData server) {
        return state(server) == State.ONLINE && server.forgeData != null && !server.forgeData.isCompatible();
    }

    /** Motivo que da Forge; vacio si no avisa. No bloquea nada: el servidor decide. */
    /** Texto del servidor en un renglon, sin codigos de color: un blanco no se lee sobre papel. */
    public static String plain(String value) {
        return value == null ? "" : value.replaceAll("\u00A7.", "").replace('\n', ' ').trim();
    }

    public static String plain(net.minecraft.network.chat.Component value) {
        return value == null ? "" : plain(value.getString());
    }

    public static boolean usefulMotd(ServerData server, String motd) {
        if (server == null || motd == null) return false;
        return !motd.isEmpty()
                && !motd.equalsIgnoreCase("SIEGE")
                && !motd.equalsIgnoreCase("Offline")
                && !motd.equalsIgnoreCase(server.name);
    }
}
