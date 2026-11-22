package smoke;

import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Standard 24-byte KCP segment construction and parsing shared by the smoke suites. */
final class KcpSegment {

    static final int HEADER_SIZE = 24;
    static final byte CMD_PUSH = 81;
    static final byte CMD_ACK = 82;

    private static final int CMD_OFFSET = 4;
    private static final int FRG_OFFSET = 5;
    private static final int WND_OFFSET = 6;
    private static final int TS_OFFSET = 8;
    private static final int SN_OFFSET = 12;
    private static final int UNA_OFFSET = 16;
    private static final int LEN_OFFSET = 20;

    record Header(long conv, int cmd, int frg, int wnd, long ts, long sn, long una, long len) {
    }

    static ByteBuffer push(int conv, int sn, byte[] payload) {
        ByteBuffer buf = ByteBuffer.allocate(HEADER_SIZE + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(conv);
        buf.put(CMD_PUSH);
        buf.put((byte) 0);
        buf.putShort((short) 128);
        buf.putInt((int) (System.currentTimeMillis() & 0xFFFFFFFFL));
        buf.putInt(sn);
        buf.putInt(0);
        buf.putInt(payload.length);
        buf.put(payload);
        buf.flip();
        return buf;
    }

    static Header parse(ByteBuf datagram) {
        int at = datagram.readerIndex();
        if (datagram.readableBytes() < HEADER_SIZE) {
            throw new IllegalArgumentException("datagram shorter than the 24-byte KCP header");
        }
        return new Header(datagram.getUnsignedIntLE(at), datagram.getUnsignedByte(at + CMD_OFFSET),
                datagram.getUnsignedByte(at + FRG_OFFSET), datagram.getUnsignedShortLE(at + WND_OFFSET),
                datagram.getUnsignedIntLE(at + TS_OFFSET), datagram.getUnsignedIntLE(at + SN_OFFSET),
                datagram.getUnsignedIntLE(at + UNA_OFFSET), datagram.getUnsignedIntLE(at + LEN_OFFSET));
    }

    static boolean isAck(ByteBuffer datagram) {
        return datagram.remaining() >= HEADER_SIZE && datagram.get(CMD_OFFSET) == CMD_ACK;
    }

    static int sn(ByteBuffer datagram) {
        return datagram.order(ByteOrder.LITTLE_ENDIAN).getInt(SN_OFFSET);
    }

    private KcpSegment() {
    }
}
