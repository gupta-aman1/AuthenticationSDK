package com.example.jmd.features.poscan.location

import android.util.Log
import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

sealed interface StateLookup {

    /**
     * @property state one of the State dropdown's own options
     * @property district as India Post names it
     */
    data class Found(val state: StateModel, val district: String, private val places: Set<String>) : StateLookup {

        /** Whether [city] is one of the places that India Post lists for the PIN code. */
        fun covers(city: String): Boolean {
            val name = PinCodeStateFinder.normalized(city)
            return listOfNotNull(name, PinCodeStateFinder.OLD_CITY_NAMES[name])
                .any { wanted -> places.any { " $wanted " in " $it " } }
        }
    }

    /** The post offices of this PIN code are in different states. */
    data class Conflicting(val stateNames: List<String>) : StateLookup

    data object NotFound : StateLookup

    /** Offline, too slow, or a server problem. */
    data object Unavailable : StateLookup
}

/** Finds the state of a PIN code. Answers are kept while the app runs, so a PIN code is asked only once. */
@Singleton
class PinCodeStateFinder @Inject constructor(
    private val api: PostalPinApi,
    states: StateRepository
) {

    private val options = states.getStates().associateBy { stateKey(it.stateName) }

    private val answers = mutableMapOf<String, StateLookup>()
    private val lock = Mutex()

    suspend fun find(pinCode: String): StateLookup {

        if (!isPinCode(pinCode)) return StateLookup.NotFound

        // Holding the lock during the request makes a second caller wait for the same answer.
        return lock.withLock {
            answers[pinCode] ?: ask(pinCode).also {
                if (it is StateLookup.Found || it is StateLookup.Conflicting) answers[pinCode] = it
            }
        }
    }

    private suspend fun ask(pinCode: String): StateLookup = try {
        withTimeoutOrNull(TIMEOUT_MS) { evaluate(api.postOffices(pinCode), pinCode) } ?: StateLookup.Unavailable
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "State lookup failed: ${e.javaClass.simpleName}")
        StateLookup.Unavailable
    }

    private fun evaluate(postOffices: List<PostOffice>, pinCode: String): StateLookup {

        val valid = postOffices.filter {
            it.country.equals("India", ignoreCase = true) && it.pinCode == pinCode && !it.state.isNullOrBlank()
        }
        val names = valid.map(::stateNameOf).distinctBy(::stateKey)
        if (names.size > 1) return StateLookup.Conflicting(names.sorted())

        val state = names.singleOrNull()?.let { options[stateKey(it)] } ?: return StateLookup.NotFound

        return StateLookup.Found(
            state = state,
            district = valid.firstNotNullOfOrNull { it.district }.orEmpty(),
            places = valid.flatMap { listOfNotNull(it.name, it.block, it.district, it.division, it.region) }
                .map(::normalized).toSet()
        )
    }

    /** India Post still lists Ladakh, a union territory since 2019, under Jammu & Kashmir. */
    private fun stateNameOf(office: PostOffice): String =
        if (normalized(office.district.orEmpty()) in LADAKH_DISTRICTS) "Ladakh" else office.state!!.trim()

    companion object {
        private const val TAG = "PoScan"
        private const val TIMEOUT_MS = 10_000L

        private val PIN_CODE = Regex("""[1-9]\d{5}""")
        private val SEPARATORS = Regex("""[^a-z0-9]+""")
        private val LADAKH_DISTRICTS = setOf("leh", "kargil")

        /** Spellings of the service that differ from the dropdown's. */
        private val STATE_SPELLINGS = mapOf(
            "chattisgarh" to "chhattisgarh",
            "pondicherry" to "puducherry",
            "orissa" to "odisha",
            "daman and diu" to "dadra and nagar haveli and daman and diu",
            "dadra and nagar haveli" to "dadra and nagar haveli and daman and diu"
        )

        /** Renamed cities, which the service lists under their old name. */
        internal val OLD_CITY_NAMES = mapOf(
            "prayagraj" to "allahabad",
            "ayodhya" to "faizabad",
            "gurugram" to "gurgaon",
            "bengaluru" to "bangalore",
            "mysuru" to "mysore",
            "hubballi" to "dharwad",
            "puducherry" to "pondicherry"
        )

        /** Indian PIN codes have six digits and never start with 0. */
        fun isPinCode(text: String): Boolean = PIN_CODE.matches(text)

        internal fun normalized(name: String): String = name.lowercase(Locale.ENGLISH)
            .replace("&", " and ")
            .replace(SEPARATORS, " ")
            .trim()

        /** The service says "Andaman & Nicobar", the dropdown "Andaman and Nicobar Islands". */
        internal fun stateKey(name: String): String =
            normalized(name).removeSuffix(" islands").let { STATE_SPELLINGS[it] ?: it }
    }
}
