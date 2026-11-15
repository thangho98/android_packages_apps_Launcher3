/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.launcher3.deviceprofile

import android.content.Context
import com.android.launcher3.DeviceProfile
import com.android.launcher3.Utilities.dpToPx
import com.android.launcher3.util.PcModeUtils

object TaskbarDeviceProfileFactory {
    // TODO(b/430382569) Keep DeviceProfile immutable.
    fun createDeviceProfile(
        originDeviceProfile: DeviceProfile,
        context: Context,
        isTransient: Boolean,
    ): DeviceProfile {
        val deviceProfile = originDeviceProfile
        deviceProfile.hotseatProfile =
            deviceProfile.hotseatProfile.copy(
                // Taskbar should match the number of icons of hotseat
                numShownIcons = originDeviceProfile.hotseatProfile.numShownIcons,
                // Same QSB width to have a smooth animation
                qsbWidth = originDeviceProfile.hotseatProfile.qsbWidth,
            )

        deviceProfile.taskbarProfile =
            deviceProfile.updateTaskbarProfile(context.resources, isTransient)

        if (PcModeUtils.isEnabled(context)) {
            deviceProfile.taskbarProfile = deviceProfile.taskbarProfile.copy(
                height = dpToPx(PcModeUtils.BAR_HEIGHT_DP.toFloat(), context),
                stashedTaskbarHeight = 0,
                bottomMargin = 0,
                iconSize = dpToPx(PcModeUtils.ICON_SIZE_DP.toFloat(), context),
                isStartAlignTaskbar = true,
                isTransientTaskbar = false,
            )
        }

        deviceProfile.workspaceProfile =
            deviceProfile.workspaceProfile.changeIconSize(deviceProfile.taskbarProfile.iconSize)

        deviceProfile.folderProfile =
            deviceProfile.updateAvailableFolderCellDimensions(context.resources, context)
        return deviceProfile
    }
}
