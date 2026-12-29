/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.util

import android.os.Build
import android.ota.nano.OtaPackageMetadata.OtaMetadata
import org.lineageos.updater.deviceinfo.DeviceInfoUtils
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

class OtaMetadataParser private constructor(metadata: OtaMetadata) {
    val sdkLevel: Int
    val securityPatchLevel: String
    val timestamp: Long
    val isABUpdate: Boolean
    val isForThisDevice: Boolean

    init {
        isABUpdate = when (metadata.type) {
            OtaMetadata.AB -> true
            OtaMetadata.BLOCK -> false
            // OtaMetadata.BRICK -> false
            else -> throw IOException("Unsupported OTA type: ${metadata.type}")
        }

        isForThisDevice = metadata.precondition?.device.orEmpty()
            .flatMap { it.split(',', '|', ':') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .any { it == Build.DEVICE || it == DeviceInfoUtils.device }

        val postcondition = metadata.postcondition
            ?: throw IOException("Missing postcondition")
        sdkLevel = postcondition.sdkLevel.toInt()
        securityPatchLevel = postcondition.securityPatchLevel
        timestamp = postcondition.timestamp
    }

    @Throws(IOException::class)
    constructor(file: File) : this(ZipFile(file).use { readMetadata(it) })

    /** [packageStart] is the part of the package before the payload, which holds the metadata. */
    @Throws(IOException::class)
    constructor(packageStart: ByteArray) : this(
        ZipInputStream(packageStart.inputStream()).use { readMetadata(it) }
    )

    companion object {
        private const val METADATA_PROTO_NAME = "META-INF/com/android/metadata.pb"

        @Throws(IOException::class)
        private fun readMetadata(zipFile: ZipFile): OtaMetadata {
            val entry = zipFile.getEntry(METADATA_PROTO_NAME)
                ?: throw IOException("Couldn't find $METADATA_PROTO_NAME in ${zipFile.name}")

            return zipFile.getInputStream(entry).use { input ->
                OtaMetadata.parseFrom(input.readBytes())
            }
        }

        @Throws(IOException::class)
        private fun readMetadata(zipStream: ZipInputStream): OtaMetadata {
            generateSequence { zipStream.nextEntry }.find { it.name == METADATA_PROTO_NAME }
                ?: throw IOException("Couldn't find $METADATA_PROTO_NAME before the payload")

            return OtaMetadata.parseFrom(zipStream.readBytes())
        }
    }
}
