package org.frknkrc44.hma_oss.zygote.hook

import android.os.Binder
import icu.nullptr.hidemyapplist.common.Constants
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getObjectField
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.setObjectField
import org.frknkrc44.hma_oss.zygote.util.ZygoteConstants.PACKAGE_INSTALLER_SERVICE_CLASS

class PackageInstallerHook : PmsHookTargetBase() {
    override val TAG = "PackageInstallerHook"

    override fun load() {
        hooker.apply {
            hookBefore(
                PACKAGE_INSTALLER_SERVICE_CLASS,
                "createSession",
            ) { _, frame, _ ->
                val callingUid = Binder.getCallingUid()
                if (callingUid == Constants.UID_SYSTEM) return@hookBefore

                val params = frame.getArgument(1) ?: return@hookBefore
                val targetApp = getObjectField(params, "appPackageName") as? String ?: return@hookBefore

                if (isPackageArgumentHidden(callingUid, targetApp, ::getPackagesForUidLocal)) {
                    setObjectField(params, "appPackageName", Constants.MISSING_PACKAGE_NAME)
                }
            }
        }
    }
}
