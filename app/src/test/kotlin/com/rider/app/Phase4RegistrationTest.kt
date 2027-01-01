package com.rider.app

import com.rider.app.ui.viewmodel.RegistrationFormState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Phase4RegistrationTest {

  private fun validateIndianPhone(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    val ten = if (digits.length > 10) digits.takeLast(10) else digits
    return if (ten.length != 10) "Enter a valid 10-digit Indian mobile number." else null
  }

  private fun validateEmail(raw: String): String? =
    if (raw.isNotBlank() && !raw.trim().matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
      "Enter a valid email address."
    } else null

  @Test
  fun phoneAndEmailValidationRules() {
    assertNotNull(validateIndianPhone("12345"))
    assertNull(validateIndianPhone("9830011223"))
    assertNull(validateIndianPhone("+91 98300 11223"))
    assertNotNull(validateEmail("not-an-email"))
    assertNull(validateEmail(""))
    assertNull(validateEmail("rider@club.in"))
  }

  @Test
  fun registrationFormStateDefaultsSupportAdminProfileAndSafetySteps() {
    val state = RegistrationFormState()
    assertEquals(1, state.currentStep)
    assertEquals("", state.imageUrl)
    assertEquals("", state.username)
    assertEquals(true, state.isActive)
    assertNull(state.submittedUser)
  }
}
