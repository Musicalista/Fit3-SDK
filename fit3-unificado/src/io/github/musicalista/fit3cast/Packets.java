package io.github.musicalista.fit3cast;

import java.util.Arrays;

final class Packets {
    static final byte[] RESET = {-1, -1, -1, -1};
    static final int STATS_BYTES = 24;

    static int[] sizes(int mtu) {
        int limit = Math.min(512, mtu - 3);
        if (limit < 4) return new int[0];
        int[] candidates = {Math.min(244, limit), Math.min(495, limit), limit};
        int count = 1;
        for (int i = 1; i < candidates.length; i++) {
            if (candidates[i] != candidates[count - 1]) candidates[count++] = candidates[i];
        }
        return Arrays.copyOf(candidates, count);
    }

    static long readU32(byte[] packet, int offset) {
        return ((long) packet[offset] & 255)
                | ((packet[offset + 1] & 255L) << 8)
                | ((packet[offset + 2] & 255L) << 16)
                | ((packet[offset + 3] & 255L) << 24);
    }

    static void sequence(byte[] packet, int sequence) {
        packet[0] = (byte) sequence;
        packet[1] = (byte) (sequence >>> 8);
        packet[2] = (byte) (sequence >>> 16);
        packet[3] = (byte) (sequence >>> 24);
    }

    private Packets() {}
}
