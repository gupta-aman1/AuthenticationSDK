package com.example.jmd.features.poscan

import com.example.core.states.StateRepository
import com.example.jmd.features.poscan.location.PinCodeStateFinder
import com.example.jmd.features.poscan.location.PostalPinApi
import com.example.jmd.features.poscan.location.StateLookup
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList

/** The replies follow the real service; nothing is sent over the network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PinCodeStateFinderTest {

    private val requests = CopyOnWriteArrayList<String>()

    /** Answers each request with the next reply; the last one repeats. */
    private fun finder(vararg replies: () -> Pair<Int, String>): PinCodeStateFinder {
        requests.clear()
        return finderFor(
            PostalPinApi(HttpClient(OkHttp) {
                engine {
                    addInterceptor { chain ->
                        requests += chain.request().url.toString()
                        val (code, body) = replies[minOf(requests.size, replies.size) - 1]()
                        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                            .code(code).message("").body(body.toResponseBody("application/json".toMediaType())).build()
                    }
                }
            })
        )
    }

    private fun finderFor(api: PostalPinApi) = PinCodeStateFinder(api, StateRepository())

    private fun office(pin: String, state: String, district: String, country: String = "India", name: String = "$district H.O") =
        """{"Name":"$name","Description":null,"BranchType":"Head Post Office","DeliveryStatus":"Delivery","Circle":"$state",
            "District":"$district","Division":"$district","Region":"$district","Block":"NA","State":"$state","Country":"$country","Pincode":"$pin"}"""

    private fun found(vararg offices: String): () -> Pair<Int, String> = {
        200 to """[{"Message":"Number of pincode(s) found:${offices.size}","Status":"Success","PostOffice":[${offices.joinToString()}]}]"""
    }

    private val unknownPin = { 200 to """[{"Message":"No records found","Status":"Error","PostOffice":null}]""" }

    private suspend fun stateOf(pin: String, state: String, district: String) =
        (finder(found(office(pin, state, district))).find(pin) as? StateLookup.Found)?.state?.stateCode

    @Test
    fun `PIN codes select the existing dropdown options`() = runBlocking<Unit> {
        val finder = finder(found(office("208004", "Uttar Pradesh", "Kanpur Nagar"), office("208004", "Uttar Pradesh", "Kanpur Nagar", name = "Railganj")))
        val result = finder.find("208004") as StateLookup.Found

        assertThat(result.state).isSameInstanceAs(StateRepository().getStates().first { it.stateCode == "09" })
        assertThat(result.covers("KANPUR")).isTrue()
        assertThat(result.covers("JAIPUR")).isFalse()
        assertThat(requests).containsExactly("https://api.postalpincode.in/pincode/208004")

        assertThat(stateOf("226001", "Uttar Pradesh", "Lucknow")).isEqualTo("09")
        assertThat(stateOf("302006", "Rajasthan", "Jaipur")).isEqualTo("08")
        assertThat(stateOf("400001", "Maharashtra", "Mumbai")).isEqualTo("27")
    }

    @Test
    fun `different spellings of the service still match`() = runBlocking<Unit> {
        listOf(
            Triple("495004", "Chattisgarh", "Bilaspur") to "22",
            Triple("605001", "Pondicherry", "Pondicherry") to "34",
            Triple("744101", "Andaman & Nicobar", "South Andaman") to "35",
            Triple("396210", "Daman & Diu", "Daman") to "26",
            Triple("190001", "Jammu & Kashmir", "Srinagar") to "01",
            Triple("194101", "Jammu & Kashmir", "Leh") to "38"
        ).forEach { (place, code) ->
            assertWithMessage(place.toString()).that(stateOf(place.first, place.second, place.third)).isEqualTo(code)
        }
    }

    @Test
    fun `a renamed city matches its old name`() = runBlocking<Unit> {
        val result = finder(found(office("211001", "Uttar Pradesh", "Allahabad"))).find("211001") as StateLookup.Found

        assertThat(result.covers("PRAYAGRAJ")).isTrue()
        assertThat(result.covers("BENGALURU")).isFalse()
    }

    @Test
    fun `post offices in different states are never guessed`() = runBlocking<Unit> {
        val finder = finder(found(office("396230", "Gujarat", "Valsad"), office("396230", "Dadra & Nagar Haveli", "Silvassa")))

        assertThat(finder.find("396230")).isEqualTo(StateLookup.Conflicting(listOf("Dadra & Nagar Haveli", "Gujarat")))
    }

    @Test
    fun `nothing is selected without a valid Indian record`() = runBlocking<Unit> {
        listOf(
            unknownPin,
            found(),
            { 200 to "[]" },
            { 200 to """[{"Message":"","Status":"Success","PostOffice":null}]""" },
            found(office("208004", "Bagmati", "Kathmandu", country = "Nepal")),
            found(office("208005", "Uttar Pradesh", "Kanpur Nagar"))
        ).forEach { assertThat(finder(it).find("208004")).isEqualTo(StateLookup.NotFound) }
    }

    @Test
    fun `only six digits are ever sent`() = runBlocking<Unit> {
        val finder = finder(unknownPin)
        listOf("", "20800", "2080045", "008004", "20800A", "208 004", "208004/1").forEach {
            assertThat(finder.find(it)).isEqualTo(StateLookup.NotFound)
        }
        assertThat(requests).isEmpty()
    }

    @Test
    fun `server errors are tried twice, a rate limit once`() = runBlocking<Unit> {
        val jaipur = found(office("302006", "Rajasthan", "Jaipur"))

        assertThat(finder({ 503 to "" }, jaipur).find("302006")).isInstanceOf(StateLookup.Found::class.java)
        assertThat(finder({ 503 to "" }).find("302006")).isEqualTo(StateLookup.Unavailable)
        assertThat(requests).hasSize(2)
        assertThat(finder({ 429 to "" }).find("302006")).isEqualTo(StateLookup.Unavailable)
        assertThat(requests).hasSize(1)
    }

    @Test
    fun `invalid replies are handled`() = runBlocking<Unit> {
        listOf("<html>", "", "{}", """[{"PostOffice":[]}]""").forEach { body ->
            assertThat(finder({ 200 to body }).find("302006")).isEqualTo(StateLookup.Unavailable)
        }
    }

    @Test
    fun `offline is not remembered, so a later scan can succeed`() = runBlocking<Unit> {
        val finder = finder({ throw UnknownHostException() }, found(office("302006", "Rajasthan", "Jaipur")))

        assertThat(finder.find("302006")).isEqualTo(StateLookup.Unavailable)
        assertThat(finder.find("302006")).isInstanceOf(StateLookup.Found::class.java)
    }

    @Test
    fun `a slow service is given up after ten seconds`() = runTest {
        val api = mockk<PostalPinApi> { coEvery { postOffices(any()) } coAnswers { awaitCancellation() } }

        assertThat(finderFor(api).find("302006")).isEqualTo(StateLookup.Unavailable)
        assertThat(currentTime).isEqualTo(10_000)
    }

    @Test
    fun `the same PIN code is requested once, even at the same time`() = runBlocking<Unit> {
        val finder = finder(found(office("302006", "Rajasthan", "Jaipur")))

        List(3) { async { finder.find("302006") } }.awaitAll()
        finder.find("302006")

        assertThat(requests).hasSize(1)
    }
}
