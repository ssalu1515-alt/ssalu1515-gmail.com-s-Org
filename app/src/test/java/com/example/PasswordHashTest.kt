package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.SecureCredentialStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PasswordHashTest {

  @Test
  fun hash_verifiesOnlyTheRightPassword_andNeverStoresIt() {
    val stored = SecureCredentialStore.hashPassword("drive-safe-42")
    assertFalse(stored.contains("drive-safe-42"))
    assertTrue(SecureCredentialStore.verifyHash(stored, "drive-safe-42"))
    assertFalse(SecureCredentialStore.verifyHash(stored, "drive-safe-43"))
  }

  @Test
  fun samePassword_getsDifferentSalts() {
    assertNotEquals(
      SecureCredentialStore.hashPassword("same"),
      SecureCredentialStore.hashPassword("same"),
    )
  }

  @Test
  fun account_roundTrip_andLegacyPlainPasswordUpgrades() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    SecureCredentialStore.registerAccountPassword(ctx, "a@b.co", "pw1234")
    assertTrue(SecureCredentialStore.verifyAccountPassword(ctx, "a@b.co", "pw1234"))
    assertFalse(SecureCredentialStore.verifyAccountPassword(ctx, "a@b.co", "wrong"))

    // An install from before hashing stored the password itself.
    SecureCredentialStore.saveSecret(ctx, "user_pwd_old@b.co", "legacy99")
    assertTrue(SecureCredentialStore.verifyAccountPassword(ctx, "old@b.co", "legacy99"))
    assertFalse(SecureCredentialStore.readSecret(ctx, "user_pwd_old@b.co").contains("legacy99"))
    assertTrue(SecureCredentialStore.verifyAccountPassword(ctx, "old@b.co", "legacy99"))
  }
}
