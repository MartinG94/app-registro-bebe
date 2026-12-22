package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import javax.crypto.BadPaddingException
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    private val password = "prueba áñ con espacios".toCharArray()
    private val photo = "foto simulada confidencial".encodeToByteArray()
    private val imageId = UUID.randomUUID().toString()
    private val slot = reference(180_002)
    private val date = slot.from + 100 * MINUTE
    private val diaper = Care(Kind.DIAPER, slot.from + 50 * MINUTE, detail = "Ambos",
        color = "Verde", consistency = "Blanda", note = "Detalle privado", consult = true, photoId = imageId)
    private val journal = Journal(slot.key, profile = Profile("Perfil privado", "2024-01-05", 80, 90, true, 7))
        .record(Care(Kind.BOTTLE, slot.from, slot.from + MINUTE, "Materna", 60, slot = slot.key))
        .record(Care(Kind.PUMP, slot.from + MINUTE, detail = "Ambos", ml = 0))
        .record(diaper)
        .skip(reference(slot.key + 1), pump = false)
        .skip(reference(slot.key + 1), pump = true)

    private fun encode(data: Journal = journal, secret: CharArray = password): ByteArray {
        val out = ByteArrayOutputStream()
        data.writeBackup(out, secret, date) { id -> check(id == imageId); photo }
        return out.toByteArray()
    }

    @Test fun roundTripIncludesProfileSettingsPlanEventsFlagsAndPhotos() {
        val bytes = encode()
        assertEquals(11, bytes[4].toInt())
        val text = bytes.toString(Charsets.ISO_8859_1)
        for (value in listOf("Perfil privado", "Detalle privado", imageId, photo.decodeToString())) {
            assertFalse(text.contains(value))
        }
        assertFalse(bytes.contentEquals(encode()))
        val result = readBackup(bytes.inputStream(), password) { id, image ->
            assertArrayEquals(photo, image)
            id
        }
        assertEquals(date, result.createdAt)
        assertEquals(journal, result.journal)
        assertEquals(journal.plan(), result.journal.plan())
        assertEquals(1, result.photoCount)
    }

    @Test fun invalidPasswordDoesNotExposeRecords() {
        val input = encode().inputStream()
        assertThrows(BadPaddingException::class.java) {
            readBackup(input, "otra-clave".toCharArray()) { _, _ -> error("No debe crear fotos") }
        }
    }

    @Test fun tamperedPhotoFailsAuthenticationBeforeStaging() {
        val bytes = encode(journal.copy(events = listOf(diaper)))
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertThrows(BadPaddingException::class.java) {
            readBackup(bytes.inputStream(), password) { _, _ -> error("No debe crear fotos") }
        }
    }

    @Test fun invalidVersionsLengthsAndFilesFailClosed() {
        val bytes = encode()
        fun read(value: ByteArray) = readBackup(value.inputStream(), password) { id, _ -> id }
        assertThrows(UnknownBackupVersion::class.java) { read(bytes.clone().apply { this[4] = 12 }) }
        assertThrows(InvalidBackupFile::class.java) { read("not a backup".encodeToByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { read(bytes.clone().apply { this[29] = 127 }) }
        assertThrows(IllegalArgumentException::class.java) { read(bytes + 42.toByte()) }
    }

    @Test fun restoresVersionTenWithDefaultHomeAndRetainsAgendaAndHiddenFeatures() {
        val bytes = java.util.Base64.getDecoder().decode(
            "UkJCSwpKUS4zTje25VhIwOE4YW0zrVSd5crPkKUAAAG8lqk1F4N4hEcrHNCCAJGpqh8Q+hHf1IuKZqK8Zn+VVdJsuDdB5rH7" +
            "Fl6TUPu8avmE0fFfnsPJJGiZ7SNLol3xYK0Jg8EsawBGzQ9D1RHtgKG4PTQnIcYF9yL8ILpHxkpe88b1/r+JdgHR6+l9TyTx" +
            "zNKLVlGCmldyW1JnNJlaZBqVgRvcpj0wouXiqvyo3xBoUSyDfNnBEzU3ClGlUwrC7j+8ztCYygbDiyx3fCMAFAn2xAjsNG07" +
            "b88xueA9Gg+ZKeHbKaDs/K6blzT99I3Mkt5cqN7xxHq0oRDD0Y+BgCcSenx3q95VulvmPCRxFJK7xWdKqHcAfH6JT7/Yuc1z" +
            "peXrpi+MTn2+ytomq2kTOgmYut0Yi9I+HUIk2sVqpg5UDnd2wYYNDIvVNxIk0j0YxcgP5wSOWh9lJ6BWonIsBJf6jc4n7oZ7" +
            "A++gsR3dTmE8oJE0Kxp+zCi4P7R8xOBNsTJEwC6HC5QHKEBMWs2PTjSJ3cZ8Gv2rbLryJF0g+dxoTIyxLnwsRAmalBB7WQ4T" +
            "UVLMEuPdVW1F++4Yp8HMEAK83ubGTQstGrX0ybZTsMBOrhbWOozOIxmlf4mjAAABL1Titpoz0VM59/wxK4V+sHUe3f4Ga+hx" +
            "4GMCVCQAJU7bKxUYT1TAf/mMy6InKm8CmwyLQykgGm5hgd7lDb60yvLM1EJGFTGEmyf3zRsxoZnYsquHQ2KzYavIyU09rEE9" +
            "3GpsHun29/VzVDEKSLurdxvdYq2JRtys3XSAQjI34RfWzEM+6xIZnA5SVRKuR8DNnUoU14UnoMFmvNnsC8M0KM1GvXdEBqsd" +
            "dOaiXLtVNru/ehVRtUtYSA92anqb++vCkMhkEWKGe8qlXP6SF+BHJpZ3r36VJ7+1yneQZJV2EH1UVr2QF/x8i/XdkkzZ5lWv" +
            "otKGyrc6LPpmxSX7pKtkmGp1ZB0p1kI9tGI275bUyDtSEnpme5eYdp2xxPTiNVTeqOrS4TCY05v00c7bLliorg=="
        )
        val old = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin archivos") }.journal
        assertEquals("Control", old.appointments.single().title)
        assertEquals(setOf(Feature.AGENDA, Feature.PUMP), old.features.hidden)
        assertEquals(HomeLayout(), old.profile.home)
    }

    @Test fun homePreferencesRoundTripWithHiddenFeaturesAndAttachments() {
        val layout = HomeLayout(order = HomeSection.entries.reversed(), hidden = setOf(HomeSection.SLEEP),
            favorites = listOf(HomeAction.DIAPER, HomeAction.AGENDA))
        val data = journal.withHome(layout).withFeatures(Features(setOf(Feature.AGENDA)))
        val restored = readBackup(encode(data).inputStream(), password) { id, _ -> id }.journal
        assertEquals(data, restored)
        assertEquals(layout, restored.withFeatures(Features()).profile.home)
    }

    @Test fun explicitlyEmptyFavoritesSurviveBackupAndDuplicateShortcutsAreRejected() {
        val empty = journal.withHome(HomeLayout(favorites = emptyList()))
        val restored = readBackup(encode(empty).inputStream(), password) { id, _ -> id }.journal
        assertTrue(restored.profile.home.favorites.isEmpty())
        val duplicate = HomeLayout(favorites = listOf(HomeAction.SLEEP, HomeAction.SLEEP))
        assertThrows(IllegalArgumentException::class.java) { encode(journal.withHome(duplicate)) }
    }

    @Test fun restoresVersionNineWithHealthAndNoAgenda() {
        // Synthetic export made by 0.1.18, before the medical agenda existed.
        val bytes = Base64.getDecoder().decode(
            "UkJCSwkd2F1Ig+FYisXiBfEbbVlyknQF9waHmWEAAAGFENl21TBX8YGE9jvkChcgzsw84OyP8i9nS6AexjMD9TL3b5z8SBCt" +
            "l6yj9y+Myw7crU0BCuaudrG7J5qcdSt/rm+LojaYuoVzW8Y6L+aL7UkIA03sVvryT9G7C26L4gNg9SbHRM5062zyWbLuuzaP" +
            "iRyojp37L5EdjfgJ1ekihRpGCQLsM1Kw0hsNd4MaCOLrfrPqDIJZPAqhzEcHnDy69ZGc2JcsCvSpyCLnoaYmkaxKRHVCG1OH" +
            "hOBWS8wzCFPCrzyIgY4uG5CkIxST72wfB8jVwTtSM4UcyZNBpMyYhIkygdz6rqYpJ41G0YQXHLCV9QmTg4RAdYqVqD3DoSCK" +
            "Xk7YZi9oFmTg0ahFeimnxaxVPACO/0MY00Cpbs43LtlSUZdFTJHjDdB/QDvjwobQjGVCfA00ce8hDUbr9m72FnlOmUAVLSQD" +
            "yMi9O0b2H5/ZswO6E+2qcUZzvp+Faudtfjf4/CiqQ1/gz50pOMuNBLMl9LEgwXSdYPNAa7VmRUjuIaDwGUcAAAHMiQ5dM+GH" +
            "/iZ5Qh6+2VYcHwtFfTjhO1wq4Ybk7dwwkJ8Nc2lrjYMfXtK+xIzMunqo+qGlUTQCCSoGI6rgYUz02jkg1i6CWwqj4xGwt1Tr" +
            "FpMWdZuljLzo1pFrjVco089Zqd9pmAsFGq7gmJ4szTEYA2yIw2Z+2bSC7CG+D4aLaSz4YtCGpPrWLMpp/cLeF4SJqz4c6zCG" +
            "SVVy8MfLNcN44ATf6Zu8h9p6Wsq7Hntz1HI1Ijb9H1+H/lhMRP0u7YqtAme94bYb6ygx1Ve93Xa75h5UuOoTB9545zh4X4Rv" +
            "4uEGQe9gj5SqISW0VvEvBnk5+A7nCQzkbA9B6Qidw062DCXqeIGrrHCmeQY5YukglQL8qrU43bNy8bDKluGr/LMKJDK3oKyn" +
            "/d4BUYom0GBdr4VgUHNE4PVgFyy8b8RVJSttzBLsjUKp1F/YaqQvAAKaUQL6uBuCQhvZo9n4S3NLG5QhFBZVlZZ70NIRMj2b" +
            "7UTUW2WzhgPibYL9XVVIQP2nzcTR6OH0YbeUtq8wHBRVlczJTbWWkcP9iXpzcwV1ZZCy938xA9/RfGahrmd3T5SH+ErkAB22" +
            "m67+vyBlsfr4JDF9L3dKsReCWQJu5Q=="
        )
        val old = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin archivos") }.journal
        assertEquals(Kind.HEALTH, old.events.single().kind)
        assertFalse(Feature.HEALTH in old.features)
        assertTrue(Feature.AGENDA in old.features)
        assertTrue(old.appointments.isEmpty() && old.professionals.isEmpty())
    }

    @Test fun existingDiariesHaveRemindersOffAndEmptyJournalCanMove() {
        val old = Json.decodeFromString<Journal>("""{"firstSlot":180002,"profile":{"name":"Bebé"}}""")
        assertEquals(0, old.profile.backupDays)
        assertFalse(old.profile.sleepNotice)
        assertEquals(Features(), old.features)
        assertNull(old.sleep)
        assertEquals(old, readBackup(encode(old).inputStream(), password) { id, _ -> id }.journal)
    }

    @Test fun hiddenRecordsAndPhotosAreStillBackedUpAndCanBeShownAgain() {
        val hidden = journal.withFeatures(Features(setOf(Feature.DIAPER, Feature.PUMP, Feature.PLAN)))
        val restored = readBackup(encode(hidden).inputStream(), password) { id, image ->
            assertArrayEquals(photo, image)
            id
        }.journal
        assertEquals(hidden, restored)
        assertTrue(Kind.DIAPER.title in restored.historyFilters)
        assertEquals(journal.events, restored.events)
        assertEquals(journal, restored.withFeatures(Features()))
    }

    @Test fun versionEightRetainsTheVaccineCardAndAddsHealthWithoutChangingSettings() {
        // Synthetic diary exported by 0.1.17 (dea837c).
        val bytes = Base64.getDecoder().decode(
            "UkJCSwhtubJ0DB93Zkb4tdAl2rmejaZOD1YWbR0AAAGssoDrQWGJQ4oDSEsyYfDC8KkxD9oICa+9s5TrJFWkU9XwUsszUyMR" +
            "gbZQRhYbv+eDH2engiZ1qYbQQZF02xmQtesv6zuVu5TkJOFIDtNxVjrjcK0t2ZyFvf8sUQfDFnK7sR54y2AY7CXB6qwhMeOz" +
            "doZRpg5TS5XG3M5XBdeAZz2TCNPHOnVjBm8Emb4IqLr7MHDXklE3t/JxPfDwGYExCIiRvKD1s2NCE70oXcsPXUA05n9mMEdV" +
            "Ff5PE2LVj0JWWVzf6RmPRSxknMMw7qoVosgHdJblnMhWxwMDgZkO/1sowOTuPOJsz3zTknSePdrTz6TScbxqzb9hMbCQExlT" +
            "x/zsHdFOoqSR0jPgh+RRA5uRcKNdt6hA9nsjfkd3kzC46IRfInBMqy5S39epPCPQhYN86xv4qRoJoMnfsn5QIeSbxA1lIlLS" +
            "r0fgoGusbMmyK75erMJLKGdSQSmLacjQ6h9Kb91yqDmhvmslamKhfeEmPDBEm05Y2NoxI7lZgDtjFybm6lIhd3HW75ZA2I9G" +
            "54/eDJ+JhFjGoLacRvKkmHaAECFN95KnCuNpMV0AAAAT3YWsRgTgw3Odpb0AEBp83z310gAAAak/tX5WTCcz8PdI+rcDzcqm" +
            "hUV3smVNVehrGgqwB/PGzJhXQsxDvGHY6cBsyWRVRW2HpawA1XnMckTQVaMSy0eFVevYJqvQEpQW+fNiFaoMFfX4+c1IDTwb" +
            "EqWDX+CNtnBybo6oWZhHWy0w4IUjFZDmd6KiF0UG2E1CjfShMlAN+aSWgg7/Gpn8TCyC6NHYndl/QS0sU0DNk10EDRlOE9BU" +
            "47T+ZB3UB4N4IwMcEgzkog6ya7QNkI9rLN+HcXXUxl2pKw2XUtWazKwh/I0jkoqWjXdRXSYViGXWaB9vwEsJr3k+9XEwaAIm" +
            "v9OuEHHfll8eNGoTHbZT6ksdZC2I+covJ4U0dKjt6/wxu7XK7VUmQdwWcJVYPIqiN2KMNHN7RUq7SLIHaReeM1cCgohvtDcG" +
            "AXlXDlvvfKQA/a/LZJ0p7punvqdOCSThfa2xGaG8BX2O/BO3g02UzLNffo0wP3lqyXzEn/xHrM1JWpclGw+r5UCuuNFW8LUJ" +
            "y3K7ryIuZHvjufP1HVtnnPVYrxP/Hk+LxrUiuH11V2be/RrNrr+S7zBEFudqXdK/Xg=="
        )
        val restored = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, content ->
            assertArrayEquals(byteArrayOf(1, 2, 3), content)
            imageId
        }.journal
        assertEquals(listOf(imageId), restored.vaccineCard)
        assertEquals("Ejemplo", restored.events.single().vaccine?.name)
        assertNull(restored.events.single().health)
        assertEquals(setOf(Feature.VACCINE), restored.features.hidden)
        assertTrue(Feature.HEALTH in restored.features)
    }

    @Test fun versionSevenRetainsHiddenFeaturesAndStartsWithVaccinationVisible() {
        // Synthetic diary exported with the 0.1.16 writer (7275213).
        val bytes = Base64.getDecoder().decode(
            "UkJCSwcvar/5Khh+KiIbTVi4sNv07VSxBYTxcScAAAFsiA/MqyvBBzv0Z/kplo1tFOhVXQuPPVCYtzQcfRgr5I/d0ZV4M2fs" +
            "NBuF/0klMm7S/Fnbetbe2pOFfRMX3VQLwsCNx1+0Z08+K+Plp0Zys+WH4FXnxg3XBLNAxWV3elBWWmUzUezTt8+d20wyzt6Z" +
            "L7vokuNdvsOuNYz00bwOleeW4ytPw0+JqofW/jkJc0HdUNG5yzIL+mJWG0wkJ/aY1r9c0Y0NWE+0KfFtsOwUHHR2G9HQ6ogz" +
            "ikx4u6qw87eohlrGCZ9/YLz4VMt46ljyxbivP4jwjlCfQfBZh/d+9kPq4wn25ruycXEyxbYWoMOkZVCCyyeIfLBabIo2bcLv" +
            "svL0X6DbOCxavNq/d7n7k/m+4LBq/bpmsaVj6etWZi85IWQiM4XOBYpxu4kwKPeBWfFPjah8JVa4KsTJRsw/WUxIZjbiy9Yy" +
            "wibvSusbwgssF7iSMpLxkwY8k70lO8GzG/MiVecBNrNOz4uAQwAAAWQ9T+3Wt8Wpc2trdisWNZUCM6zkVoj3/+hMEGQYz8lW" +
            "w3SRHrq7BXBxP8ZdKnNHmqrLa7Qb7c4W7nYcEqV9w91l4vkJMwqSb3RLWkMjSYia/jomp2ECRYONNQo4TpbTZ+ClD8/TDsIj" +
            "LDXovkVO9KS/NZxvrTKQeqO84lEKkJDIgIy1T3Jx+gUIL+dv+itlaBbrMLFjQGlNz0fhGDPPjRGv2yv6qCrJX8Bt9MOVf3rR" +
            "s7y3ob53m6Y7preKUa0hc+v02juyZWTOAwZHA0yHXpL2hOdSC2UPUXwiaHZ61P5TCSlpSRu2NyUU7lOLwrQ88B8iIRnOmv/m" +
            "xi57LIsOhEBycOKidXJUjTT8yIXlM+ebROXQcABUnkBRjlvgDmwomWnlzeL4RK5vOoOjchdXoO460EqjP2OjkOhxrWFuKLvR" +
            "yWP567JFvXLqFcseee5P4AjC6SCS/xFEZXbCG21R1dJI7ih0QQ=="
        )
        val data = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }.journal
        assertEquals(Kind.DIAPER, data.events.single().kind)
        assertEquals(setOf(Feature.SLEEP, Feature.MEDICINE), data.features.hidden)
        assertTrue(Feature.VACCINE in data.features)
        assertTrue(data.vaccineCard.isEmpty() && data.vaccinePlans.isEmpty())
    }

    @Test fun importsVersionSixWithAllFeaturesAndOriginalDose() {
        // Synthetic supplement exported with the 0.1.15 writer (24e3623).
        val bytes = Base64.getDecoder().decode(
            "UkJCSwY+yBk+/LK5hLccL/eigU3PF0B1xrQxAX0AAAFAhCKwG6vLYp0GKemYdqbLE9P/jWsZZlt+33QNaYc44joWvS68w8DO" +
            "AoQOCoEHz8/Jkc+F9/M/MjIs5Mu84wPBDXh4+r+1O4dsQXpH3OlJj/A4OcbqsBnkw222pkVjsaI+lWtFH1d5NRBGsqmYlLe4" +
            "gm/qf/A0ksZ8VAd0Gai2ApYFhab0+KAOo+nEcpupnDR8nhtQT1RUWw7wGbGTPN86Ax8OGB9rAIRVhCSnySxfaZ+gzpYLvLaU" +
            "t9oMJ4PDbRABNTewDGvknQcKqD63Z5yQXif8i21nJtnHqHuXGqVyZHu2LBt9jYVP0tEEfwXWnueW2qobtsrM4QUrY9gcSPZR" +
            "ib+01UtB1NQJGyAHiVOjtL+q8nqMTPZO4NSEMaJmGXuuGMS5+jeqiJoPff7vQUpQx/CzfM+FLxXZM646Wj7ZOQIAAAHSwt5Z" +
            "GsKu3jzZH5NJsQizKEEmMnktEcHU4LP/2B7wu9y3xKNDMu9zqlvn560hOZk0duWmC0IxToi5juTgrfVn0FkWF8X/ZlNSPI0M" +
            "EukiFNYZEmDT0F1qb48JpXdZNtqLoHAiNHQdVifuDnL3rM0I+DTaUIzurYil9Ubts2UV8PKo+7+9HthkbWwlM36L72w/XwUh" +
            "xFc5TtJuCKOPquSr48/HWJnAdl0DXXXDnUsprYDd5CLuoPJbB0DgcRtSQ8sIlqpSw2GFzhrOspvouWRmqtdyEWmGgh5vuK8w" +
            "D7RY/V5zI5uJqyIKwis2CSis9CZPzYObhjnJwyny6itEL+kKRiA28NmN9JKro2QRmnveNTNhq5HVvuxp6wIHfJRbjH0NYmdp" +
            "6+sRYs3Alu8nHIH127QoA/pXj/En/zERMgJ3FeZHvOAL3wA+wxPf3kun4iN/ovk512SxhG4vjmeiNsAaByCKfcmcuhGUG4Iy" +
            "5Qk36q2w5Ofr+fWsmw//fpkRUYED7r7Xe4DUfwP9oQnCEHXiv7Kt7DLCkR4PLwCA1gyHbks6M9Dniz1lOUxExcUrRoeCOXjh" +
            "5RZ1r9OHklwtOmF6bTEbLbcDh067Omsx+CegA9bb2Q=="
        )
        val data = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }.journal
        assertEquals(Features(), data.features)
        assertTrue(data.profile.sleepNotice)
        assertEquals(Dose("Ejemplo", "Prueba"), data.events.single().dose)
    }

    @Test fun importsVersionFiveWithoutTreatmentsAndPreservesSleep() {
        // Synthetic nap exported with the 0.1.14 writer (021db42).
        val bytes = Base64.getDecoder().decode(
            "UkJCSwUsHwUXGAGjVucfuqkHjgA1bKIEDGeyWhgAAAEx5R+mQwd4nfQpSDBgncQkmFs53vIzAs4Sys87yPvbK2Pfz4psaqzs" +
            "nNLeF96NjWSqJfgNGas9B9x9tMfEW62z5QLLJRN45+v/CT/iThxCBnVwbkuLcFhuRjJxwuRH5JUJ/Zks3UjJj5P9RO3F/RsF" +
            "kU1truVZ1fDhNR0v9ggSF+2xymNZ/wZWAWBk8uSBMue8sDHD81qdhJ9fjRpwWlhZjQM7LM3QAzeEw5SZ432QCmRc7QERXwvc" +
            "8gfmtxjMmKm+hY10U11oypfhwoECaTRm7HtbJXp4fhRwYCbBNDXOiTmd/kkFKUSGgcwtP5L0Gcfu20UoqyAe8pSaFsJIKH5r" +
            "ql4kDa2XxTWRF0eG0Ky9grDzN9vLa/g+hSCrYK40OfsDQKpyacRujRBDS4/M0xAJQ8oAAAE9HmDhHfOTDsLg68IEX/yGCkJF" +
            "fDizsQDcg9+2jqW/Dmj5KeSiGMCAAtVlREYrn2vNwOloKEElVmx2rGuScxvUbggSqs/yJ546bXFJZzRy1oubdmSWI/W7zhUk" +
            "+KR+cvqVCsMB0EMcHnipQuqMvww9n2mmDJmRh/G6n0JZtd7LsE3Ca6GuzFqW7lSfiN0AsDLl6liTDooKFjFQ9alAyerAlGpS" +
            "utoAZAGBxT0sEocQm7bHeoMe56Bj8ihVG2vGQIOI6PUNG9AehpWAuC0+cQDvQs9g6F+jMQgr0uKA753LDzvUQPnEw9TG08F1" +
            "5O5OWHfPW7amtPxeEkBcQOMuuiN7mDJO0hgPUS7qQa8tZcoDcS4EMAU/1ETjGLQ1W9kxVIJHrVwxPnqczsxCUTtcvVUBgPDP" +
            "kaYjIJY93CAvpOQ="
        )
        val restored = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }
        assertTrue(restored.journal.treatments.isEmpty())
        assertEquals(49 * MINUTE, restored.journal.events.single().duration)
        assertEquals(Kind.SLEEP, restored.journal.events.single().kind)
    }

    @Test fun importsVersionFourPreservingConsultationAndStartingWithoutSleep() {
        // Synthetic question and answer exported with the 0.1.13 writer (671a660).
        val bytes = Base64.getDecoder().decode(
            "UkJCSwQFMqCRtjXHLAIeN4HlVRzVyx6O0ScF6aAAAAEQzEc6/Wyoq0jjy++v8YEYBdNV/eBxZZwKx3TSHTE2Ytr06/WTkoy6" +
            "pHX5l1Jb2MrSwNHwmouU0VrsVM6DXkjLEgJVBgSTkVQB1yW9VX/P9o9KdjFsGo4UGhvT4UAKS1ixeaCld3KBCZdvi0EVcjnC" +
            "JwPhLNog622Be/2Ev+IPMB0vflXxyCWsRYtOao4MBe2LhjIqnyBdaWgY9IUvFq5Dlnp6kwUPcZvYYRVk/zG4P9viqwL0lWrX" +
            "s79Nxnj+29BkfUmK9PDRzbtDQWhemXM1zhC3eJedkRN28qKaNRyEuXGBqst5siaRefcVMubgbJKdVMNc6zm/7BZMdJ1H/nrS" +
            "X+kE4bqpEpXK5/XAa2ZyH1IAAAF7Qx+XSlPLJQUr2lN4hQ1QrjCfNQ84SpHQPdZvHAVlsHojU3wjoYqEFCDOOYuP8NIrjHjC" +
            "itkeqHKSL/IOSSvEpLRcZXekoKqlbrWtVgbcV0cYjaPcVMs/az6m2/bi6msILrSVJlHNbdNhJVze2p3XZmkkHejkqyR+sb88" +
            "l8MNUyxY/v9/yRRbJmj7iYiMUTRQXtc4vXZq1yNtiXlWA0JJO/DsavQ+kP/2PCPcMSRzmJYSAP/B98fXf6CCHNRuw1+r6Ifh" +
            "//EN2hl6BqgbGh6YzlhNAHunTdGXhA9wbAjMlMYV8qkWoWqRpiMp7Zr7R6EAFQGbc1CZlpRlgtgYjheIRxX8RXD88U6DRux4" +
            "8U4Hkvx36R3YUvCKAUQLc2kAZZXwmxsT/dxy4TjE7T6nK51opSrNHXa/16tD8GXAC5CzjUv84PsC4tUm70hcal3nzwr9/D6Y" +
            "81/C4rMUjduYu7dZDRfF/pXZpHKsoHG1YWkusKrVIqJVnd35DbX7qQ=="
        )
        val restored = readBackup(bytes.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }
        assertNull(restored.journal.sleep)
        assertFalse(restored.journal.profile.sleepNotice)
        assertEquals("Respuesta de ejemplo", restored.journal.events.single().answer?.text)
    }

    @Test fun sleepingDuringBackupRequiresConfirmationAndNeverAddsTransferTime() {
        val data = journal.copy(profile = journal.profile.copy(sleepNotice = true))
            .record(Care(Kind.SLEEP, date - 40 * MINUTE, date - 20 * MINUTE, NAP))
            .startSleep(date - 10 * MINUTE, NIGHT)
        val restored = readBackup(encode(data).inputStream(), password) { id, _ -> id }.journal
        assertEquals(data.copy(sleep = data.sleep!!.snapshot(date)), restored)
        assertNull(data.sleep.savedAt)
        assertEquals(10 * MINUTE, restored.sleep!!.duration(date + 500 * MINUTE))
        assertThrows(IllegalArgumentException::class.java) { restored.finishSleep(date + 500 * MINUTE) }
        assertThrows(IllegalArgumentException::class.java) {
            encode(data.record(Care(Kind.SLEEP, date - MINUTE, date, NAP)))
        }
    }

    @Test fun transferPausesTheTimerOnlyInTheBackup() {
        val timer = NursingTimer(date - 10 * MINUTE, "Izquierdo").change(date - 4 * MINUTE)
        val result = readBackup(encode(journal.copy(timer = timer)).inputStream(), password) { id, _ -> id }
        assertEquals(timer.pause(date), result.journal.timer)
        assertEquals(10 * MINUTE, result.journal.timer!!.activeTime(date + 60 * MINUTE))
        assertNotNull(timer.runningSince)
    }

    @Test fun invalidOrAmbiguousRecordsCannotBeExported() {
        assertThrows(IllegalArgumentException::class.java) { encode(secret = "    ".toCharArray()) }
        assertThrows(IllegalArgumentException::class.java) { encode(journal.copy(events = listOf(diaper, diaper))) }
        assertThrows(IllegalArgumentException::class.java) {
            encode(journal.copy(events = listOf(diaper.copy(photoId = "../otro"))))
        }
        assertThrows(IllegalArgumentException::class.java) { encode(journal.copy(profile = Profile(minMinutes = 0))) }
    }

    @Test fun failedImportCancelAndFailedTransactionOnlyDeleteStagedPhotos() {
        val files = mutableSetOf(imageId)
        val bytes = encode()
        fun stage(content: ByteArray) = StagedBackup.read(content.inputStream(), password,
            { "new".also(files::add) }, { files.remove(it) })
        assertThrows(java.io.EOFException::class.java) { stage(bytes.copyOf(bytes.size - 1)) }
        assertEquals(setOf(imageId), files)
        val cancelled = stage(bytes)
        assertEquals(setOf(imageId, "new"), files)
        cancelled.cancel()
        assertEquals(setOf(imageId), files)
        assertThrows(IllegalStateException::class.java) { cancelled.commit { fail("Cancelled") } }
        assertThrows(IllegalStateException::class.java) { stage(bytes).commit { error("Failed transaction") } }
        assertEquals(setOf(imageId), files)
        val restored = stage(bytes)
        restored.commit { assertEquals("new", it.events.first().photoId) }
        assertThrows(IllegalStateException::class.java) { restored.commit { fail("Already applied") } }
        restored.cancel()
        assertEquals(setOf(imageId, "new"), files)
    }

    @Test fun reminderDoesNotMoveWhenOpeningAppAndDoesNotRepeatOnDelay() {
        val first = backupAlarm(7, date, 0, 0)!!
        assertFalse(first.due)
        assertEquals(date + 7 * 1440 * MINUTE, first.at)
        assertEquals(first, backupAlarm(7, date + MINUTE, 7, first.at))
        val late = backupAlarm(7, first.at + MINUTE, 7, first.at)!!
        assertTrue(late.due)
        assertFalse(backupAlarm(7, first.at + MINUTE, 7, late.at)!!.due)
        assertNull(backupAlarm(0, date, 7, first.at))
        assertEquals(date + 30 * 1440 * MINUTE, backupAlarm(30, date, 7, first.at)!!.at)
        assertFalse(backupAlarm(7, date, 7, 0)!!.due)
    }
}
