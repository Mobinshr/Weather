package com.example.weather

internal const val LIVE_LOCATION_MAX_AGE_NANOS = 30_000_000_000L

/**
 * BigDataCloud's free client endpoint requires coordinates obtained from the calling
 * device at the time of the request. A cached provider fix predating the request is rejected.
 */
internal fun isFreshLocationFix(
    locationElapsedRealtimeNanos: Long,
    requestStartedElapsedRealtimeNanos: Long,
    nowElapsedRealtimeNanos: Long
): Boolean {
    if (locationElapsedRealtimeNanos <= 0L) return false
    if (requestStartedElapsedRealtimeNanos < 0L || nowElapsedRealtimeNanos < 0L) return false
    if (locationElapsedRealtimeNanos < requestStartedElapsedRealtimeNanos) return false
    if (locationElapsedRealtimeNanos > nowElapsedRealtimeNanos) return false
    return nowElapsedRealtimeNanos - locationElapsedRealtimeNanos <= LIVE_LOCATION_MAX_AGE_NANOS
}
