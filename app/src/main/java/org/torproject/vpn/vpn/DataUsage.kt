package org.torproject.vpn.vpn

import org.torproject.vpn.utils.formatByteRateToBitRate
import org.torproject.vpn.utils.formatBytes

class DataUsage {
    var upstreamData: Long = 0
    var downstreamData: Long = 0
    var upstreamDataPerSec: Long = 0
    var downstreamDataPerSec: Long = 0
    var timeStamp: Long = System.currentTimeMillis()

    val formattedUpstreamData: String
        get() = formatBytes(upstreamData)

    val formattedDownstreamData: String
        get() = formatBytes(downstreamData)

    val formattedUpstreamDataPerSec: String
        get() = formatByteRateToBitRate(upstreamDataPerSec)

    val formattedDownstreamDataPerSec: String
        get() = formatByteRateToBitRate(downstreamDataPerSec)
}