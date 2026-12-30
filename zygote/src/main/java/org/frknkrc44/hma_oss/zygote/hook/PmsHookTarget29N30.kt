package org.frknkrc44.hma_oss.zygote.hook

import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.PACKAGE_MANAGER_SERVICE_CLASS

abstract class PmsHookTarget29N30 : PmsHookTargetBase() {

    override fun load() {
        hooker.apply {
            hookBeforeNAfter(
                PACKAGE_MANAGER_SERVICE_CLASS,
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
                PACKAGE_MANAGER_SERVICE_CLASS,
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
        }
    }
}
