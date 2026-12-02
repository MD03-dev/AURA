package com.aura.app

import com.aura.app.data.ProviderCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderCatalogTest {
    @Test
    fun providerIdsAreUnique() {
        val ids = ProviderCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun allBuiltInProfilesHaveModelsAndHttpsEndpoints() {
        ProviderCatalog.all.forEach { profile ->
            assertTrue("${profile.id} model is blank", profile.model.isNotBlank())
            assertTrue("${profile.id} endpoint is not HTTPS", profile.endpoint.startsWith("https://"))
        }
    }

    @Test
    fun unknownProviderFallsBackToOpenAi() {
        assertEquals("openai", ProviderCatalog.byId("not-a-provider").id)
    }

    @Test
    fun customProviderIsAvailable() {
        assertFalse(ProviderCatalog.all.none { it.id == "custom" })
    }
}
