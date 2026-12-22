package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class UpdateReleaseTest {
    private val digest = "268802b01275749c5143c0dd8eab00296b162fc84e8f3e1ec1cada5c9471fafb"
    private val name = "RegistroBebe.apk"
    private val url = "https://github.com/MartinG94/app-registro-bebe/releases/download/v0.1.10/RegistroBebe.apk"
    private val asset = """{"name":"$name","state":"uploaded","browser_download_url":"$url","size":8842820,"digest":"sha256:$digest"}"""
    private val metadata = """{"tag_name":"v0.1.10","draft":false,"prerelease":false,"extra":"ignored",
        "assets":[$asset,{"name":"notes.txt","state":"uploaded","size":4,"browser_download_url":"https://example.org"}]}"""
    private val installed = AppIdentity(OFFICIAL_PACKAGE, 8, "0.1.8", RELEASE_SIGNER)
    private val apk = installed.copy(code = 10, version = "0.1.10")

    private fun publication(version: String, code: Int): String =
        metadata.replace("v0.1.10", "v$version").replace("\"name\":\"$name\"",
            "\"name\":\"$name\",\"label\":\"$name · compilación $code\"")

    private fun current(code: Int, version: String = "0.1.$code") =
        installed.copy(code = code.toLong(), version = version)

    @Test fun compareNumericCodesIncludingSkippedReleases() {
        val release = parseRelease(metadata)
        assertEquals("0.1.10", release.version)
        assertEquals(url, release.url)
        assertEquals(digest, release.sha256)
        assertTrue(release.newerThan(installed))
        assertTrue(release.newerThan(current(9)))
        assertFalse(release.newerThan(apk))
        assertFalse(release.newerThan(current(11)))
        release.verifyIdentity(installed, apk)
    }

    @Test fun transitionReleaseStillWorksWithOldTagAndUnlabeledReleases() {
        val transition = parseRelease(publication("0.1.20", 20))
        assertEquals(20, transition.code)
        assertEquals("0.1.20", transition.version)
        transition.verifyIdentity(current(19), current(20))
        assertEquals(transition, parseRelease(metadata.replace("v0.1.10", "v0.1.20")))
        val old = metadata.replace("\"state\":", "\"label\":null,\"state\":")
        assertEquals(parseRelease(metadata), parseRelease(old))
        assertThrows(UpdateFailure::class.java) { parseRelease(publication("0.1.20", 21)) }
    }

    @Test fun acceptsMinorMajorAndPatchChangesAcrossSkippedBuilds() {
        var previous = current(20)
        for ((version, code) in listOf("0.2.0" to 23, "1.0.0" to 30, "1.0.1" to 34,
            "1.0.9" to 48, "1.0.10" to 49, "1.10.0" to 59, "2.0.0" to 61, "10.0.0" to 95)) {
            val release = parseRelease(publication(version, code))
            val target = current(code, version)
            assertEquals(version, release.version)
            assertEquals(code, release.code)
            assertEquals(url.replace("0.1.10", version), release.url)
            assertTrue(release.newerThan(previous))
            assertFalse(release.newerThan(target))
            release.verifyIdentity(previous, target)
            release.verifyIdentity(current(20), target)
            previous = target
        }
        assertFalse(parseRelease(publication("1.0.0", 30)).newerThan(previous))
    }

    @Test fun requiresStableCanonicalTagAndIndependentBuildCode() {
        val valid = publication("1.0.0", 30)
        for (tag in listOf("1.0.0", "V1.0.0", "v1.0", "v1.0.0.0", "v01.0.0", "v1.02.0",
            "v1.0.00", "v1.-1.0", "v1.0.+2", "v1.0.0-rc.1", "v1.0.0+30", "v1.0.0 ",
            "v2147483648.0.0", "v1.2147483648.0", "v1.0.2147483648")) {
            assertThrows(UpdateFailure::class.java) { parseRelease(valid.replace("v1.0.0", tag)) }
        }
        for (code in listOf("", "0", "-1", "030", "30.0", "30 ", "2147483648")) {
            assertThrows(UpdateFailure::class.java) { parseRelease(valid.replace("compilación 30", "compilación $code")) }
        }
        for (body in listOf(metadata.replace("v0.1.10", "v1.0.0"),
            valid.replace("\"$name · compilación 30\"", "null"),
            valid.replace("/v1.0.0/", "/v1.0.1/"), valid.replace("compilación", "versión"),
            valid.replace("\"prerelease\":false", "\"prerelease\":true"))) {
            assertThrows(UpdateFailure::class.java) { parseRelease(body) }
        }
    }

    @Test fun rejectsContradictoryOrderingAndSignedPackageMismatch() {
        val release = parseRelease(publication("1.0.0", 30))
        for (existing in listOf(current(30), current(31), current(29, "1.0.1"), current(29, "1.0.0"),
            current(31, "1.0.0"), current(29, "1.0-beta"))) {
            assertThrows(UpdateFailure::class.java) { release.newerThan(existing) }
        }
        val target = current(30, "1.0.0")
        for (wrong in listOf(current(31, "1.0.0"), current(30, "1.0.1"), current(30),
            target.copy(id = "$OFFICIAL_PACKAGE.debug"), target.copy(signer = digest))) {
            assertThrows(UpdateFailure::class.java) { release.verifyIdentity(current(20), wrong) }
        }
    }

    @Test fun rejectInvalidUnstableAndAmbiguousReleases() {
        for (body in listOf("", "[]", "{}", "<html/>", metadata.replace("false", "true"),
            metadata.replace("\"prerelease\":false", "\"prerelease\":true"),
            metadata.replace("\"draft\":false", "\"draft\":true"),
            metadata.replace("v0.1.10", "v0.1.10-rc"), metadata.replace("v0.1.10", "v0.1.01"),
            metadata.replace("v0.1.10", "v0.1.2147483648"),
            metadata.replace("uploaded", "new"), metadata.replace(name, "fake.apk"),
            metadata.replace("$asset,", ""), metadata.replace(asset, "$asset,$asset"),
            metadata.replace(url, url.replace("0.1.10", "0.1.9")),
            metadata.replace("github.com", "github.com.example.org"),
            metadata.replace("8842820", "0"), metadata.replace("8842820", "999999999"),
            metadata.replace(digest, "deadbeef"), metadata.replace("sha256:", "sha1:"),
            metadata.replace("\"sha256:$digest\"", "null"))) {
            assertThrows(UpdateFailure::class.java) { parseRelease(body) }
        }
    }

    @Test fun redirectsMustUseHttpsAndKnownGitHubHosts() {
        assertTrue(allowedAssetUrl(URI(url)))
        assertTrue(allowedAssetUrl(URI("https://release-assets.githubusercontent.com/asset?example=1")))
        for (invalid in listOf("http://github.com/file", "file:///data/local/tmp/app.apk",
            "https://github.com.evil.invalid/a", "https://github.com@example.com/file",
            "https://name@github.com/file", "https://github.com:8080/a", "https://example.org/app.apk")) {
            assertFalse(allowedAssetUrl(URI(invalid)))
        }
    }

    @Test fun verifyExactBytesAndPropagateCancellation() {
        val release = AppRelease(StableVersion(1, 0, 0), 30, 3,
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        val output = ByteArrayOutputStream()
        var last = 0
        release.checkBytes("abc".byteInputStream(), output) { last = it }
        assertEquals(100, last)
        assertEquals("abc", output.toString())
        for (invalid in listOf("", "ab", "abb", "abcd")) {
            assertThrows(UpdateFailure::class.java) { release.checkBytes(invalid.byteInputStream()) }
        }
        assertThrows(CancellationException::class.java) {
            release.checkBytes("abc".byteInputStream()) { throw CancellationException() }
        }
    }

    @Test fun onlyAnOfficialInstallationCanCheckForUpdates() {
        installed.requireOfficial()
        assertThrows(UpdateFailure::class.java) { installed.copy(id = "$OFFICIAL_PACKAGE.debug").requireOfficial() }
        assertThrows(UpdateFailure::class.java) { installed.copy(signer = digest).requireOfficial() }
    }

    @Test fun refuseReplacementsWithWrongPackageCertificateOrVersion() {
        val release = parseRelease(metadata)
        for (wrong in listOf(apk.copy(id = "com.other"), apk.copy(signer = digest), apk.copy(code = 9),
            apk.copy(version = "0.1.9"), apk.copy(code = 11))) {
            assertThrows(UpdateFailure::class.java) { release.verifyIdentity(installed, wrong) }
        }
        assertThrows(UpdateFailure::class.java) { release.verifyIdentity(apk, apk) }
        assertThrows(UpdateFailure::class.java) { release.verifyIdentity(installed.copy(code = 11), apk) }
        assertThrows(UpdateFailure::class.java) {
            release.verifyIdentity(installed.copy(signer = digest), apk.copy(signer = digest))
        }
    }
}
