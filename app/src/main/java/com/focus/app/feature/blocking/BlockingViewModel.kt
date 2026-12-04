package com.focus.app.feature.blocking

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.accessibility.AntiBypassEngine
import com.focus.app.core.accessibility.FocusAccessibilityService
import com.focus.app.core.accessibility.FocusDeviceAdminReceiver
import com.focus.app.core.accessibility.ShortsDetectionEngine
import com.focus.app.core.accessibility.WebsiteBlockerEngine
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.entity.BlockedDomainDetailsEntity
import com.focus.app.core.database.entity.BlockedWebsiteConfigEntity
import com.focus.app.core.database.entity.FeatureStatusEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.core.permissions.PermissionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BlockingUiState(
    val isAccessibilityEnabled: Boolean = false,
    val isDeviceAdminEnabled: Boolean = false,
    val featureMap: Map<String, FeatureStatusEntity> = emptyMap(),
    val blockedDomains: List<BlockedDomainDetailsEntity> = emptyList(),
    val websiteConfigs: Map<String, Boolean> = emptyMap(),
    val allowedKeywords: List<ProductiveModeAllowedKeywordEntity> = emptyList(),
    val allowedWebsites: List<PMAllowedWebsiteEntity> = emptyList(),
)

@HiltViewModel
class BlockingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val featureStatusDao: FeatureStatusDao,
    private val blockingDao: BlockingDao,
    private val websiteBlockerEngine: WebsiteBlockerEngine,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    val uiState: StateFlow<BlockingUiState> = combine(
        featureStatusDao.observeAll(),
        blockingDao.observeBlockedDomains(),
        blockingDao.observeWebsiteConfigs(),
        blockingDao.observeAllowedKeywords(),
        blockingDao.observeAllowedWebsites(),
    ) { features, domains, configs, keywords, allowedSites ->
        BlockingUiState(
            isAccessibilityEnabled = permissionManager.isAccessibilityEnabled(),
            isDeviceAdminEnabled = isDeviceAdminActive(),
            featureMap = features.associateBy { it.featureId },
            blockedDomains = domains,
            websiteConfigs = configs.associate { it.type to it.isEnabled },
            allowedKeywords = keywords,
            allowedWebsites = allowedSites,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlockingUiState(),
    )

    fun toggleFeature(featureId: String, name: String, enabled: Boolean, difficulty: AppLimitDifficulty = AppLimitDifficulty.NORMAL) {
        viewModelScope.launch {
            val prev = featureStatusDao.getById(featureId)
            featureStatusDao.upsert(
                (prev ?: defaultFeatureStatus(featureId, name)).copy(
                    isEnabled = enabled,
                    difficultyLevel = difficulty.raw,
                ),
            )
        }
    }

    fun setFeatureDifficulty(featureId: String, name: String, difficulty: AppLimitDifficulty) {
        viewModelScope.launch {
            val prev = featureStatusDao.getById(featureId)
            featureStatusDao.upsert(
                (prev ?: defaultFeatureStatus(featureId, name)).copy(
                    difficultyLevel = difficulty.raw,
                ),
            )
        }
    }

    fun toggleWebsiteConfig(type: String, enabled: Boolean) {
        viewModelScope.launch {
            blockingDao.upsertWebsiteConfig(
                BlockedWebsiteConfigEntity(
                    type = type,
                    isEnabled = enabled,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun addBlockedDomain(rawInput: String) {
        val domain = websiteBlockerEngine.normalizeDomain(rawInput) ?: return
        viewModelScope.launch {
            blockingDao.upsertBlockedDomain(
                BlockedDomainDetailsEntity(
                    domainName = domain,
                    category = "custom",
                    isBlocked = true,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun removeBlockedDomain(domain: String) {
        viewModelScope.launch {
            blockingDao.deleteBlockedDomain(domain)
        }
    }

    fun addAllowedKeyword(rawKeyword: String) {
        val kw = rawKeyword.trim()
        if (kw.isEmpty()) return
        viewModelScope.launch {
            blockingDao.upsertAllowedKeyword(
                ProductiveModeAllowedKeywordEntity(
                    keyWord = kw,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun removeAllowedKeyword(keyword: String) {
        viewModelScope.launch {
            blockingDao.deleteAllowedKeyword(keyword)
        }
    }

    fun addAllowedWebsite(rawInput: String) {
        val domain = websiteBlockerEngine.normalizeDomain(rawInput) ?: return
        viewModelScope.launch {
            blockingDao.upsertAllowedWebsite(
                PMAllowedWebsiteEntity(
                    domainName = domain,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun removeAllowedWebsite(domain: String) {
        viewModelScope.launch {
            blockingDao.deleteAllowedWebsite(domain)
        }
    }

    fun deviceAdminIntent(): Intent {
        val comp = ComponentName(context, FocusDeviceAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, comp)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Prevents uninstalling Focus when Uninstall Protection is enabled.",
            )
        }
    }

    private fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(ComponentName(context, FocusDeviceAdminReceiver::class.java))
    }

    private fun defaultFeatureStatus(featureId: String, name: String) = FeatureStatusEntity(
        featureId = featureId,
        name = name,
        isSeen = true,
        isTried = true,
        pauseExpiryTime = null,
        isEnabled = false,
        isOnboardingDone = true,
        isSetupDone = true,
        difficultyLevel = AppLimitDifficulty.NORMAL.raw,
        rewardCoins = 0,
        isRewardCollected = false,
        strictModeExpiryTime = null,
    )

    companion object {
        val SHORTS_FEATURES = listOf(
            ShortsDetectionEngine.FEATURE_YOUTUBE_SHORTS to "YouTube Shorts",
            ShortsDetectionEngine.FEATURE_INSTAGRAM_REELS to "Instagram Reels",
            ShortsDetectionEngine.FEATURE_SNAPCHAT_SPOTLIGHT to "Snapchat Spotlight",
            ShortsDetectionEngine.FEATURE_FACEBOOK_REELS to "Facebook Reels",
        )
        val STRICT_FEATURES = listOf(
            AntiBypassEngine.FEATURE_UNINSTALL_PROTECTION to "Uninstall & Settings Protection",
            AntiBypassEngine.FEATURE_BLOCK_SPLIT_SCREEN to "Block Split-Screen",
            AntiBypassEngine.FEATURE_BLOCK_FLOATING_WINDOW to "Block Floating Windows",
        )
        val PM_FEATURES = listOf(
            FocusAccessibilityService.FEATURE_PM_YOUTUBE to "YouTube Study Mode",
            FocusAccessibilityService.FEATURE_PM_BROWSER to "Browser Study Mode",
        )
    }
}
