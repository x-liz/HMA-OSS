package org.frknkrc44.hma_oss.zygote.hook

import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.PACKAGE_MANAGER_SERVICE_CLASS

abstract class PmsHookTarget29N30 : PmsHookTargetBase() {

    override fun load() {
        hooker.apply {
            hookBefore(
                PACKAGE_MANAGER_SERVICE_CLASS,
                "getPackageInfoInternal",
            ) { methodName, frame, _ ->
                applyPackageArgumentHiding(
                    methodName,
                    frame,
                    1,
                    { frame.getArgument(4) as? Int },
                    ::getPackagesForUidLocal,
                )
            }

            hookBefore(
                PACKAGE_MANAGER_SERVICE_CLASS,
                "getApplicationInfoInternal",
            ) { methodName, frame, _ ->
                applyPackageArgumentHiding(
                    methodName,
                    frame,
                    1,
                    { frame.getArgument(3) as? Int },
                    ::getPackagesForUidLocal,
                )
            }
        }
    }
}
