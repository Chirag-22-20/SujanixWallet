package com.sujanix.wallet

import com.sujanix.wallet.data.remote.PayzarkApi
import com.sujanix.wallet.data.remote.PayzarkException
import com.sujanix.wallet.data.remote.paise
import com.sujanix.wallet.data.remote.str
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class PayzarkApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: PayzarkApi

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        api = PayzarkApi(server.url("/").toString(), { "TOKEN" }, { "PZRKDEMO0001" }, debugLogging = false)
    }

    @After fun tearDown() = server.shutdown()

    @Test fun bearer_header_and_balance_parsing() = runTest {
        server.enqueue(MockResponse().setBody("""{"status":true,"agent_id":"PZRKDEMO0001","BALANCE":10000.0}"""))
        val res = api.checkBalance()
        assertEquals(10_000_00L, res.paise("BALANCE"))
        assertEquals("Bearer TOKEN", server.takeRequest().getHeader("Authorization"))
    }

    @Test fun provider_envelope_is_unwrapped() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"status":true,"mock":true,"response":{"status":"SUCCESS","customer_name":"MOCK CUSTOMER","bill_amount":"1250.00","due_date":"2026-12-15","bill_number":"MOCKBILL1"}}""",
            ),
        )
        val bill = api.fetchBill("CESC", "4512300871")
        assertEquals("MOCK CUSTOMER", bill.str("customer_name"))
        assertEquals(1_250_00L, bill.paise("bill_amount"))
    }

    @Test fun provider_failure_becomes_exception() = runTest {
        server.enqueue(
            MockResponse().setBody("""{"status":false,"mock":true,"response":{"status":"FAILURE","message":"Simulated provider failure (mock)"}}"""),
        )
        try {
            api.payBill(kotlinx.serialization.json.JsonObject(emptyMap()))
            fail("expected failure")
        } catch (e: PayzarkException) {
            assertEquals("Simulated provider failure (mock)", e.message)
        }
    }

    @Test fun http_error_carries_msg_and_missing_fields() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(400)
                .setBody("""{"status":false,"MSG":"Missing required fields","missing":["lastname","pincode"]}"""),
        )
        try {
            api.register(kotlinx.serialization.json.JsonObject(emptyMap()))
            fail("expected failure")
        } catch (e: PayzarkException) {
            assertEquals(400, e.httpCode)
            assertEquals(listOf("lastname", "pincode"), e.missing)
        }
    }

    @Test fun agent_id_header_on_kyc_calls() = runTest {
        server.enqueue(MockResponse().setBody("""{"status":true,"kyc":[]}"""))
        api.listKyc()
        assertEquals("PZRKDEMO0001", server.takeRequest().getHeader("AGENT-ID"))
    }

    @Test fun unregistered_login_is_404() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"status":false,"MSG":"AGENT NOT A REGISTERED USER"}"""))
        try {
            api.agentLogin("9000000123")
            fail("expected failure")
        } catch (e: PayzarkException) {
            assertTrue(e.httpCode == 404)
        }
    }
}
