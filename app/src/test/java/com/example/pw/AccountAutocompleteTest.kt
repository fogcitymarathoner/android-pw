package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAutocompleteTest {

    @Test
    fun testFrequencyRanking() {
        val records = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "rare@example.com", pw = "pass1"),
            PwEntity(id = "2", vendor = "SiteB", account = "clseller@sfgeek.net", pw = "pass2"),
            PwEntity(id = "3", vendor = "SiteC", account = "clseller@sfgeek.net", pw = "pass3"),
            PwEntity(id = "4", vendor = "SiteD", account = "clseller@sfgeek.net", pw = "pass4"),
            PwEntity(id = "5", vendor = "SiteE", account = "medium@example.com", pw = "pass5"),
            PwEntity(id = "6", vendor = "SiteF", account = "medium@example.com", pw = "pass6")
        )

        val suggestions = getAccountSuggestions(records, query = "")

        // Saved user accounts get highest frequency boost: clseller@sfgeek.net (30) -> medium@example.com (20) -> rare@example.com (10)
        assertTrue(suggestions.size >= 3)
        assertEquals("clseller@sfgeek.net", suggestions[0])
        assertEquals("medium@example.com", suggestions[1])
        assertEquals("rare@example.com", suggestions[2])
    }

    @Test
    fun testCaseInsensitiveMatching_And_PreservesDisplayCasing() {
        val records = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "ClSeller@SFGeek.net", pw = "pass1"),
            PwEntity(id = "2", vendor = "SiteB", account = "clseller@sfgeek.net", pw = "pass2")
        )

        // Searching lowercase "cl" should match and preserve saved display casing "ClSeller@SFGeek.net"
        val suggestions = getAccountSuggestions(records, query = "cl")

        assertEquals(1, suggestions.size)
        assertEquals("ClSeller@SFGeek.net", suggestions[0])
    }

    @Test
    fun testPrefixFiltering() {
        val records = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "clseller@sfgeek.net", pw = "p1"),
            PwEntity(id = "2", vendor = "SiteB", account = "admin@sfgeek.net", pw = "p2"),
            PwEntity(id = "3", vendor = "SiteC", account = "client@sfgeek.net", pw = "p3")
        )

        val clSuggestions = getAccountSuggestions(records, query = "cl")
        assertEquals(2, clSuggestions.size)
        assertTrue(clSuggestions.contains("clseller@sfgeek.net"))
        assertTrue(clSuggestions.contains("client@sfgeek.net"))
        assertFalse(clSuggestions.contains("admin@sfgeek.net"))

        val admSuggestions = getAccountSuggestions(records, query = "adm")
        assertTrue(admSuggestions.contains("admin@sfgeek.net"))
        assertEquals("admin@sfgeek.net", admSuggestions[0])
    }

    @Test
    fun testBlankAccountExclusion() {
        val records = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "", pw = "pass1"),
            PwEntity(id = "2", vendor = "SiteB", account = "   ", pw = "pass2"),
            PwEntity(id = "3", vendor = "SiteC", account = "valid@example.com", pw = "pass3")
        )

        val suggestions = getAccountSuggestions(records, query = "valid")

        assertEquals(1, suggestions.size)
        assertEquals("valid@example.com", suggestions[0])
    }

    @Test
    fun testUserIsolation() {
        val userARecords = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "userA@domain.com", pw = "passA"),
            PwEntity(id = "2", vendor = "SiteB", account = "clseller@sfgeek.net", pw = "passB")
        )

        val userBRecords = listOf(
            PwEntity(id = "3", vendor = "SiteC", account = "userB@other.com", pw = "passC"),
            PwEntity(id = "4", vendor = "SiteD", account = "secretB@other.com", pw = "passD")
        )

        val suggestionsUserA = getAccountSuggestions(userARecords, query = "userA")
        val suggestionsUserB = getAccountSuggestions(userBRecords, query = "userB")

        assertTrue(suggestionsUserA.contains("userA@domain.com"))
        assertFalse(suggestionsUserA.contains("userB@other.com"))

        assertTrue(suggestionsUserB.contains("userB@other.com"))
        assertFalse(suggestionsUserB.contains("userA@domain.com"))
    }

    @Test
    fun testPasswordValuesNeverAppearInSuggestions() {
        val sensitivePassword1 = "SuperSecretPassword123!"
        val sensitivePassword2 = "clseller_password_secret"

        val records = listOf(
            PwEntity(id = "1", vendor = "SiteA", account = "clseller@sfgeek.net", pw = sensitivePassword1),
            PwEntity(id = "2", vendor = "SiteB", account = "user@domain.com", pw = sensitivePassword2)
        )

        // Search for partial string "SuperSecret" matching password 1
        val pwSearch = getAccountSuggestions(records, query = "SuperSecret")
        assertTrue("Suggestions list is empty when query matches a password string", pwSearch.isEmpty())

        // Search for "cl"
        val clSearch = getAccountSuggestions(records, query = "cl")
        assertFalse("Password 1 never appears", clSearch.contains(sensitivePassword1))
        assertFalse("Password 2 never appears", clSearch.contains(sensitivePassword2))

        // Check across all suggestions for blank query
        val allSuggestions = getAccountSuggestions(records, query = "")
        assertFalse("Password 1 never appears in all suggestions", allSuggestions.contains(sensitivePassword1))
        assertFalse("Password 2 never appears in all suggestions", allSuggestions.contains(sensitivePassword2))
    }

    @Test
    fun suggestionsRequireAPrefixAndHideTheExactAccount() {
        val records = listOf(
            PwEntity(id = "1", account = "admin@site.example"),
            PwEntity(id = "2", account = "marc.admin@site.example")
        )

        assertTrue(getAccountSuggestions(records, query = "site").isEmpty())
        assertEquals(listOf("admin@site.example"), getAccountSuggestions(records, query = "adm"))
        assertTrue(getAccountSuggestions(records, query = "admin@site.example").isEmpty())
    }

    @Test
    fun suggestionsAreTrimmedLimitedAndMayIncludeTheCurrentUserEmail() {
        val records = listOf(
            PwEntity(id = "1", account = " first@example.com "),
            PwEntity(id = "2", account = "second@example.com"),
            PwEntity(id = "3", account = "third@example.com")
        )

        assertEquals(
            listOf("first@example.com", "second@example.com"),
            getAccountSuggestions(records, query = "", maxSuggestions = 2)
        )
        assertEquals(
            listOf("current@example.com"),
            getAccountSuggestions(emptyList(), query = "cur", defaultAccount = "current@example.com")
        )
        assertTrue(getAccountSuggestions(records, query = "", maxSuggestions = 0).isEmpty())
    }
}
