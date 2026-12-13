package btools.router;

import java.util.ArrayList;
import java.util.List;

/**
 * Puente hacia campos package-private de BRouter (VoiceHint / MessageData).
 * Vive en el paquete btools.router a propósito: Android no usa JPMS, así que
 * el "split package" es válido y evita reflexión. Si se actualiza BRouter,
 * revisar este archivo primero.
 */
public final class BRouterBridge {
    private BRouterBridge() {}

    /** Comandos normalizados (independientes de los valores internos de BRouter). */
    public static final int CMD_STRAIGHT = 0, CMD_LEFT = 1, CMD_SLIGHT_LEFT = 2, CMD_SHARP_LEFT = 3,
            CMD_RIGHT = 4, CMD_SLIGHT_RIGHT = 5, CMD_SHARP_RIGHT = 6, CMD_KEEP_LEFT = 7, CMD_KEEP_RIGHT = 8,
            CMD_UTURN = 9, CMD_ROUNDABOUT = 10, CMD_EXIT_LEFT = 11, CMD_EXIT_RIGHT = 12, CMD_OFF_ROUTE = 13,
            CMD_END = 99, CMD_UNKNOWN = -1;

    public static final class Hint {
        public int indexInTrack;
        public int command;
        public float angle;
        public int roundaboutExit;
        public double lat, lon;
    }

    public static List<Hint> voiceHints(OsmTrack track) {
        List<Hint> out = new ArrayList<>();
        if (track == null || track.voiceHints == null || track.voiceHints.list == null) return out;
        for (VoiceHint vh : track.voiceHints.list) {
            Hint h = new Hint();
            h.indexInTrack = vh.indexInTrack;
            h.command = map(vh.cmd);
            h.angle = vh.angle;
            h.roundaboutExit = vh.roundaboutExit;
            h.lat = vh.ilat / 1e6 - 90.0;
            h.lon = vh.ilon / 1e6 - 180.0;
            out.add(h);
        }
        return out;
    }

    /** Tags de la vía (ej. "highway=primary maxspeed=60 surface=asphalt") por nodo del track. */
    public static String wayTagsAt(OsmPathElement e) {
        MessageData m = e.message;
        return m == null || m.wayKeyValues == null ? null : m.wayKeyValues;
    }

    private static int map(int c) {
        if (c == VoiceHint.C) return CMD_STRAIGHT;
        if (c == VoiceHint.TL) return CMD_LEFT;
        if (c == VoiceHint.TSLL) return CMD_SLIGHT_LEFT;
        if (c == VoiceHint.TSHL) return CMD_SHARP_LEFT;
        if (c == VoiceHint.TR) return CMD_RIGHT;
        if (c == VoiceHint.TSLR) return CMD_SLIGHT_RIGHT;
        if (c == VoiceHint.TSHR) return CMD_SHARP_RIGHT;
        if (c == VoiceHint.KL) return CMD_KEEP_LEFT;
        if (c == VoiceHint.KR) return CMD_KEEP_RIGHT;
        if (c == VoiceHint.TLU || c == VoiceHint.TRU || c == VoiceHint.TU) return CMD_UTURN;
        if (c == VoiceHint.RNDB || c == VoiceHint.RNLB) return CMD_ROUNDABOUT;
        if (c == VoiceHint.EL) return CMD_EXIT_LEFT;
        if (c == VoiceHint.ER) return CMD_EXIT_RIGHT;
        if (c == VoiceHint.OFFR) return CMD_OFF_ROUTE;
        if (c == VoiceHint.END) return CMD_END;
        return CMD_UNKNOWN;
    }
}
