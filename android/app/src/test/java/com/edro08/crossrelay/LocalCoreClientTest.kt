package com.edro08.crossrelay

import com.edro08.crossrelay.core.LocalCoreClient
import com.edro08.crossrelay.core.PeerItem
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

class LocalCoreClientTest {
    private lateinit var server: HttpServer
    private var port: Int = 0
    private lateinit var client: LocalCoreClient

    private var lastMethod: String = ""
    private var lastPath: String = ""
    private var lastBody: String = ""
    private var nextResponseBody: String = "{}"
    private var nextResponseCode: Int = 200

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            lastMethod = exchange.requestMethod
            lastPath = exchange.requestURI.rawPath
            lastBody = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)

            if (lastPath == "/local/v1/events") {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                val sse = buildString {
                    append("event: peer_discovered\n")
                    append("data: {\"id\":\"win-1\",\"name\":\"EDRO08\",\"ip\":\"192.168.0.14\",\"port\":4242}\n\n")
                    append("event: pin_challenge\n")
                    append("data: {\"pinCode\":\"654321\",\"requesterName\":\"EDRO08\"}\n\n")
                    append("data: {\"ok\":true}\n\n")
                }.toByteArray(StandardCharsets.UTF_8)
                exchange.sendResponseHeaders(200, sse.size.toLong())
                exchange.responseBody.use { it.write(sse) }
                return@createContext
            }

            val bytes = nextResponseBody.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(nextResponseCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        client = LocalCoreClient { port }
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun samplePeer() = PeerItem(
        id = "win-id-1",
        name = "EDRO08",
        os = "windows",
        ip = "192.168.0.14",
        port = 4242,
        fingerprint = "sha256:abc",
        isOnline = true,
        isPaired = false,
        isBlocked = false,
        policy = "AskConfirmation",
        dedicatedFolder = ""
    )

    @Test
    fun getTrustedPeers_parsesDeviceNameAliasFingerprintPolicyAndBlocked() = runTest {
        nextResponseBody = JSONArray().apply {
            put(JSONObject().apply {
                put("id", "p1")
                put("deviceName", "EDRO08")
                put("customAlias", "")
                put("os", "windows")
                put("ip", "192.168.0.14")
                put("port", 4242)
                put("certFingerprint", "sha256:111")
                put("isOnline", true)
                put("isBlocked", false)
                put("policy", "AutoAccept")
                put("dedicatedDownloadFolder", "/sdcard/Downloads/PC")
            })
            put(JSONObject().apply {
                put("id", "p2")
                put("deviceName", "Edro-Arch")
                put("customAlias", "Arch Workstation")
                put("os", "linux")
                put("certFingerprint", "sha256:222")
                put("isBlocked", true)
                put("policy", "AskConfirmation")
            })
        }.toString()

        val peers = client.getTrustedPeers()
        assertEquals(2, peers.size)
        assertEquals("EDRO08", peers[0].name)
        assertEquals("sha256:111", peers[0].fingerprint)
        assertEquals("AutoAccept", peers[0].policy)
        assertEquals("/sdcard/Downloads/PC", peers[0].dedicatedFolder)
        assertEquals("Arch Workstation", peers[1].name)
        assertTrue(peers[1].isBlocked)
    }

    @Test
    fun initiatePairing_sendsFlatPeerPayloadWithoutPeerWrapper() = runTest {
        nextResponseBody = """{"status":"awaiting_pin"}"""
        val ok = client.initiatePairing(samplePeer())

        assertTrue(ok)
        assertEquals("POST", lastMethod)
        assertEquals("/local/v1/pair/init", lastPath)
        val sent = JSONObject(lastBody)
        assertFalse(sent.has("peer"))
        assertEquals("win-id-1", sent.getString("id"))
        assertEquals("192.168.0.14", sent.getString("ip"))
        assertEquals(4242, sent.getInt("port"))
        assertEquals("sha256:abc", sent.getString("fingerprint"))
    }

    @Test
    fun verifyPairing_sendsTargetObjectAndPin() = runTest {
        nextResponseBody = """{"id":"win-id-1"}"""
        val ok = client.verifyPairing(samplePeer(), "123456")

        assertTrue(ok)
        assertEquals("POST", lastMethod)
        assertEquals("/local/v1/pair/verify", lastPath)
        val sent = JSONObject(lastBody)
        assertFalse(sent.has("peer"))
        assertTrue(sent.has("target"))
        assertEquals("123456", sent.getString("pin"))
        assertEquals("192.168.0.14", sent.getJSONObject("target").getString("ip"))
    }

    @Test
    fun sendFiles_sendsTargetObjectAndFilePathsArray() = runTest {
        nextResponseBody = """{"status":"queued"}"""
        val paths = listOf("/storage/emulated/0/Download/a.jpg", "/storage/emulated/0/Download/b.pdf")
        val ok = client.sendFiles(samplePeer(), paths)

        assertTrue(ok)
        assertEquals("POST", lastMethod)
        assertEquals("/local/v1/send", lastPath)
        val sent = JSONObject(lastBody)
        assertFalse(sent.has("peer"))
        assertEquals("win-id-1", sent.getJSONObject("target").getString("id"))
        val sentPaths = sent.getJSONArray("filePaths")
        assertEquals(2, sentPaths.length())
        assertEquals(paths[0], sentPaths.getString(0))
        assertEquals(paths[1], sentPaths.getString(1))
    }

    @Test
    fun deleteTrustedPeer_sendsDeleteRequestWithEncodedId() = runTest {
        nextResponseBody = """{"status":"ok"}"""
        val ok = client.deleteTrustedPeer("peer/id 1")

        assertTrue(ok)
        assertEquals("DELETE", lastMethod)
        assertEquals("/local/v1/trusted/peer%2Fid+1", lastPath)
    }

    @Test
    fun setPeerBlockedAndUpdateTrustedPeer_sendExpectedPayloads() = runTest {
        nextResponseBody = """{"status":"ok"}"""
        assertTrue(client.setPeerBlocked("p1", true))
        assertEquals("/local/v1/trusted/block", lastPath)
        val blockJson = JSONObject(lastBody)
        assertEquals("p1", blockJson.getString("id"))
        assertTrue(blockJson.getBoolean("blocked"))

        assertTrue(client.updateTrustedPeer("p1", "Mi PC", "AutoAccept", "/sdcard/PC"))
        assertEquals("/local/v1/trusted/update", lastPath)
        val updJson = JSONObject(lastBody)
        assertEquals("p1", updJson.getString("id"))
        assertEquals("Mi PC", updJson.getString("customAlias"))
        assertEquals("AutoAccept", updJson.getString("policy"))
        assertEquals("/sdcard/PC", updJson.getString("dedicatedDownloadFolder"))
    }

    @Test
    fun probePeer_parsesPeerResponse() = runTest {
        nextResponseBody = """{"id":"lin-1","name":"Edro-Arch","os":"linux","ip":"169.254.57.128","port":4242,"fingerprint":"sha256:zzz","isPaired":true}"""
        val peer = client.probePeer("169.254.57.128", 4242)

        assertNotNull(peer)
        assertEquals("/local/v1/peers/probe", lastPath)
        assertEquals("lin-1", peer!!.id)
        assertEquals("Edro-Arch", peer.name)
        assertEquals("linux", peer.os)
        assertTrue(peer.isPaired)
    }

    @Test
    fun streamEvents_parsesSseEventsAndResetsEventType() = runTest {
        val received = mutableListOf<Pair<String, JSONObject>>()
        client.streamEvents { eventType, data ->
            received.add(eventType to data)
        }

        assertEquals(3, received.size)
        assertEquals("peer_discovered", received[0].first)
        assertEquals("EDRO08", received[0].second.getString("name"))
        assertEquals("pin_challenge", received[1].first)
        assertEquals("654321", received[1].second.getString("pinCode"))
        assertEquals("message", received[2].first)
        assertTrue(received[2].second.getBoolean("ok"))
    }
}
