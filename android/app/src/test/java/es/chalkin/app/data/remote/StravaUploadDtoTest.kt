package es.chalkin.app.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class StravaUploadDtoTest {
    @Test
    fun `parses 64-bit strava activity ids`() {
        val response = """
            {"message":"Activity uploaded to Strava successfully",
             "strava_activity_id":21273537716,
             "strava_url":"https://www.strava.com/activities/21273537716"}
        """.trimIndent()
        val dto = Json { ignoreUnknownKeys = true }
            .decodeFromString<StravaUploadDto>(response)
        assertEquals(21_273_537_716L, dto.stravaActivityId)
        assertEquals("https://www.strava.com/activities/21273537716", dto.stravaUrl)
    }
}
