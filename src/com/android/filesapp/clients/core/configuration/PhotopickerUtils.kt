/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients.core.configuration

import android.content.ComponentName
import android.content.Intent
import android.content.Intent.ACTION_GET_CONTENT
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.ext.SdkExtensions
import android.provider.MediaStore.ACTION_PICK_IMAGES
import android.util.Log

private const val TAG = "PhotopickerUtils"

/**
 * Returns the ComponentName for the Photopicker on the device that handles the ACTION_GET_CONTENT
 * action.
 *
 * Uses the ACTION_PICK_IMAGES action to get the proper component name then attempts to find the
 * ACTION_GET_CONTENT handler for that explicit component, since Photopicker dynamically disables
 * itself in some instances.
 */
fun getPhotopickerGetContentComponentNameForType(
    packageManager: PackageManager,
    mimeType: String?,
): ComponentName? {
    // Intent.ACTION_PICK_IMAGES is only available from SdkExtensions v2 onwards; prior to that
    // Photopicker was not available, so in those cases should always send to FilesApp.
    if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) < 2) {
        return null
    }

    // Attempt to resolve the ACTION_PICK_IMAGES intent to get the Photopicker package.
    // On T+ devices this is a standalone package, whilst prior to T it is part of the
    // MediaProvider module.
    val pickImagesIntent = Intent(ACTION_PICK_IMAGES).apply { addCategory(Intent.CATEGORY_DEFAULT) }
    val photopickerComponentName: ComponentName? = pickImagesIntent.resolveActivity(packageManager)

    // For certain devices the activity that handles ACTION_GET_CONTENT can be disabled when
    // ACTION_PICK_IMAGES is enabled, so double check by explicitly checking the
    // ACTION_GET_CONTENT activity on the same activity that handles ACTION_PICK_IMAGES.
    // Although FilesApp will only be deployed on D and above, there is a slim chance a T device
    // updates to D with an old version of Photopicker that we want to ensure we guard against.
    val photopickerGetContentIntent =
        Intent(ACTION_GET_CONTENT).apply {
            setType(mimeType)
            setPackage(photopickerComponentName?.packageName)
        }
    val photopickerGetContentComponent: ComponentName? =
        photopickerGetContentIntent.resolveActivity(packageManager)

    // Ensure the ACTION_GET_CONTENT activity is enabled.
    if (!isComponentEnabled(packageManager, photopickerGetContentComponent)) {
        Log.d(
            TAG,
            "Photopicker ACTION_PICK_IMAGES component has no enabled ACTION_GET_CONTENT handler.",
        )
        return null
    }

    return photopickerGetContentComponent
}

/** Checks if the given component is enabled in PackageManager. */
fun isComponentEnabled(packageManager: PackageManager, componentName: ComponentName?): Boolean {
    if (componentName == null) {
        return false
    }

    return when (packageManager.getComponentEnabledSetting(componentName)) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> {
            // DEFAULT is a state that essentially defers to the state defined in the
            // AndroidManifest which can be either enabled or disabled.
            packageManager
                .getPackageInfo(componentName.packageName, PackageManager.GET_ACTIVITIES)
                ?.let { packageInfo: PackageInfo ->
                    val activities = packageInfo.activities ?: return false
                    for (info in activities) {
                        if (info.name == componentName.className) {
                            return info.enabled
                        }
                    }
                }
            return false
        }
        else -> false
    }
}

/**
 * Checks whether an ACTION_GET_CONTENT intent should be forwarded to Photopicker based on requested
 * MIME types.
 */
fun shouldForwardIntentToPhotopicker(intent: Intent): Boolean {
    // Photopicker can only handle ACTION_GET_CONTENT intents.
    if (intent.action != ACTION_GET_CONTENT) {
        return false
    }

    // Photopicker only handles media mime types (image/* or video/*); however, it also handles
    // requests that have type */* with EXTRA_MIME_TYPES that are media mime types, providing an
    // escape hatch to the user to go back to FilesApp.
    val intentTypeIsMedia = isMediaMimeType(intent.type)
    if (!intentTypeIsMedia && intent.type != "*/*") {
        return false
    }

    val extraMimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)

    // In the event there were no EXTRA_MIME_TYPES, */* should exclusively be handled by
    // FilesApp and not Photopicker.
    if (intent.type == "*/*" && extraMimeTypes == null) {
        return false
    }

    if (extraMimeTypes == null) {
        return intentTypeIsMedia
    }

    return extraMimeTypes.isNotEmpty() && extraMimeTypes.none { !isMediaMimeType(it) }
}

/** Checks if the given MIME type represents an image or video media type. */
fun isMediaMimeType(mimeType: String?): Boolean {
    return mimeType?.let { it.startsWith("image/") || it.startsWith("video/") } == true
}
