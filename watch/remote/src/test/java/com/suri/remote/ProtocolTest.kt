package com.suri.remote
import org.junit.Assert.*
import org.junit.Test

class ProtocolTest {
    @Test fun allStates() {
        for (i in 0..2) for (j in 0..2) for (m in 0..1) for (e in 0..1) {
            val state = Terminal.parse("S3,UI,$i,$m,$j,$e\n".encodeToByteArray())
            assertEquals(Terminal(i,m==1,j,e==1), state)
        }
    }
    @Test fun ignoreOtherPackets() {
        assertNull(Terminal.parse(ByteArray(17)))
        assertNull(Terminal.parse("S3,UI,9,0,1,1".encodeToByteArray()))
        assertNull(Terminal.parse("S3,TOOL,MAP".encodeToByteArray()))
    }
}
