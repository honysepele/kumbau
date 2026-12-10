package net.hybridyaksa.kumbau.vpn

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal, allocation-light IPv4/UDP/DNS handling for the tun interface.
 * Only what the DNS-only VPN loop needs: parse an inbound query packet,
 * and build outbound IPv4/UDP response packets back to the original client.
 */
object DnsPacketParser {

    data class ParsedQuery(
        val srcAddr: ByteArray,   // client IP (will become response dest)
        val dstAddr: ByteArray,   // tun IP (will become response src)
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val ipIdent: Int
    )

    fun parseIpv4Udp(packet: ByteArray): ParsedQuery? {
        if (packet.isEmpty()) return null
        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return null // IPv6 not handled by this minimal engine

        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (packet.size < ihl + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val srcAddr = packet.copyOfRange(12, 16)
        val dstAddr = packet.copyOfRange(16, 20)
        val ipIdent = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)

        val udpOffset = ihl
        val srcPort = ((packet[udpOffset].toInt() and 0xFF) shl 8) or (packet[udpOffset + 1].toInt() and 0xFF)
        val dstPort = ((packet[udpOffset + 2].toInt() and 0xFF) shl 8) or (packet[udpOffset + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLen = ((packet[udpOffset + 4].toInt() and 0xFF) shl 8) or (packet[udpOffset + 5].toInt() and 0xFF)
        val payloadOffset = udpOffset + 8
        val payloadLen = (udpLen - 8).coerceAtLeast(0).coerceAtMost(packet.size - payloadOffset)
        if (payloadLen <= 0) return null

        val dnsPayload = packet.copyOfRange(payloadOffset, payloadOffset + payloadLen)
        return ParsedQuery(srcAddr, dstAddr, srcPort, dstPort, dnsPayload, ipIdent)
    }

    /** Reads the QNAME of the first question in a DNS message. */
    fun extractQueryName(dns: ByteArray): String? {
        if (dns.size < 12) return null
        var pos = 12
        val labels = StringBuilder()
        while (pos < dns.size) {
            val len = dns[pos].toInt() and 0xFF
            if (len == 0) break
            if (len and 0xC0 == 0xC0) break // compression pointer, not expected in a question section
            pos++
            if (pos + len > dns.size) return null
            if (labels.isNotEmpty()) labels.append('.')
            labels.append(String(dns, pos, len, Charsets.US_ASCII))
            pos += len
        }
        return if (labels.isEmpty()) null else labels.toString()
    }

    /** Builds a DNS SERVFAIL response preserving the original question. */
    fun buildServFailResponse(query: ParsedQuery): ByteArray {
        val request = query.dnsPayload
        if (request.size < 12) return wrapResponse(query, request)
        val qEnd = findQuestionEnd(request)
        val questionEnd = qEnd.coerceIn(12, request.size)
        val header = request.copyOfRange(0, 12)
        header[2] = ((request[2].toInt() and 0x7F) or 0x80).toByte() // QR=1
        header[3] = ((request[3].toInt() and 0xF0) or 0x80 or 0x02).toByte() // RA=1, SERVFAIL
        header[6] = 0
        header[7] = 0
        header[8] = 0
        header[9] = 0
        header[10] = 0
        header[11] = 0
        return wrapResponse(query, header + request.copyOfRange(12, questionEnd))
    }

    /** Builds a full IPv4/UDP response packet carrying an NXDOMAIN-style 0.0.0.0 A record. */
    fun buildBlockedResponse(query: ParsedQuery): ByteArray {
        val answerDns = buildAnswerDns(query.dnsPayload)
        return wrapResponse(query, answerDns)
    }

    private fun buildAnswerDns(requestDns: ByteArray): ByteArray {
        // Reply with an A-record sinkhole only for A questions. Returning an A
        // record to an AAAA query can confuse IPv6-first apps and game clients.
        val header = requestDns.copyOfRange(0, 12)
        header[2] = (0x81).toByte() // QR=1, preserve RD
        header[3] = (0x80).toByte() // RA=1, NOERROR
        val qEnd = findQuestionEnd(requestDns)
        val question = requestDns.copyOfRange(12, qEnd)
        val qTypeOffset = qEnd - 4
        val qType = if (qTypeOffset >= 12 && qTypeOffset + 1 < requestDns.size) {
            ((requestDns[qTypeOffset].toInt() and 0xFF) shl 8) or
                (requestDns[qTypeOffset + 1].toInt() and 0xFF)
        } else 0

        if (qType == 1) {
            header[6] = 0x00
            header[7] = 0x01 // ANCOUNT = 1 for A
            val answer = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN).apply {
                putShort(0xC00C.toShort())
                putShort(1)       // TYPE A
                putShort(1)       // CLASS IN
                putInt(60)        // TTL
                putShort(4)       // RDLENGTH
                put(byteArrayOf(0, 0, 0, 0))
            }.array()
            return header + question + answer
        }

        // NODATA for AAAA and other record types; let the resolver retry A if needed.
        header[6] = 0x00
        header[7] = 0x00
        return header + question
    }

    private fun findQuestionEnd(dns: ByteArray): Int {
        var pos = 12
        while (pos < dns.size) {
            val len = dns[pos].toInt() and 0xFF
            pos++
            if (len == 0) break
            pos += len
        }
        return (pos + 4).coerceAtMost(dns.size) // + QTYPE(2) + QCLASS(2)
    }

    /** Wraps an arbitrary DNS answer payload (e.g. from upstream) back into an IPv4/UDP packet to the original client. */
    fun wrapResponse(query: ParsedQuery, dnsAnswer: ByteArray): ByteArray {
        val udpLen = 8 + dnsAnswer.size
        val totalLen = 20 + udpLen

        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.BIG_ENDIAN)

        // --- IPv4 header ---
        buf.put((0x45).toByte())           // version 4, IHL 5
        buf.put(0)                          // DSCP/ECN
        buf.putShort(totalLen.toShort())    // total length
        buf.putShort(query.ipIdent.toShort())
        buf.putShort(0x4000.toShort())      // flags: Don't Fragment
        buf.put(64.toByte())                // TTL
        buf.put(17.toByte())                // protocol UDP
        buf.putShort(0)                     // checksum placeholder
        buf.put(query.dstAddr)              // src = tun address (we are the "DNS server")
        buf.put(query.srcAddr)              // dst = original client

        // --- UDP header ---
        buf.putShort(53.toShort())          // src port
        buf.putShort(query.srcPort.toShort())
        buf.putShort(udpLen.toShort())
        buf.putShort(0)                     // checksum (0 = unused, valid for IPv4)

        buf.put(dnsAnswer)

        val packet = buf.array()
        writeIpv4Checksum(packet)
        return packet
    }

    private fun writeIpv4Checksum(packet: ByteArray) {
        var sum = 0
        var i = 0
        while (i < 20) {
            val word = ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        val checksum = sum.inv() and 0xFFFF
        packet[10] = ((checksum shr 8) and 0xFF).toByte()
        packet[11] = (checksum and 0xFF).toByte()
    }
}
