package com.aura.app

import com.aura.app.ai.validateHttpsEndpoint
import org.junit.Assert.assertThrows
import org.junit.Test

class EndpointPolicyTest {
    @Test
    fun acceptsHttpsEndpoint() {
        validateHttpsEndpoint("https://api.example.com/v1/chat/completions")
    }

    @Test
    fun rejectsHttpEndpoint() {
        assertThrows(IllegalArgumentException::class.java) {
            validateHttpsEndpoint("http://api.example.com/v1/chat/completions")
        }
    }

    @Test
    fun rejectsEndpointWithEmbeddedCredentials() {
        assertThrows(IllegalArgumentException::class.java) {
            validateHttpsEndpoint("https://user:password@api.example.com/v1")
        }
    }

    @Test
    fun rejectsEndpointWithFragment() {
        assertThrows(IllegalArgumentException::class.java) {
            validateHttpsEndpoint("https://api.example.com/v1#fragment")
        }
    }

    @Test
    fun rejectsMalformedEndpoint() {
        assertThrows(IllegalArgumentException::class.java) {
            validateHttpsEndpoint("not a url")
        }
    }
}
