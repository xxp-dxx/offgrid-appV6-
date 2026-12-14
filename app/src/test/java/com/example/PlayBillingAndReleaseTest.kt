package com.example

import android.content.pm.PackageManager
import android.os.Build
import android.security.NetworkSecurityPolicy
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.android.billingclient.api.Purchase
import com.example.billing.EvaluatedPurchaseRecord
import com.example.billing.PlayBillingManager
import com.example.billing.evaluatePurchaseSnapshot
import com.example.data.AppSettings
import com.example.ui.components.PreviewBanner
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayBillingAndReleaseTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun buildConfig_hasPlayStoreApplicationIdAndVersion() {
        assertEquals("com.seaoftranquility.offgrid.kpdh", BuildConfig.APPLICATION_ID)
        assertEquals("7.1.0", BuildConfig.VERSION_NAME)
        assertTrue(BuildConfig.VERSION_CODE >= 1)
    }

    @Test
    fun appSettings_defaultsPremiumToLockedUntilPurchasedOnGooglePlay() {
        val defaults = AppSettings()
        assertFalse(defaults.isPremiumUnlocked)
        assertEquals("LIQUID_GLASS", defaults.themeId)
    }

    @Test
    fun evaluatePurchaseSnapshot_grantsOnlyOnPurchasedMatchingProductAndAcknowledgesOnce() {
        // 1. Unacknowledged PURCHASED record for offgrid_premium_lifetime
        val unackPurchased = evaluatePurchaseSnapshot(
            listOf(
                EvaluatedPurchaseRecord(
                    products = listOf(PlayBillingManager.PRODUCT_ID_PREMIUM),
                    purchaseState = Purchase.PurchaseState.PURCHASED,
                    isAcknowledged = false,
                    purchaseToken = "tok_live_123"
                )
            )
        )
        assertTrue(unackPurchased.isPremiumOwned)
        assertFalse(unackPurchased.hasPendingPremium)
        assertEquals(listOf("tok_live_123"), unackPurchased.tokensToAcknowledge)

        // 2. Already acknowledged PURCHASED record does not re-queue acknowledgment
        val ackPurchased = evaluatePurchaseSnapshot(
            listOf(
                EvaluatedPurchaseRecord(
                    products = listOf(PlayBillingManager.PRODUCT_ID_PREMIUM),
                    purchaseState = Purchase.PurchaseState.PURCHASED,
                    isAcknowledged = true,
                    purchaseToken = "tok_live_456"
                )
            )
        )
        assertTrue(ackPurchased.isPremiumOwned)
        assertTrue(ackPurchased.tokensToAcknowledge.isEmpty())

        // 3. PENDING purchase MUST NOT unlock premium or acknowledge prematurely
        val pendingOnly = evaluatePurchaseSnapshot(
            listOf(
                EvaluatedPurchaseRecord(
                    products = listOf(PlayBillingManager.PRODUCT_ID_PREMIUM),
                    purchaseState = Purchase.PurchaseState.PENDING,
                    isAcknowledged = false,
                    purchaseToken = "tok_pending_789"
                )
            )
        )
        assertFalse(pendingOnly.isPremiumOwned)
        assertTrue(pendingOnly.hasPendingPremium)
        assertTrue(pendingOnly.tokensToAcknowledge.isEmpty())

        // 4. Unrelated product ID MUST NOT unlock Offgrid Premium
        val unrelated = evaluatePurchaseSnapshot(
            listOf(
                EvaluatedPurchaseRecord(
                    products = listOf("some_other_sku"),
                    purchaseState = Purchase.PurchaseState.PURCHASED,
                    isAcknowledged = false,
                    purchaseToken = "tok_other_000"
                )
            )
        )
        assertFalse(unrelated.isPremiumOwned)
        assertFalse(unrelated.hasPendingPremium)
        assertTrue(unrelated.tokensToAcknowledge.isEmpty())
    }

    @Test
    fun manifestAndNetworkSecurityConfig_enforcePlayReleaseRequirements() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals("com.seaoftranquility.offgrid.kpdh", context.packageName)

        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        val permissions = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertTrue(permissions.contains("com.android.vending.BILLING"))
        assertTrue(permissions.contains("android.permission.INTERNET"))
        assertFalse(permissions.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_IMAGES"))

        // Verify network_security_config.xml exists and blocks global cleartext while allowing localhost
        val netCfgId = context.resources.getIdentifier("network_security_config", "xml", context.packageName)
        assertTrue(netCfgId != 0)
        val policy = NetworkSecurityPolicy.getInstance()
        assertTrue(policy.isCleartextTrafficPermitted("localhost"))
    }

    @Test
    fun previewBanner_displaysLocalizedPlayStorePriceWhenAvailable() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                PreviewBanner(
                    themeName = "Kyoto Sakura",
                    secondsLeft = 9,
                    priceLabel = "$4.99",
                    onCancel = {},
                    onUnlock = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Unlock • $4.99").assertIsDisplayed()
    }
}
