package com.example

import com.example.data.model.DestinationType
import com.example.data.model.ForwardRule
import com.example.data.model.KeywordMatchMode
import com.example.data.model.MatchCondition
import com.example.domain.IncomingSms
import com.example.domain.RulesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesEngineTest {

    @Test
    fun senderMatching_handlesCountryCodeAndFormatting() {
        assertTrue(RulesEngine.matchesSender("+1 (555) 123-4567", "5551234567"))
        assertTrue(RulesEngine.matchesSender("555-123-4567", "+15551234567"))
        assertTrue(RulesEngine.matchesSender("CHASE", "chase"))
        assertTrue(RulesEngine.matchesSender("+15559990000", "+1555*"))
        assertFalse(RulesEngine.matchesSender("+14441234567", "+1555*"))
    }

    @Test
    fun keywordModes_anyAllAndExactWorkCorrectly() {
        val sms = IncomingSms(sender = "INFO", body = "Your OTP passcode is 123456")

        val exactRule = ForwardRule(
            name = "Exact OTP",
            keywords = "OTP",
            matchCondition = MatchCondition.KEYWORD_ONLY.name,
            keywordMatchMode = KeywordMatchMode.EXACT.name,
            destination = "+15550001111"
        )
        assertTrue(RulesEngine.evaluateRule(sms, exactRule).matched)

        val exactSubwordRule = exactRule.copy(keywords = "code")
        assertFalse(RulesEngine.evaluateRule(sms, exactSubwordRule).matched)

        val allRule = exactRule.copy(
            keywords = "OTP, 123456",
            keywordMatchMode = KeywordMatchMode.ALL.name
        )
        assertTrue(RulesEngine.evaluateRule(sms, allRule).matched)

        val allRuleMissing = exactRule.copy(
            keywords = "OTP, urgent",
            keywordMatchMode = KeywordMatchMode.ALL.name
        )
        assertFalse(RulesEngine.evaluateRule(sms, allRuleMissing).matched)
    }

    @Test
    fun excludeKeywordAndLoopPrevention_blockForwarding() {
        val sms = IncomingSms(sender = "+15559998888", body = "Weekly promo code unsubscribe")
        val excludedRule = ForwardRule(
            name = "Code Rule",
            keywords = "code",
            excludeKeywords = "unsubscribe",
            matchCondition = MatchCondition.KEYWORD_ONLY.name,
            destination = "+15550001111"
        )
        val excludedEval = RulesEngine.evaluateRule(sms, excludedRule)
        assertFalse(excludedEval.matched)
        assertEquals("unsubscribe", excludedEval.excludedByKeyword)

        val loopSms = IncomingSms(sender = "+1 (555) 000-1111", body = "Fwd: OTP 1234")
        val loopEval = RulesEngine.evaluateRule(loopSms, excludedRule.copy(excludeKeywords = ""))
        assertFalse(loopEval.matched)
        assertTrue(loopEval.skippedReason.orEmpty().startsWith("Loop prevention"))
    }

    @Test
    fun andConditionAndStopOnMatch_respectPriority() {
        val sms = IncomingSms(sender = "+15551234567", body = "Security verification code 9912")
        val rule1 = ForwardRule(
            id = 1,
            name = "High Priority AND",
            senderPatterns = "5551234567",
            keywords = "verification",
            matchCondition = MatchCondition.SENDER_AND_KEYWORD.name,
            destination = "+15550001111",
            priority = 1,
            stopOnMatch = true
        )
        val rule2 = ForwardRule(
            id = 2,
            name = "Fallback All",
            matchCondition = MatchCondition.ALL_MESSAGES.name,
            destination = "+15550002222",
            priority = 10
        )

        val results = RulesEngine.evaluateAll(sms, listOf(rule2, rule1))
        assertEquals(2, results.size)
        assertTrue(results[0].matched)
        assertEquals(1L, results[0].rule.id)
        assertFalse(results[1].matched)
        assertTrue(results[1].skippedReason.orEmpty().contains("stop-on-match"))
    }

    @Test
    fun validateRule_checksPhoneAndHttpsWebhook() {
        assertFalse(
            RulesEngine.validateRule(
                name = "Bad Webhook",
                condition = MatchCondition.ALL_MESSAGES,
                senders = emptyList(),
                keywords = emptyList(),
                destinationType = DestinationType.WEBHOOK,
                destination = "http://insecure.example.com/hook"
            ).isValid
        )
        assertTrue(
            RulesEngine.validateRule(
                name = "Good Webhook",
                condition = MatchCondition.ALL_MESSAGES,
                senders = emptyList(),
                keywords = emptyList(),
                destinationType = DestinationType.WEBHOOK,
                destination = "https://hooks.example.com/sms"
            ).isValid
        )
        assertFalse(
            RulesEngine.validateRule(
                name = "Missing Criteria",
                condition = MatchCondition.SENDER_OR_KEYWORD,
                senders = emptyList(),
                keywords = emptyList(),
                destinationType = DestinationType.SMS,
                destination = "+15550001111"
            ).isValid
        )
    }

    @Test
    fun formatMessage_replacesAllTokens() {
        val sms = IncomingSms(sender = "BANK", body = "Code 7788", timestamp = 1_700_000_000_000L)
        val output = RulesEngine.formatMessage("[{rule}] {sender}: {body}", "OTP Relay", sms)
        assertEquals("[OTP Relay] BANK: Code 7788", output)
    }
}
