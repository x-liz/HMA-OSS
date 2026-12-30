package org.frknkrc44.hma_oss.zygote.hook

import android.annotation.SuppressLint
import android.os.Binder
import android.os.Build
import androidx.annotation.RequiresApi
import com.v7878.unsafe.invoke.EmulatedStackFrame
import icu.nullptr.hidemyapplist.common.OSUtils
import org.frknkrc44.hma_oss.zygote.util.CollectionUtils.firstOrNullWithType
import org.frknkrc44.hma_oss.zygote.util.PackageSettingsUtils.getPackageName
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.dumpArgs
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.setArgument
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.APPS_FILTER_IMPL_CLASS
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.COMPUTER_ENGINE_CLASS

@SuppressLint("PrivateApi")
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
open class PmsHookTarget33 : PmsHookTargetBase() {
    override val TAG = "PmsHookTarget33"

    @Suppress("UNCHECKED_CAST")
    override fun load() {
        hooker.apply {
            hookBefore(
                COMPUTER_ENGINE_CLASS,
                "getPackagesForUid",
            ) { _, frame, _ ->
                replaceHiddenUidArgument(frame)
            }

            hookBefore(
                COMPUTER_ENGINE_CLASS,
                "getNameForUid",
            ) { _, frame, _ ->
                replaceHiddenUidArgument(frame)
            }

            // Samsung related fix
            if (OSUtils.isSamsung()) {
                hookAfter(
                    COMPUTER_ENGINE_CLASS,
                    "generatePackageInfo",
                ) { methodName, frame, hookData ->
                    applyPackageHiding(
                        methodName,
                        hookData,
                        { Binder.getCallingUid() },
                        { getPackageName(frame.getArgument(1)) },
                        ::getPackagesForUidLocal,
                        null,
                    )
                }
            } else {
                hookBefore(
                    COMPUTER_ENGINE_CLASS,
                    "addPackageHoldingPermissions",
                ) { methodName, frame, hookData ->
                    applyPackageHiding(
                        methodName,
                        hookData,
                        { Binder.getCallingUid() },
                        { getPackageName(frame.getArgument(2)) },
                        ::getPackagesForUidLocal,
                        null,
                    )
                }
            }

            hookBeforeNAfter(
                COMPUTER_ENGINE_CLASS,
                "getPackageInfoInternal",
                hookBefore = { methodName, frame, _ ->
                    val args = frame.dumpArgs()

                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { args.firstOrNullWithType() },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    val args = frame.dumpArgs()

                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { args.firstOrNullWithType() },
                    )
                },
            )

            hookBeforeNAfter(
                COMPUTER_ENGINE_CLASS,
                "getApplicationInfoInternal",
                hookBefore = { methodName, frame, _ ->
                    val args = frame.dumpArgs()

                    applyPackageArgumentHiding(
                        methodName,
                        frame,
                        1,
                        { args.firstOrNullWithType() },
                        ::getPackagesForUidLocal,
                    )
                },
                hookAfter = { _, frame, hookData ->
                    val args = frame.dumpArgs()

                    cachePackageArgumentHidingResult(
                        frame,
                        hookData,
                        1,
                        { args.firstOrNullWithType() },
                    )
                },
            )

            hookBeforeNAfter(
                COMPUTER_ENGINE_CLASS,
                "getPackageUid",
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
                    ) { it == -1 }
                },
            )

            hookBeforeNAfter(
                COMPUTER_ENGINE_CLASS,
                "getPackageGids",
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

            hookAfter(
                APPS_FILTER_IMPL_CLASS,
                "shouldFilterApplication",
            ) { _, frame, hookData ->
                applyPackageHidingResult(
                    hookData,
                    { frame.getArgument(2) as? Int },
                    { getPackageName(frame.getArgument(4)) },
                    ::getPackagesForUidLocal,
                )
            }
        }
    }

    private fun replaceHiddenUidArgument(frame: EmulatedStackFrame) {
        val snapshot = dataHolder.getUidHidingSnapshot()
        if (snapshot.isEmpty) return

        val targetUid = frame.getArgument(1) as? Int ?: return
        val fakeUid = snapshot.getReplacementUid(Binder.getCallingUid(), targetUid) ?: return
        frame.setArgument(1, fakeUid)
    }
}
