package com.sujanix.wallet

import com.sujanix.wallet.ui.components.parseRupeesToPaise
import com.sujanix.wallet.ui.screens.onboarding.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {

    @Test fun mobile() {
        assertNull(Validators.mobile("9845012345"))
        assertNotNull(Validators.mobile("5845012345")) // must start 6-9
        assertNotNull(Validators.mobile("98450"))
    }

    @Test fun pan() {
        assertNull(Validators.pan("BKTPG4471K"))
        assertNotNull(Validators.pan("BKTPG4471"))
        assertNotNull(Validators.pan("12345ABCDE"))
    }

    @Test fun aadhaar() {
        assertNull(Validators.aadhaar("234567894821"))
        assertNotNull(Validators.aadhaar("034567894821"))
        assertNotNull(Validators.aadhaar("23456789"))
    }

    @Test fun address_requires_pin_code() {
        assertNull(Validators.address("42 3rd Cross Vijayanagar Mysuru 570017"))
        assertNotNull(Validators.address("42 3rd Cross Vijayanagar Mysuru"))
    }

    @Test fun dob_requires_adult() {
        assertNull(Validators.dob("14/08/1991"))
        assertNotNull(Validators.dob("14/08/2015"))
        assertNotNull(Validators.dob("31/02/1991"))
    }

    @Test fun weak_mpins_are_rejected() {
        assertNotNull(Validators.weakMpin("1234", null))
        assertNotNull(Validators.weakMpin("4321", null))
        assertNotNull(Validators.weakMpin("7777", null))
        assertNotNull(Validators.weakMpin("1991", "14/08/1991"))
        assertNull(Validators.weakMpin("4826", "14/08/1991"))
    }

    @Test fun rupees_to_paise() {
        assertEquals(500_00L, parseRupeesToPaise("500"))
        assertEquals(1_234_50L, parseRupeesToPaise("1,234.5"))
        assertNull(parseRupeesToPaise("12.345"))
        assertNull(parseRupeesToPaise("abc"))
    }
}
