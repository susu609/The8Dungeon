package net.susu609.the8dungeon.rune;

import java.util.List;

/**
 * Danh sách Rune phía client (từ
 * ClientboundRuneListPacket). Tách riêng,
 * không import class client, để server nạp
 * an toàn.
 */
public final class ClientRuneState {
    public static volatile List<String> runes =
            List.of();

    private ClientRuneState() {
    }
}
