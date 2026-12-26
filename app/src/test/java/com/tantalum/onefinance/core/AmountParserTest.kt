package com.tantalum.onefinance.core

import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.money.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class AmountParserTest {
    private val us = Locale.US
    private val de = Locale.GERMANY

    private fun p(s: String, l: Locale = us) = AmountParser.parse(s, l)?.minor

    @Test fun plain() {
        assertEquals(125075L, p("1250.75"))
        assertEquals(8500000L, p("85000"))
        assertEquals(1050L, p("10.5"))
        assertEquals(1000L, p("10."))
    }

    @Test fun groupingAndDecimalComma() {
        assertEquals(123450L, p("1,234.50"))
        assertEquals(123450L, p("1.234,50"))
        assertEquals(125075L, p("1250,75"))
        assertEquals(125075L, p("1250,75", de))
        assertEquals(123400000L, p("1,234,000"))
    }

    @Test fun threeDigitsAfterSingleSeparatorFollowsLocale() {
        assertEquals(123400L, p("1,234", us))  // grouping in US
        assertEquals(123L, p("1,234", de))     // decimal in DE, rounded to cents
    }

    @Test fun currencySymbolsAreIgnored() {
        assertEquals(8000L, p("Rs.80.00"))
        assertEquals(35050L, p("Rs.350.50"))
        assertEquals(1200L, p("$ 12"))
        assertEquals(90100L, p("Rs.901.00"))
        assertEquals(500L, p("€5,00", de))
    }

    @Test fun negativeAndScientific() {
        assertEquals(-310L, p("-3.10"))
        assertEquals(1500000000L, p("1.5E7"))
        assertEquals(14219960L, p("142199.6"))
    }

    @Test fun garbage() {
        assertNull(p(""))
        assertNull(p("N/A"))
        assertNull(p("abc"))
    }

    @Test fun formatter() {
        val f = MoneyFormatter("Rs.", us)
        assertEquals("Rs.\u00A01,234.50", f.format(Money(123450)))
        assertEquals("−Rs.\u00A012.00", f.format(Money(-1200)))
        assertEquals("+Rs.\u00A05.00", f.format(Money(500), signed = true))
        assertEquals("$12.00", MoneyFormatter("$", us).format(Money(1200)))
        assertEquals("1234.50", f.formatForInput(Money(123450)))
        assertEquals("රු\u00A01,234.50", MoneyFormatter("රු", us).format(Money(123450)))
    }
}
