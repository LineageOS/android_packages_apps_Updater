/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.util

import org.lineageos.updater.data.Update
import org.lineageos.updater.deviceinfo.DeviceInfoUtils
import java.io.File

object InstallUtils {
    @JvmStatic
    fun isScratchMounted() = runCatching {
        File("/proc/mounts").useLines { lines ->
            lines.any { it.split(" ")[1] == "/mnt/scratch" }
        }
    }.getOrDefault(false)

    enum class BlockedReason {
        NONE, DOWNGRADE, PATCH_LEVEL_DOWNGRADE, VERSION_UNSUPPORTED
    }

    @JvmStatic
    fun getBlockedReason(update: Update) =
        getBlockedReason(update.timestamp, update.osSdkLevel, update.osPatchLevel)

    private fun getBlockedReason(timestamp: Long, sdkLevel: Int, patchLevel: String?) = when {
        !DeviceInfoUtils.isDowngradingAllowed &&
                (timestamp < DeviceInfoUtils.buildDateTimestamp ||
                        sdkLevel < DeviceInfoUtils.sdkLevel) -> BlockedReason.DOWNGRADE

        // update_engine wipes user data on an unlocked device in this case.
        !DeviceInfoUtils.isDowngradingAllowed &&
                patchLevel?.let { it < DeviceInfoUtils.buildSecurityPatch } == true ->
            BlockedReason.PATCH_LEVEL_DOWNGRADE

        !DeviceInfoUtils.isMajorUpdateAllowed &&
                sdkLevel > DeviceInfoUtils.sdkLevel -> BlockedReason.VERSION_UNSUPPORTED

        else -> BlockedReason.NONE
    }

    @JvmStatic
    fun canInstall(update: Update) = getBlockedReason(update) == BlockedReason.NONE

    @JvmStatic
    fun canInstall(metadata: OtaMetadataParser) = metadata.isForThisDevice &&
            getBlockedReason(
                metadata.timestamp,
                metadata.sdkLevel,
                metadata.securityPatchLevel,
            ) == BlockedReason.NONE

    @JvmStatic
    fun canStreamUpdate(update: Update, streamUpdatesEnabled: Boolean) =
        DeviceInfoUtils.isABDevice &&
                streamUpdatesEnabled &&
                update.isAvailableOnline &&
                update.hasPayloadFileRanges() &&
                !update.hasFullyDownloadedPackage() &&
                !update.hasVerifiedPackage()
}
