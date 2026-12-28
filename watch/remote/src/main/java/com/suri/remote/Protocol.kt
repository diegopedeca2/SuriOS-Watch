package com.suri.remote

data class Terminal(val active: Int, val menu: Boolean, val selection: Int, val eco: Boolean) {
    val label: String get() = (if (menu) "MENÚ · " else "") + tools[if (menu) selection else active]
    companion object {
        val tools = listOf("RADAR", "MAP", "PRS")
        private val pattern = Regex("S3,UI,([0-2]),([01]),([0-2]),([01])")
        fun parse(bytes: ByteArray): Terminal? {
            if (bytes.size !in 13..16) return null
            val v = pattern.matchEntire(bytes.decodeToString().trim())?.groupValues ?: return null
            return Terminal(v[1].toInt(), v[2]=="1", v[3].toInt(), v[4]=="1")
        }
    }
}
