package org.frknkrc44.hma_oss.zygote.hook

import android.os.Binder
import android.os.Build
import androidx.annotation.RequiresApi
import org.frknkrc44.hma_oss.zygote.util.ServiceUtils.getPackageNameFromPackageSettings
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.APPS_FILTER_CLASS
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.PMS_COMPUTER_TRACKER_CLASS

@RequiresApi(Build.VERSION_CODES.S)
class PmsHookTarget31 : PmsHookTargetBase() {
    override val TAG = "PmsHookTarget31"

    override fun load() {
        hooker.apply {
            hookBeforeNAfter(
                PMS_COMPUTER_TRACKER_CLASS,
                "getPackageSetting",
                hookBefore = { methodName, frame, _ ->
                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { Binder.getCallingUid() },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { Binder.getCallingUid() },
                    )
                },
            )

            hookBeforeNAfter(
                PMS_COMPUTER_TRACKER_CLASS,
                "getPackageSettingInternal",
                hookBefore = { methodName, frame, _ ->
                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { frame.getArgument(2) as? Int },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { frame.getArgument(2) as? Int },
                    )
                },
            )

            hookBeforeNAfter(
                PMS_COMPUTER_TRACKER_CLASS,
                "getPackageInfoInternal",
                hookBefore = { methodName, frame, _ ->
                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { frame.getArgument(4) as? Int },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { frame.getArgument(4) as? Int },
                    )
                },
            )

            hookBeforeNAfter(
                PMS_COMPUTER_TRACKER_CLASS,
                "getApplicationInfoInternal",
                hookBefore = { methodName, frame, _ ->
                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { frame.getArgument(3) as? Int },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { frame.getArgument(3) as? Int },
                    )
                },
            )

            hookBefore(
                APPS_FILTER_CLASS,
                "shouldFilterApplication",
            ) { methodName, frame, hookData ->
                applyPackageHiding(
                    methodName,
                    hookData,
                    { frame.getArgument(1) as? Int },
                    { getPackageNameFromPackageSettings(frame.getArgument(3)) },
                    ::getPackagesForUidLocal,
                    true,
                )
            }
        }
    }
}
