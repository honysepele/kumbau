package net.hybridyaksa.kumbau

/**
 * No-host-root policy.
 *
 * Kumbau must not probe, launch, or request the Android device's su binary.
 * This compatibility facade keeps older UI callers working while reporting
 * that device-level performance controls are unavailable in non-root mode.
 */
object RootGameBooster {
    data class State(
        val rootAvailable: Boolean = false,
        val performanceMode: Boolean = false,
        val message: String = "Game Booster tingkat perangkat tidak digunakan. HP tetap non-root; kontrol performa root dinonaktifkan."
    )

    fun inspect(): State = State()

    fun setPerformanceMode(enabled: Boolean): Result<State> = Result.failure(
        UnsupportedOperationException(
            "Kontrol performa tingkat perangkat memerlukan hak sistem. Kumbau tidak menjalankan su dan tidak me-root HP."
        )
    )
}
